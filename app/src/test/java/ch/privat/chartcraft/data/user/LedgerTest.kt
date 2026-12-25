package ch.privat.chartcraft.data.user

import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.FEE_RATE
import ch.privat.chartcraft.domain.Mistake
import ch.privat.chartcraft.domain.OrderStatus
import ch.privat.chartcraft.domain.OrderType
import ch.privat.chartcraft.domain.PriceSpan
import ch.privat.chartcraft.domain.Setup
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerTest {
    private val account = Account("REPLAY-1", AccountKind.REPLAY, 1, Currency.USD, 10_000.0, 0, 0)
    private val empty = Ledger(account)
    private val market =
        OrderRequest(OrderType.MARKET, Direction.LONG, quantity = 10.0, stopLoss = 95.0, takeProfit = 110.0)

    private fun Ledger.placed(request: OrderRequest, id: String = "a", price: Double = 100.0, at: Long = 100) =
        with(checkNotNull(place(request, price, at, id)))

    private fun Ledger.after(open: Double, high: Double, low: Double, close: Double, from: Long = 100) =
        with(advance(Candle(open, high, low, close, 0), from, from + 1, hasGaps = true))

    @Test
    fun kontostandEnthaeltGewinneVerlusteUndGebuehren() {
        val two = empty.placed(market).placed(market.copy(direction = Direction.SHORT, stopLoss = 105.0, takeProfit = 90.0), "b")
        assertEquals("Long und Short nebeneinander", 8_000.0, two.available, 1e-9)
        assertEquals(10_000.0, two.balance, 0.0)
        val done = two.after(100.0, 111.0, 99.0, 104.0)
        assertEquals(listOf(100 - 2.1, -50 - 2.05), done.closed.sortedBy { it.id }.map { checkNotNull(it.result) })
        assertEquals(10_045.85, done.balance, 1e-9)
        assertEquals(done.balance, done.available, 0.0)
        assertEquals(2, done.stats?.count)
    }

    /** K1: Aufladen ist kein Gewinn. */
    @Test
    fun einzahlungErhoehtDenStandAberNichtDenGewinn() {
        val closed = empty.placed(market).after(100.0, 111.0, 99.0, 104.0)
        val richer = closed.copy(deposits = listOf(AccountDeposit("d", account.id, 5_000.0, 1, 1)))
        assertEquals(closed.balance + 5_000, richer.balance, 1e-9)
        assertEquals(closed.stats, richer.stats)
        assertEquals(closed.balance - closed.capital, richer.balance - richer.capital, 1e-9)
    }

    @Test
    fun tradeMerktSichBestenUndSchlechtestenStand() {
        val open = empty.placed(market).after(100.0, 104.0, 98.0, 103.0)
        val running = open.open.single()
        assertEquals(40 - 2.04, checkNotNull(running.best), 1e-9)
        assertEquals(-20 - 1.98, checkNotNull(running.worst), 1e-9)
        val done = open.after(103.0, 109.0, 94.0, 95.0, from = 200).closed.single()
        assertEquals("von der letzten Kerze zählt nur der Ausstieg", 40 - 2.04, checkNotNull(done.best), 1e-9)
        assertEquals(-50 - 1.95, checkNotNull(done.worst), 1e-9)
        val short = empty.placed(market.copy(direction = Direction.SHORT, stopLoss = 105.0, takeProfit = 90.0))
            .after(100.0, 104.0, 98.0, 103.0).open.single()
        assertEquals(20 - 1.98, checkNotNull(short.best), 1e-9)
        assertEquals(-40 - 2.04, checkNotNull(short.worst), 1e-9)
    }

    /** Ein nachgezogener Stop-Loss ändert nicht, was beim Eröffnen riskiert wurde. */
    @Test
    fun risikoBleibtDasGeplante() {
        val open = empty.placed(market)
        val moved = open.copy(positions = open.positions.map { it.copy(stopLoss = 101.0) })
        assertEquals(50.0, checkNotNull(moved.open.single().risk), 1e-9)
        assertNull(empty.placed(market.copy(stopLoss = null)).open.single().risk)
        assertNull(open.riskStats)
        val stats = checkNotNull(moved.after(102.0, 112.0, 101.5, 111.0).riskStats)
        assertEquals((100 - 2.1) / 50, stats.average, 1e-9)
        assertEquals(1, stats.count)
    }

    @Test
    fun liquidationKostetGenauMarginUndKaufgebuehr() {
        val request = OrderRequest(OrderType.MARKET, Direction.LONG, quantity = 100.0, leverage = 100)
        val open = empty.placed(request)
        assertEquals(100.0, open.usedMargin, 1e-9)
        assertEquals(99.5, checkNotNull(open.open.single().liquidationPrice), 1e-9)
        assertEquals("nie mehr als die Margin", -110.0, open.open.single().resultAt(50.0), 1e-9)
        val gone = open.after(98.0, 98.0, 90.0, 97.0).closed.single()
        assertEquals(ExitReason.LIQUIDATION, gone.exitReason)
        assertEquals(-110.0, checkNotNull(gone.result), 1e-9)
    }

    /** Beim Ausstieg zu diesem Kurs bleibt nach Gebühren und Funding genau 0 übrig. */
    @Test
    fun stopLossAufEinstiegEndetBeiNull() {
        Direction.entries.forEach { direction ->
            val request = OrderRequest(OrderType.MARKET, direction, quantity = 100.0, leverage = 10)
            val open = empty.placed(request).open.single()
            listOf(open, open.copy(funding = 3.0)).forEach {
                assertEquals("$direction, Funding ${it.funding}", 0.0, it.resultAt(it.breakEven), 1e-9)
            }
            val better = if (direction == Direction.LONG) open.breakEven > open.entry else open.breakEven < open.entry
            assertTrue("die Gebühren sind gedeckt", better)
        }
    }

    @Test
    fun tradesEinerGruppeDerNeuesteZuerst() {
        val done = empty.placed(market, "a").placed(market, "b").placed(market, "c").after(100.0, 111.0, 99.0, 104.0)
        val entry = JournalEntry(Setup.BREAKOUT, setOf(Mistake.STOP_TOO_TIGHT))
        val noted = done.copy(journal = mapOf("a" to entry, "b" to entry.copy(mistakes = emptySet())))
        fun ids(group: TradeGroup) = noted.tradesIn(group).map { it.first().id }
        assertEquals(done.closed.map { it.id }.filter { it != "c" }.reversed(), ids(TradeGroup.BySetup(Setup.BREAKOUT)))
        assertEquals(listOf("a"), ids(TradeGroup.ByMistake(Mistake.STOP_TOO_TIGHT)))
        assertEquals(emptyList<String>(), ids(TradeGroup.ByMistake(Mistake.NO_PLAN)))
        val trade = noted.tradesIn(TradeGroup.ByMistake(Mistake.STOP_TOO_TIGHT)).single()
        assertEquals((100 - 2.1) / 50, checkNotNull(trade.riskMultiple), 1e-9)
        assertNull("ohne Stop-Loss kein R", trade.map { it.copy(plannedStop = null) }.riskMultiple)
    }

    private val eightHours = 8 * 60 * 60 * 1000L

    @Test
    fun longMitHebelZahltFundingAlleAchtStunden() {
        val request = OrderRequest(OrderType.MARKET, Direction.LONG, quantity = 100.0, leverage = 10)
        val open = empty.placed(request, at = 0)
        val flat = Candle(100.0, 100.0, 100.0, 100.0, 0)
        val half = open.with(open.advance(flat, 0, eightHours / 2, hasGaps = true))
        assertEquals("noch keine Zahlung", 0.0, half.open.single().funding, 0.0)
        val paid = half.with(half.advance(flat, eightHours / 2, eightHours, hasGaps = true))
        assertEquals(1.0, paid.open.single().funding, 1e-9)
        assertEquals("schon bezahlt", half.available - 1, paid.available, 1e-9)
        val closed = paid.open.single().closed(100.0, ExitReason.MANUAL, at = 3 * eightHours)
        assertEquals(3.0, closed.funding, 1e-9)
        assertEquals("zwei Gebühren und Funding", -23.0, checkNotNull(closed.result), 1e-9)
    }

    @Test
    fun shortErhaeltFundingUndKaufOhneHebelZahltKeines() {
        fun after(direction: Direction, leverage: Int) =
            empty.placed(OrderRequest(OrderType.MARKET, direction, quantity = 10.0, leverage = leverage), at = 0)
                .open.single().closed(100.0, ExitReason.MANUAL, at = eightHours).funding
        assertEquals(-0.1, after(Direction.SHORT, 1), 1e-9)
        assertEquals(0.0, after(Direction.LONG, 1), 0.0)
    }

    @Test
    fun hebelVergleichZeigtWannDieLiquidationKommt() {
        val request = OrderRequest(OrderType.MARKET, Direction.LONG, quantity = 20.0, leverage = 2)
        val open = empty.placed(request, at = 0)
        assertEquals("erst nach dem Trade", emptyList<LeverageResult>(), open.open.single().leverageComparison())
        val dipped = open.with(open.advance(Candle(100.0, 111.0, 95.0, 110.0, 0), 0, 1, hasGaps = true))
        val results = dipped.open.single().closed(110.0, ExitReason.MANUAL, at = 2).leverageComparison()
        assertEquals(listOf(1, 2, 10, 100), results.map { it.leverage })
        assertEquals("Tief bei 95, 100x endet bei 99.5", listOf(false, false, false, true), results.map { it.isLiquidated })
        assertEquals(listOf(false, true, false, false), results.map { it.isOwn })
        assertEquals("ganze Margin und Gebühr", -1_100.0, results.last().result, 1e-9)
        assertEquals(1_000 - 10 - 11.0, results[2].result, 1e-9)
    }

    @Test
    fun limitReserviertGeldUndWirdZurPosition() {
        val waiting = empty.placed(market.copy(type = OrderType.LIMIT, trigger = 98.0))
        assertTrue(waiting.open.isEmpty())
        assertEquals(10_000 - 980.98, waiting.available, 1e-9)
        val still = waiting.after(100.0, 101.0, 99.0, 100.0)
        assertEquals(1, still.pending.size)
        val filled = still.after(100.0, 101.0, 97.0, 99.0, from = 101)
        assertTrue(filled.pending.isEmpty())
        val position = filled.open.single()
        assertEquals(98.0, position.entry, 0.0)
        assertEquals("a", position.id)
        assertEquals(10_000 - 980.0, filled.available, 1e-9)
    }

    @Test
    fun auftragVerfaelltJenseitsSeinerMarken() {
        val waiting = empty.placed(market.copy(type = OrderType.STOP, trigger = 102.0))
        val gap = waiting.after(112.0, 115.0, 111.0, 113.0)
        assertEquals(OrderStatus.REJECTED, gap.orders.single().status)
        assertTrue(gap.positions.isEmpty())
        assertEquals(10_000.0, gap.available, 0.0)
    }

    /** Eröffnet ein Stop viel höher, kostet er mehr als reserviert. Ohne Geld dafür verfällt er. */
    @Test
    fun auftragOhneGenugGeldVerfaellt() {
        val all = OrderRequest(OrderType.STOP, Direction.LONG, quantity = 97.0, trigger = 102.0)
        val gap = empty.placed(all).after(120.0, 121.0, 119.0, 120.0)
        assertEquals(OrderStatus.REJECTED, gap.orders.single().status)
    }

    @Test
    fun ungueltigeAuftraegeWerdenNichtAngenommen() {
        fun refused(request: OrderRequest) = assertNull(empty.place(request, 100.0, 1, "x"))
        refused(market.copy(quantity = 0.0))
        refused(market.copy(quantity = 100.0))
        refused(market.copy(stopLoss = 101.0))
        refused(market.copy(leverage = 100))
        refused(market.copy(type = OrderType.LIMIT, trigger = 101.0))
        refused(market.copy(type = OrderType.STOP, trigger = 99.0))
    }

    @Test
    fun uebungenBindenKeinGeld() {
        val exercise = empty.placed(market).positions.single().copy(market = "uebung-01", liquidationPrice = null)
        val ledger = empty.copy(positions = listOf(exercise))
        assertTrue(ledger.open.isEmpty())
        assertEquals(10_000.0, ledger.available, 0.0)
        assertEquals(1, ledger.after(10.0, 10.0, 10.0, 10.0).positions.count { it.isOpen })
    }

    @Test
    fun nachDerPauseZaehltDerVerlaufSeitDerLetztenPruefung() {
        val open = empty.placed(market)
        val spans = listOf(PriceSpan(200, 94.0, 99.0, 94.0), PriceSpan(50, 90.0, 120.0, 100.0), PriceSpan(150, 100.0))
        val stopped = open.follow(spans).closed.single()
        assertEquals(95.0, checkNotNull(stopped.exit), 0.0)
        assertEquals(200L, stopped.closedAt)
        val still = open.follow(spans.drop(1))
        assertEquals(150L, still.positions.single().checkedUntil)
        assertEquals(false, still.isEvent)
    }

    /** Kurse in Dollar, Konto in Franken: Ein Dollar ist hier 0.8 Franken wert. */
    @Test
    fun kontoInFrankenRechnetDollarUm() {
        val request = market.copy(leverage = 10)
        val open = empty.with(checkNotNull(empty.place(request, 100.0, 100, "a", rate = 0.8)))
        val position = open.open.single()
        assertEquals(80.0, position.margin, 1e-9)
        assertEquals(40.0, checkNotNull(position.risk), 1e-9)
        assertEquals(100.0, position.entry, 0.0)
        val done = open.after(100.0, 111.0, 99.0, 104.0).closed.single()
        assertEquals((100 - 2.1) * 0.8, checkNotNull(done.result), 1e-9)
        val waiting = request.copy(type = OrderType.LIMIT, trigger = 98.0)
        val order = empty.with(checkNotNull(empty.place(waiting, 100.0, 100, "b", rate = 0.8)))
        assertEquals((98 + 0.98) * 0.8, order.reserved, 1e-9)
        assertEquals(78.4, order.after(100.0, 101.0, 97.0, 99.0).open.single().margin, 1e-9)
    }

    @Test
    fun offeneTradesInFrankenWerdenZuDollar() {
        val old = empty.placed(market.copy(leverage = 5)).placed(market.copy(type = OrderType.LIMIT, trigger = 98.0), "b")
        val new = old.with(old.inDollars(0.8))
        val (before, after) = old.open.single() to new.open.single()
        assertEquals(125.0, after.entry, 1e-9)
        assertEquals(118.75, checkNotNull(after.stopLoss), 1e-9)
        assertEquals(checkNotNull(before.liquidationPrice) / 0.8, checkNotNull(after.liquidationPrice), 1e-9)
        assertEquals("gleiches Ergebnis in Franken", before.resultAt(104.0), after.resultAt(130.0), 1e-9)
        assertEquals(checkNotNull(before.risk), checkNotNull(after.risk), 1e-9)
        assertEquals(old.available, new.available, 1e-9)
        assertEquals(122.5, checkNotNull(new.pending.single().triggerPrice), 1e-9)
        assertEquals("nur einmal", LedgerChange(), new.inDollars(0.8))
        val closed = old.after(100.0, 111.0, 99.0, 104.0)
        assertTrue(closed.inDollars(0.8).positions.isEmpty())
    }

    /** Der verkaufte Teil trägt seinen Anteil, der Rest läuft weiter. Zusammen ist es ein Trade. */
    @Test
    fun teilweiseSchliessenVerliertKeinGeld() {
        val open = empty.placed(market)
        val half = open.with(open.closePart(open.open.single(), share = 0.5, price = 110.0, at = 200))
        assertEquals(500.0, half.usedMargin, 1e-9)
        assertEquals(5 * 10 - 5 * 210 * FEE_RATE, checkNotNull(half.closed.single().result), 1e-9)
        assertEquals(25.0, checkNotNull(half.open.single().risk), 1e-9)
        assertEquals("a", half.closed.single().tradeId)
        val done = half.with(half.closePart(half.open.single(), share = 0.5, price = 110.0, at = 210))
            .after(105.0, 105.0, 105.0, 105.0, from = 220)
        assertEquals("jeder Teil hat seine eigene ID", 3, done.positions.map { it.id }.toSet().size)
        val whole = open.with(LedgerChange(positions = listOf(open.open.single().closed(110.0, ExitReason.MANUAL, 200))))
        val rest = done.with(LedgerChange(positions = listOf(done.open.single().closed(110.0, ExitReason.MANUAL, 230))))
        assertEquals(whole.balance, rest.balance, 1e-9)
        assertEquals(1, rest.stats?.count)
        assertEquals(checkNotNull(whole.riskStats).average, checkNotNull(rest.riskStats).average, 1e-9)
    }

    @Test
    fun bisherigesFundingTeiltSichAuf() {
        val open = empty.placed(market.copy(leverage = 2))
        val position = open.open.single()
        val day = 24 * 60 * 60 * 1000L
        val half = open.with(open.closePart(position, share = 0.25, price = 100.0, at = day))
        val whole = position.closed(100.0, ExitReason.MANUAL, day).funding
        assertTrue(whole > 0)
        assertEquals(whole, half.positions.sumOf { it.funding }, 1e-9)
        assertEquals(whole / 4, half.closed.single().funding, 1e-9)
    }

    /** Zwei Teile desselben Trades sind ein Verlust, Übungen keiner. */
    @Test
    fun verlusteDesTagesZaehlenProTrade() {
        val day = 24 * 60 * 60 * 1000L
        val open = empty.placed(market).placed(market, id = "b")
        val (first, second) = open.open
        val part = open.with(open.closePart(first, share = 0.5, price = 96.0, at = day))
        val ledger = part.with(
            LedgerChange(
                positions = listOf(
                    part.open.first { it.id == "a" }.closed(96.0, ExitReason.MANUAL, day),
                    second.closed(109.0, ExitReason.MANUAL, day),
                    second.copy(id = "c", market = "uebung").closed(96.0, ExitReason.MANUAL, day),
                ),
            ),
        )
        assertEquals(1, ledger.lossesOn(LocalDate.of(1970, 1, 2), ZoneOffset.UTC))
        assertEquals(0, ledger.lossesOn(LocalDate.of(1970, 1, 3), ZoneOffset.UTC))
    }
}
