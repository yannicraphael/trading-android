package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.Account
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.OrderType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScaledOrderTest {
    private val ledger = Ledger(Account("REPLAY-1", AccountKind.REPLAY, 1, Currency.USD, 10_000.0, 0, 0))
    private val scaled = ScaledOrder(from = "98", to = "94", count = 5)
    private val ticket = Ticket(
        Direction.LONG,
        type = OrderType.LIMIT,
        stopLoss = "90",
        takeProfit = "110",
        riskShare = 0.01,
        marginShare = 0.1,
        scaled = scaled,
    )

    private fun ScaledOrder.quantities() = ticket.copy(scaled = this).check(ledger, 100.0).legs.map { it.quantity }

    @Test
    fun kurseLiegenGleichmaessigUndDasRisikoGiltFuerAlle() {
        val check = ticket.check(ledger, 100.0)
        assertEquals(listOf(98.0, 97.0, 96.0, 95.0, 94.0), check.legs.map { it.price })
        assertEquals(100.0, check.legs.sumOf { it.quantity * (it.price - 90) }, 1e-9)
        assertEquals(96.0, checkNotNull(check.entry), 1e-9)
        assertEquals(5, check.requests.size)
        assertNotNull(ledger.placeScaled(check.requests, 100.0, 1, "g"))
    }

    @Test
    fun groessenSindFlachWachsendOderFallend() {
        assertEquals(1, scaled.quantities().map { Math.round(it * 1e9) }.distinct().size)
        val growing = scaled.copy(shape = ScaledShape.GROWING).quantities()
        assertEquals(5.0, growing.last() / growing.first(), 1e-9)
        val shrinking = scaled.copy(shape = ScaledShape.SHRINKING).quantities()
        assertEquals(5.0, shrinking.first() / shrinking.last(), 1e-9)
    }

    @Test
    fun jederAuftragMussWartenKoennen() {
        fun error(changed: ScaledOrder) =
            ticket.copy(scaled = changed).check(ledger, 100.0).also { assertTrue(it.requests.isEmpty()) }.entryError
        assertEquals(R.string.scaled_error_long, error(scaled.copy(from = "101")))
        assertEquals(R.string.scaled_error_same, error(scaled.copy(to = "98")))
        assertEquals(R.string.price_error, error(scaled.copy(to = "")))
        assertNotNull("Stop-Loss über dem letzten", ticket.copy(stopLoss = "95").check(ledger, 100.0).stopError)
    }

    @Test
    fun retracementLegtAuftraegeAufSeineNiveaus() {
        val drawing = Drawing.FibRetracement("f", Anchor(0, 100.0), Anchor(10, 200.0))
        val opened = drawing.ticket(listOf(0.0, 0.382, 0.5, 0.618, 0.786, 1.0), 155.0, 5, 0.01, 0.1)
        val check = opened.check(ledger, 155.0)
        assertEquals(Direction.LONG, opened.direction)
        assertEquals(listOf(0.5, 0.618, 0.786), check.legs.map { it.ratio })
        assertEquals("200.00", opened.takeProfit)
        assertTrue("hinter dem Beginn der Bewegung", checkNotNull(check.stopLoss) < 100)
        assertEquals(3, check.requests.size)
    }

    @Test
    fun wechselZurueckBehaeltDenAbstandDesStopLoss() {
        val limit = ticket.withType(OrderType.LIMIT, 100.0)
        assertNull(limit.scaled)
        assertNotNull(limit.check(ledger, 100.0).request)
        assertEquals("96.00", ticket.withType(OrderType.MARKET, 100.0).stopLoss)
    }

    @Test
    fun auftragAendernPrueftJedesFeld() {
        val order = checkNotNull(ledger.placeScaled(ticket.check(ledger, 100.0).requests, 100.0, 1, "g")).orders.first()
        val waiting = ledger.copy(orders = listOf(order))
        val edit = order.toEdit()
        fun check(changed: OrderEdit) = changed.check(order, waiting, 100.0, 1.0)
        assertEquals("unverändert bleibt die genaue Grösse", order.quantity, checkNotNull(check(edit).request).quantity, 0.0)
        assertEquals(R.string.limit_error_long, check(edit.copy(trigger = "101")).entryError)
        assertEquals(R.string.quantity_error, check(edit.copy(quantity = "0")).quantityError)
        assertEquals(R.string.quantity_too_large, check(edit.copy(quantity = "500")).quantityError)
        assertNotNull(check(edit.copy(stopLoss = "99")).stopError)
        assertNotNull(check(edit.copy(takeProfit = "97")).targetError)
        assertNull(check(edit.copy(quantity = "500")).request)
        assertNotNull("ohne Marken", check(edit.copy(stopLoss = "", takeProfit = "")).request)
    }
}
