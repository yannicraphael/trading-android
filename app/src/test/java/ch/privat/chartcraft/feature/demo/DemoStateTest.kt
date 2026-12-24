package ch.privat.chartcraft.feature.demo

import ch.privat.chartcraft.data.user.DemoAccount
import ch.privat.chartcraft.data.user.DemoLedger
import ch.privat.chartcraft.data.user.DemoTrade
import ch.privat.chartcraft.data.user.TradeSource
import ch.privat.chartcraft.data.user.closed
import ch.privat.chartcraft.data.user.result
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.PriceSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DemoStateTest {
    private val account = DemoAccount(1, 10_000.0, 0, 0)

    private fun trade(id: String, source: TradeSource = TradeSource.LIVE) = DemoTrade(
        id, account = 1, source, "BTC", Direction.LONG, stopLoss = 95.0, takeProfit = 110.0, quantity = 10.0,
        entry = 100.0, openedAt = 100, checkedUntil = 100, exit = null, exitReason = null, closedAt = null, updatedAt = 100,
    )

    @Test
    fun kontostandEnthaeltGewinneVerlusteUndGebuehren() {
        val win = trade("a").closed(110.0, ExitReason.TAKE_PROFIT, 300)
        val loss = trade("b").closed(95.0, ExitReason.STOP_LOSS, 200)
        assertEquals(100.0 - 2.1, checkNotNull(win.result), 1e-9)
        assertEquals(-50.0 - 1.95, checkNotNull(loss.result), 1e-9)
        val ledger = DemoLedger(account, listOf(win, loss, trade("c"), trade("d", TradeSource.SIMULATOR)))
        assertEquals(10_045.95, ledger.balance, 1e-9)
        assertEquals(9_045.95, ledger.available, 1e-9)
        assertEquals(listOf("b", "a"), ledger.closed.map { it.id })
        assertEquals(listOf("c"), ledger.open.map { it.id })
        assertEquals(2, ledger.stats?.count)
    }

    @Test
    fun nachDerPauseZaehltDerVerlaufSeitDerLetztenPruefung() {
        val spans = listOf(PriceSpan(50, 90.0, 120.0), PriceSpan(150, 98.0, 102.0), PriceSpan(200, 94.0, 99.0))
        val stopped = checked(listOf(trade("a")), spans, until = 250).single()
        assertEquals(95.0, checkNotNull(stopped.exit), 0.0)
        assertEquals(200L, stopped.closedAt)
        val stillOpen = checked(listOf(trade("a")), spans.take(2), until = 250).single()
        assertNull(stillOpen.exit)
        assertEquals(250L, stillOpen.checkedUntil)
    }
}
