package ch.privat.chartcraft.data.user

import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.DrawingTool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChartDrawingsTest {

    private fun saved(tool: String, json: String) = SavedDrawing("z1", null, tool, json, updatedAt = 1)

    @Test
    fun zeichnungHaengtAnDerZeitUndNichtAnDerKerze() {
        val json = listOf(TimePoint(4_000, 100.5), TimePoint(8_000, 120.0)).toJson()
        DrawingTool.entries.filter { it.points == 2 }.forEach { tool ->
            val expected = tool.create("z1", listOf(Anchor(2, 100.5), Anchor(4, 120.0)))
            assertEquals(expected, saved(tool.name, json).toDrawing { (it / 2_000).toInt() })
        }
    }

    @Test
    fun unbekannteZeichnungenWerdenNurNichtAngezeigt() {
        assertNull(saved("LASER", "[]").toDrawing { 0 })
        assertNull(saved(DrawingTool.TREND_LINE.name, "kaputt").toDrawing { 0 })
        assertNull(saved(DrawingTool.TREND_LINE.name, "[]").toDrawing { 0 })
    }
}
