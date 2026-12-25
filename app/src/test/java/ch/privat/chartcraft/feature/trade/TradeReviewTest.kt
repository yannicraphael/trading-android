package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.data.content.CandleArchive
import ch.privat.chartcraft.data.market.ChartRange
import ch.privat.chartcraft.data.user.BITCOIN
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.closed
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.ExitReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TradeReviewTest {
    private val step = 4 * 60 * 60 * 1_000L
    private val archive = CandleArchive(0, step, List(2_000) { Candle(100.0, 101.0, 99.0, 100.0, 1) })

    /** Einstieg zum Schluss der Kerze 99. */
    private val open = Position(
        "p", "REPLAY-1", "r", BITCOIN, Direction.LONG, quantity = 1.0, entry = 100.0, leverage = 1, margin = 100.0,
        feeRate = 0.0, liquidationPrice = null, stopLoss = 95.0, takeProfit = null, openedAt = 100 * step,
        checkedUntil = 110 * step, exit = null, exitReason = null, ambiguous = false, closedAt = null, updatedAt = 1,
    )
    private val closed = open.closed(105.0, ExitReason.MANUAL, 110 * step)

    @Test
    fun laufendesReplayVerraetNieDieZukunft() {
        assertEquals(109 * step, archive.around(open, known = null).times.last())
        assertEquals(109 * step, archive.around(open, known = 109).times.last())
        assertEquals(112 * step, archive.around(closed, known = 112).times.last())
    }

    @Test
    fun nachDemReplayZeigtDerChartWieEsWeiterging() {
        val series = archive.around(closed, known = null)
        assertEquals(129 * step, series.times.last())
        val data = series.review(closed, hideDate = true, "Ein", "Aus")
        assertNull(data.axis)
        val (entry, exit) = data.drawings.filterIsInstance<Drawing.Mark>()
        assertEquals(99 to 109, entry.at.index to exit.at.index)
        assertTrue(exit.above && !entry.above)
        assertTrue(series.reviewViewport(closed).firstIndex < 99f)
    }

    @Test
    fun langerTradeStehtInTageskerzen() {
        val long = closed.copy(closedAt = 1_000 * step)
        assertEquals(6 * step, archive.around(long, known = null).stepMs)
        // Die Kursgeschichte endet mitten im Tag, der letzte Tag bleibt angebrochen.
        val atEnd = closed.copy(openedAt = 1_950 * step, closedAt = 2_000 * step)
        assertEquals(1_999 * step, archive.around(atEnd, known = null).times.last())
    }

    @Test
    fun zeitraumFuerLiveTrades() {
        val day = 6 * step
        fun range(days: Int) = rangeFor(openedAt = 0, now = days * day + 1)
        assertEquals(listOf(ChartRange.DAY, ChartRange.WEEK, ChartRange.MONTH), listOf(range(0), range(6), range(29)))
        assertEquals(ChartRange.YEAR, range(300))
        assertNull(range(400))
    }
}
