package ch.privat.chartcraft.data.user

import org.junit.Assert.assertTrue
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.DrawingColor
import ch.privat.chartcraft.domain.DrawingLook
import ch.privat.chartcraft.domain.DrawingStyle
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.factoryStyle
import ch.privat.chartcraft.domain.toJson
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

    /** Im Tageschart liegt ein Punkt von 8 Uhr auf der Kerze des ganzen Tages. */
    @Test
    fun unveraenderterPunktBehaeltSeineGenaueZeit() {
        val before = saved("TREND_LINE", listOf(TimePoint(4_500, 100.0), TimePoint(8_500, 120.0)).toJson())
        val after = before.movedTo(listOf(Anchor(4, 101.0), Anchor(6, 120.0)), { (it / 1_000).toInt() }, { it * 1_000L })
        assertEquals(listOf(TimePoint(4_500, 101.0), TimePoint(6_000, 120.0)).toJson(), after.anchorsJson)
    }

    @Test
    fun zeichnungOhneEigenenStilSiehtAusWieVorgegeben() {
        val line = SavedDrawing("a", null, DrawingTool.HORIZONTAL_LINE.name, "[]", 1)
        assertEquals(DrawingLook(DrawingTool.HORIZONTAL_LINE.factoryStyle), line.look())
        val own = DrawingStyle(DrawingColor.PINK, width = 4)
        assertEquals(DrawingLook(own, "Hoch"), line.copy(styleJson = own.toJson(), label = "Hoch").look())
    }

    @Test
    fun zeichenleisteNimmtHoechstensFuenfWerkzeugeAuf() {
        val full = DrawingBar()
        assertEquals(MAX_FAVORITES, full.favorites.size)
        assertEquals(full, full.toggled(DrawingTool.RAY))
        val changed = full.toggled(DrawingTool.PLAN).toggled(DrawingTool.RAY)
        assertEquals(full.favorites.dropLast(1) + DrawingTool.RAY, changed.favorites)
    }

    @Test
    fun zeichnungInFrankenWirdZuDollar() {
        val old = SavedDrawing("f", null, "TREND_LINE", listOf(TimePoint(1, 80.0), TimePoint(2, 40.0)).toJson(), 1)
        val new = old.inDollars(0.8)
        assertEquals(listOf(TimePoint(1, 100.0), TimePoint(2, 50.0)).toJson(), new.anchorsJson)
        assertTrue(new.inDollars)
    }
}
