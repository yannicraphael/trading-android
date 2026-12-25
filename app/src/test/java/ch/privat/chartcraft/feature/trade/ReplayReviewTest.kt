package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.data.content.CandleArchive
import ch.privat.chartcraft.data.user.Account
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.ReplaySession
import ch.privat.chartcraft.data.user.TradeGroup
import ch.privat.chartcraft.data.user.closed
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.ExitReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplayReviewTest {
    private val step = 4 * 60 * 60 * 1000L
    private val closes = listOf(100.0, 100.0, 90.0, 110.0, 120.0, 105.0, 105.0, 105.0, 130.0)
    private val archive = CandleArchive(0, step, closes.map { Candle(it, it + 1, it - 1, it, 1) })
    private val account = Account("REPLAY-1", AccountKind.REPLAY, 1, Currency.USD, 1_000.0, 0, 0)

    /** Beginnt bei Kerze 1 und steht bei Kerze 7, die letzte ist noch verdeckt. */
    private val replay = ReplaySession(
        id = "x",
        accountId = account.id,
        dataset = "",
        timeframe = "",
        startTime = step,
        currentTime = 7 * step,
        hidden = true,
        startedAt = 0,
        finishedAt = null,
        updatedAt = 0,
    )

    private fun position(id: String, entry: Double, openedAt: Long, replayId: String = "x") = Position(
        id = id,
        accountId = account.id,
        replayId = replayId,
        market = "BTC",
        direction = Direction.LONG,
        quantity = 1.0,
        entry = entry,
        leverage = 1,
        margin = entry,
        feeRate = 0.0,
        liquidationPrice = null,
        stopLoss = entry - 10,
        plannedStop = entry - 10,
        takeProfit = null,
        openedAt = openedAt,
        checkedUntil = openedAt,
        exit = null,
        exitReason = null,
        ambiguous = false,
        closedAt = null,
        updatedAt = 0,
    )

    private fun Position.endedAt(price: Double, at: Long) = closed(price, ExitReason.MANUAL, at)

    private val won = position("a", 90.0, 3 * step).endedAt(120.0, 5 * step)
    private val lost = position("b", 120.0, 5 * step).endedAt(105.0, 6 * step)

    @Test
    fun ohneTradeGibtEsKeineBilanz() {
        assertNull(Ledger(account).review(replay, archive))
        val old = position("alt", 100.0, 0, replayId = "früher").endedAt(150.0, step)
        assertNull(Ledger(account, positions = listOf(old)).review(replay, archive))
    }

    @Test
    fun bilanzVergleichtMitBlossemHalten() {
        val review = checkNotNull(Ledger(account, positions = listOf(lost, won)).review(replay, archive))
        assertEquals("30 gewonnen, 15 verloren", 15.0, review.result, 1e-9)
        assertEquals(listOf(0.0, 0.0, 0.02, 0.03, 0.015, 0.015, 0.015), review.own.map { Math.round(it * 1e6) / 1e6 })
        assertEquals(review.own.size, review.held.size)
        assertEquals("Kauf bei 100, Stand 105, dazu zweimal Gebühren", 0.0479, review.held.last(), 1e-3)
        assertEquals(2, review.stats.count)
        assertEquals(0.5, review.stats.hitRate, 0.0)
        assertEquals("3 R und -1.5 R", 0.75, checkNotNull(review.average), 1e-9)
        assertEquals(30.0, review.best, 1e-9)
        assertEquals(-15.0, review.worst, 1e-9)
        assertEquals(15.0, review.stats.maxDrawdown, 1e-9)
        assertEquals("Ein Tag nach 24 Stunden", 1, review.days)
        assertFalse(review.isAhead)
        assertTrue(review.isCalmer)
        assertFalse(review.hasOpen)
    }

    /** Die verdeckte Kerze mit Kurs 130 darf nirgends durchscheinen. */
    @Test
    fun offenePositionZaehltZumJetzigenKurs() {
        val review = checkNotNull(Ledger(account, positions = listOf(position("a", 90.0, 3 * step))).review(replay, archive))
        assertTrue(review.hasOpen)
        assertEquals(15.0, review.result, 1e-9)
        assertEquals(0.015, review.own.last(), 1e-9)
        assertEquals(0.03, review.own.max(), 1e-9)
    }

    @Test
    fun frueheresReplayVeraendertNurDasStartkapital() {
        val old = position("alt", 100.0, 0, replayId = "früher").endedAt(1_100.0, step)
        val review = checkNotNull(Ledger(account, positions = listOf(old, won)).review(replay, archive))
        assertEquals(30.0, review.result, 1e-9)
        assertEquals("30 auf 2000", 0.015, review.own.last(), 1e-9)
        val trades = Ledger(account, positions = listOf(old, won)).tradesIn(TradeGroup.InReplay("x"))
        assertEquals(listOf("a"), trades.flatten().map { it.id })
    }
}
