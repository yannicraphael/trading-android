package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.Account
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.OrderType
import ch.privat.chartcraft.domain.isTriggerValid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TicketTest {
    private val ledger = Ledger(Account("REPLAY-1", AccountKind.REPLAY, 1, Currency.USD, 10_000.0, 0, 0))
    private val ticket =
        Ticket(Direction.LONG, stopLoss = "95", takeProfit = "110", riskShare = 0.01, marginShare = 0.1)

    @Test
    fun risikoBestimmtDieGroesse() {
        val check = ticket.check(ledger, 100.0)
        assertEquals(20.0, check.quantity, 1e-9)
        assertEquals(2.0, checkNotNull(check.riskReward), 1e-9)
        assertEquals(-100 - 3.9, checkNotNull(check.loss), 1e-9)
        assertEquals(200 - 4.2, checkNotNull(check.gain), 1e-9)
        assertFalse(check.isCapped)
        // Der Hebel senkt nur die Margin, nicht das Risiko.
        val leveraged = ticket.copy(leverage = 10).check(ledger, 100.0)
        assertEquals(20.0, leveraged.quantity, 1e-9)
        assertEquals(200.0, leveraged.margin, 1e-9)
        assertNotNull(ledger.place(checkNotNull(leveraged.request), 100.0, 1, "a"))
    }

    @Test
    fun ohneStopLossGiltDerAnteilAmFreienGeld() {
        val check = ticket.copy(stopLoss = "", takeProfit = "", leverage = 10).check(ledger, 100.0)
        assertEquals(1_000.0, check.margin + check.quantity * 100 * 0.001, 1e-6)
        assertEquals("ganze Margin samt Gebühr", -1_000.0, checkNotNull(check.loss), 1e-6)
        assertNull(check.riskReward)
        assertNotNull(check.request)
        val all = ticket.copy(stopLoss = "", takeProfit = "", marginShare = 1.0).check(ledger, 100.0)
        assertNotNull("alles Geld", ledger.place(checkNotNull(all.request), 100.0, 1, "a"))
    }

    @Test
    fun engerStopLossOhneHebelWirdBegrenzt() {
        val check = ticket.copy(stopLoss = "99.9").check(ledger, 100.0)
        assertTrue(check.isCapped)
        assertFalse(ticket.copy(stopLoss = "99.9", leverage = 25).check(ledger, 100.0).isCapped)
    }

    @Test
    fun zuHoherHebelNenntDenPassenden() {
        assertNull(ticket.check(ledger, 100.0).fittingLeverage)
        val high = ticket.copy(leverage = 100)
        val fitting = checkNotNull(high.check(ledger, 100.0).fittingLeverage)
        assertNull(high.copy(leverage = fitting).check(ledger, 100.0).stopError)
        assertTrue(fitting < 100)
    }

    @Test
    fun fehlerStehenBeimRichtigenFeld() {
        fun errors(ticket: Ticket) = ticket.check(ledger, 100.0).also { assertNull(it.request) }
        assertEquals(R.string.stop_error_long, errors(ticket.copy(stopLoss = "101")).stopError)
        assertEquals(R.string.stop_error_liquidation, errors(ticket.copy(leverage = 25)).stopError)
        assertEquals(R.string.target_error_long, errors(ticket.copy(takeProfit = "90")).targetError)
        assertEquals(R.string.price_error, errors(ticket.copy(stopLoss = "abc")).stopError)
        val limit = ticket.copy(type = OrderType.LIMIT)
        assertEquals(R.string.price_error, errors(limit).entryError)
        assertEquals(R.string.limit_error_long, errors(limit.copy(trigger = "101")).entryError)
        assertEquals(R.string.stop_order_error_long, errors(limit.copy(type = OrderType.STOP, trigger = "99")).entryError)
        val short = Ticket(Direction.SHORT, OrderType.LIMIT, "99", riskShare = 0.01, marginShare = 0.1)
        assertEquals(R.string.limit_error_short, errors(short).entryError)
        assertNotNull(limit.copy(trigger = "98").check(ledger, 100.0).request)
    }

    @Test
    fun hebelPasstZumStopLoss() {
        // Mit 10x liegt die Liquidation bei 90.5, mit 5x bei 80.5.
        assertEquals(10, leverageFor(Direction.LONG, 100.0, 95.0, limit = 10))
        assertEquals(5, leverageFor(Direction.LONG, 100.0, 90.0, limit = 100))
        assertEquals(5, leverageFor(Direction.SHORT, 100.0, 110.0, limit = 25))
    }

    @Test
    fun vorgeschlagenerAusloeserIstGueltig() = Direction.entries.forEach { direction ->
        listOf(OrderType.LIMIT, OrderType.STOP).forEach { type ->
            assertTrue(isTriggerValid(type, direction, suggestTrigger(type, direction, 100.0), 100.0))
        }
    }

    @Test
    fun markenWandernMitDemEinstieg() {
        val market = Ticket(
            direction = Direction.LONG,
            stopLoss = "99.50",
            takeProfit = "102.00",
            riskShare = 0.01,
            marginShare = 0.1,
        )
        val limit = market.withType(OrderType.LIMIT, 100.0)
        assertEquals("99.00", limit.trigger)
        assertEquals("98.51", limit.stopLoss)
        assertEquals("100.98", limit.takeProfit)
        val back = limit.withType(OrderType.MARKET, 100.0)
        assertEquals("", back.trigger)
        assertEquals("99.51", back.stopLoss)
        assertEquals("102.00", back.takeProfit)
    }

    @Test
    fun ausDemPlanWirdDerPassendeAuftrag() {
        fun ticketFor(entry: Double, stop: Double): Ticket {
            val points = DrawingTool.PLAN.completed(listOf(Anchor(0, entry), Anchor(0, stop)))
            val plan = DrawingTool.PLAN.create("x", points) as Drawing.Plan
            return plan.ticket(price = 100.0, leverage = 100, riskShare = 0.01, marginShare = 0.1)
        }
        fun typeFor(entry: Double, stop: Double) = ticketFor(entry, stop).let { it.direction to it.type }
        assertEquals(Direction.LONG to OrderType.MARKET, typeFor(100.05, 95.0))
        assertEquals(Direction.LONG to OrderType.LIMIT, typeFor(98.0, 95.0))
        assertEquals(Direction.LONG to OrderType.STOP, typeFor(102.0, 95.0))
        assertEquals(Direction.SHORT to OrderType.LIMIT, typeFor(102.0, 105.0))
        assertEquals(Direction.SHORT to OrderType.STOP, typeFor(98.0, 105.0))
        listOf(100.05 to 95.0, 98.0 to 95.0, 102.0 to 105.0).forEach { (entry, stop) ->
            assertNotNull(ticketFor(entry, stop).check(ledger, 100.0).request)
        }
    }

    @Test
    fun kontoInFrankenHandeltZuKursenInDollar() {
        val dollars = ticket.check(ledger, 100.0)
        val francs = ticket.check(ledger, 100.0, rate = 0.8)
        assertEquals("ein Fünftel weniger wert, darum mehr Stück", dollars.quantity / 0.8, francs.quantity, 1e-9)
        assertEquals(checkNotNull(dollars.loss), checkNotNull(francs.loss), 1e-9)
        assertEquals(dollars.margin, francs.margin, 1e-9)
        assertEquals(dollars.fee, francs.fee, 1e-9)
        val request = checkNotNull(francs.request)
        assertEquals(francs.margin, checkNotNull(ledger.place(request, 100.0, 0, "a", rate = 0.8)).positions.single().margin, 1e-9)
    }
}
