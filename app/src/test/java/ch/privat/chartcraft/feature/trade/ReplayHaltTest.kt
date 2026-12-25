package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.data.content.CandleArchive
import ch.privat.chartcraft.data.user.SavedDrawing
import ch.privat.chartcraft.data.user.TimePoint
import ch.privat.chartcraft.data.user.look
import ch.privat.chartcraft.data.user.toJson
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.LineExtension
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplayHaltTest {
    private fun archive(vararg closes: Double) =
        CandleArchive(0, 10, closes.map { Candle(it, it + 1, it - 1, it, 1) })

    private fun line(tool: DrawingTool, vararg points: Pair<Long, Double>) =
        SavedDrawing("a", "r", tool.name, points.map { TimePoint(it.first, it.second) }.toJson(), 1).withHalt(true)

    private fun CandleArchive.halts(line: SavedDrawing) =
        candles.indices.filter { haltAt(it, listOf(line)) != null }

    @Test
    fun haeltNurBeiDerErstenBeruehrungAn() {
        val level = line(DrawingTool.HORIZONTAL_LINE, 0L to 105.0)
        assertEquals(listOf(2, 6), archive(100.0, 102.0, 104.5, 105.0, 105.5, 110.0, 105.0).halts(level))
    }

    @Test
    fun kursluckeUeberDieLinieZaehltAlsBeruehrung() {
        assertEquals(listOf(1), archive(100.0, 110.0, 112.0).halts(line(DrawingTool.HORIZONTAL_LINE, 0L to 105.0)))
    }

    @Test
    fun trendlinieLaeuftNachRechtsWeiter() {
        val trend = line(DrawingTool.TREND_LINE, 0L to 90.0, 10L to 92.0)
        assertEquals(LineExtension.RIGHT, trend.look().style.extension)
        val falling = archive(100.0, 100.0, 100.0, 100.0, 98.5)
        assertEquals(listOf(4), falling.halts(trend))
        assertEquals(98.0, falling.haltAt(4, listOf(trend))?.price)
    }

    @Test
    fun strahlNachLinksHaeltNieAn() {
        val ray = line(DrawingTool.RAY, 10L to 95.0, 0L to 95.0)
        assertEquals(emptyList<Int>(), archive(100.0, 100.0, 90.0, 100.0).halts(ray))
    }

    @Test
    fun ohneGlockeOderLiveLaeuftAllesWeiter() {
        val level = line(DrawingTool.HORIZONTAL_LINE, 0L to 105.0)
        assertEquals(emptyList<Int>(), archive(100.0, 110.0).halts(level.withHalt(false)))
        assertFalse(level.copy(replayId = null).canHalt)
        assertTrue(level.canHalt)
        assertFalse(line(DrawingTool.RECTANGLE, 0L to 1.0, 10L to 2.0).canHalt)
    }
}
