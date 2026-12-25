package ch.privat.chartcraft.data.user

import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.OrderType
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ScaledLedgerTest {
    private val empty = Ledger(Account("REPLAY-1", AccountKind.REPLAY, 1, Currency.USD, 10_000.0, 0, 0))
    private val requests = listOf(98.0, 96.0, 94.0).map {
        OrderRequest(OrderType.LIMIT, Direction.LONG, quantity = 10.0, trigger = it, stopLoss = 90.0, takeProfit = 110.0)
    }
    private val waiting = empty.with(checkNotNull(empty.placeScaled(requests, price = 100.0, at = 100, id = "g")))

    private fun Ledger.after(high: Double, low: Double, close: Double, from: Long = 100) =
        with(advance(Candle(100.0, high, low, close, 0), from, from + 1, hasGaps = false))

    @Test
    fun alleAuftraegeWartenZusammenUndBindenGeld() {
        assertEquals(listOf("g"), waiting.pending.map { it.scaledId }.distinct())
        assertEquals(listOf(1, 2, 3), waiting.pending.map { it.scaledNumber })
        assertEquals(10_000 - 2_880 * 1.001, waiting.available, 1e-6)
    }

    @Test
    fun ohneGenugGeldWirdKeinerAufgegeben() {
        assertNull(empty.placeScaled(requests.map { it.copy(quantity = 40.0) }, 100.0, 100, "g"))
    }

    @Test
    fun ausgefuehrteTeileStehenAlsEinePositionDa() {
        val two = waiting.after(100.0, 95.5, 97.0)
        assertEquals(2, two.open.size)
        val shown = two.running.single()
        assertEquals(97.0, shown.entry, 1e-9)
        assertEquals(20.0, shown.quantity, 1e-9)
        assertEquals(two.open.sumOf { it.resultAt(99.0) }, shown.resultAt(99.0), 1e-9)
        assertEquals(two.open.toSet(), two.partsOf(shown.id).toSet())
        val moved = two.with(LedgerChange(positions = listOf(two.open.first().copy(stopLoss = 91.0))))
        assertEquals("eigene Marken, eigene Position", 2, moved.running.size)
    }

    /** Sonst gälte eine einzige Idee als mehrere Verluste, und der Halt nach Verlusten käme zu früh. */
    @Test
    fun eineScaledOrderZaehltAlsEinTrade() {
        val lost = waiting.after(100.0, 89.0, 89.5)
        assertEquals(3, lost.closed.size)
        assertEquals(1, lost.stats?.count)
        assertEquals(1, lost.lossesOn(LocalDate.EPOCH, ZoneOffset.UTC))
    }

    @Test
    fun teilweiseSchliessenLaesstDieAnderenTeileInRuhe() {
        val two = waiting.after(100.0, 95.5, 97.0)
        val half = two.partsOf(two.running.single().id)
            .fold(two) { ledger, part -> ledger.with(ledger.closePart(part, 0.5, 100.0, 200)) }
        assertEquals(4, half.positions.distinctBy { it.id }.size)
        assertEquals(10.0, half.running.single().quantity, 1e-9)
        assertEquals(1, half.closed.distinctBy { it.groupId }.size)
    }

    @Test
    fun derJournalEintragGiltFuerDieGanzeOrder() {
        val two = waiting.after(100.0, 95.5, 97.0)
        val entry = JournalEntry(null, emptySet(), "Rücksetzer")
        val noted = two.copy(journal = mapOf(two.open.last().id to entry))
        noted.open.forEach { assertEquals(entry, noted.noteOf(it)) }
    }

    @Test
    fun wartenderAuftragLaesstSichAendern() {
        val order = waiting.pending[1]
        val request = requests[1].copy(trigger = 97.0, quantity = 12.0)
        val changed = waiting.with(checkNotNull(waiting.changeOrder(order, request, 100.0, 150, null)))
        val now = changed.pending.single { it.id == order.id }
        assertEquals(3, changed.pending.size)
        assertEquals(97.0, checkNotNull(now.triggerPrice), 0.0)
        assertEquals(12.0, now.quantity, 0.0)
        assertEquals(order.placedAt, now.placedAt)
        assertEquals("die Vergangenheit löst ihn nicht aus", 150, now.checkedUntil)
        assertNull("über dem Kurs", waiting.changeOrder(order, request.copy(trigger = 101.0), 100.0, 150, null))
        assertNull("zu gross", waiting.changeOrder(order, request.copy(quantity = 200.0), 100.0, 150, null))
        assertNotNull("eigenes Geld ist frei", waiting.changeOrder(order, request.copy(quantity = 80.0), 100.0, 150, null))
    }

    @Test
    fun jederTeilEndetAmGemeinsamenZiel() {
        val done = waiting.after(100.0, 95.5, 97.0).after(111.0, 97.0, 110.0, from = 101)
        assertEquals(listOf(ExitReason.TAKE_PROFIT), done.closed.map { it.exitReason }.distinct())
        assertEquals("der dritte wartet weiter", 1, done.pending.size)
    }
}
