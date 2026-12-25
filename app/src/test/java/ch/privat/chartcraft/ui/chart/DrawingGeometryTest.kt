package ch.privat.chartcraft.ui.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingLook
import ch.privat.chartcraft.domain.DrawingStyle
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.LineExtension
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingGeometryTest {
    /** Zehn Kerzen zu 100 Bildpunkten, Preis 0 bis 1000 auf 1000 Bildpunkten. */
    private val plot = Plot(Rect(0f, 0f, 1000f, 1000f), ChartViewport(0f, 10f), PriceRange(0.0, 1000.0), 0 until 10)
    private val line = Drawing.TrendLine("line", Anchor(1, 200.0), Anchor(5, 600.0))
    private val area = Drawing.Rectangle("area", Anchor(0, 100.0), Anchor(8, 900.0))

    private fun middle(a: Offset, b: Offset) = (a + b) / 2f

    @Test
    fun linieIstNurInDerNaeheAntippbar() {
        val on = middle(plot.point(line.a), plot.point(line.b))
        assertEquals(line, plot.drawingsAt(on + Offset(0f, 20f), listOf(line), reach = 24f).firstOrNull())
        assertNull(plot.drawingsAt(on + Offset(0f, 60f), listOf(line), reach = 24f).firstOrNull())
    }

    @Test
    fun trendlinieEndetUndStrahlLaeuftWeiter() {
        val beyond = plot.point(Anchor(8, 900.0))
        assertNull(plot.drawingsAt(beyond, listOf(line), reach = 24f).firstOrNull())
        val ray = Drawing.Ray("ray", line.a, line.b)
        assertEquals(ray, plot.drawingsAt(beyond, listOf(ray), reach = 24f).firstOrNull())
    }

    @Test
    fun linieInEinemRechteckBleibtErreichbar() {
        val on = middle(plot.point(line.a), plot.point(line.b))
        assertEquals(line, plot.drawingsAt(on, listOf(line, area), reach = 24f).firstOrNull())
        assertEquals(area, plot.drawingsAt(on + Offset(0f, 100f), listOf(line, area), reach = 24f).firstOrNull())
    }

    @Test
    fun vonZweiGleichenGewinntDieObere() {
        val on = middle(plot.point(line.a), plot.point(line.b))
        assertEquals("oben", plot.drawingsAt(on, listOf(line, line.copy(id = "oben")), reach = 24f).firstOrNull()?.id)
    }

    @Test
    fun jedesWerkzeugIstAnSeinenGriffenAntippbar() {
        val points = listOf(Anchor(1, 200.0), Anchor(5, 600.0), Anchor(7, 400.0))
        DrawingTool.entries.forEach { tool ->
            val drawing = checkNotNull(tool.create("x", tool.completed(points.take(tool.taps))))
            plot.handles(drawing).forEachIndexed { index, handle ->
                assertEquals(index, plot.handleAt(handle, drawing, reach = 24f))
                assertNotNull(tool.name, plot.drawingsAt(handle, listOf(drawing), reach = 24f).firstOrNull())
            }
        }
    }

    @Test
    fun lupeLiegtImmerGanzImChartUndNieUnterDemFinger() {
        for (x in 0..1000 step 50) {
            for (y in 0..1000 step 50) {
                val finger = Offset(x.toFloat(), y.toFloat())
                val center = loupeCenter(finger, plot.area, radius = 150f, distance = 250f)
                assertTrue("$finger", center.x in 150f..850f && center.y >= 150f)
                assertTrue("$finger", (center - finger).getDistance() > 150f)
            }
        }
    }

    @Test
    fun nochmalsAntippenWaehltDieNaechsteDarunter() {
        val on = middle(plot.point(line.a), plot.point(line.b))
        val hits = plot.drawingsAt(on, listOf(area, line, line.copy(id = "oben")), reach = 24f)
        assertEquals(listOf("oben", "line", "area"), hits.map { it.id })
        assertEquals("oben", hits.after(null)?.id)
        assertEquals("line", hits.after("oben")?.id)
        assertEquals("oben", hits.after("area")?.id)
        assertEquals("line", listOf(line).after("line")?.id)
        assertNull(emptyList<Drawing>().after("line"))
    }

    @Test
    fun verlaengerteTrendlinieIstUeberallAntippbar() {
        val looks = mapOf(line.id to DrawingLook(DrawingStyle(extension = LineExtension.BOTH)))
        listOf(Anchor(0, 100.0), Anchor(8, 900.0)).forEach {
            assertNull(plot.drawingsAt(plot.point(it), listOf(line), reach = 24f).firstOrNull())
            assertEquals(line, plot.drawingsAt(plot.point(it), listOf(line), reach = 24f, looks).firstOrNull())
        }
    }

    @Test
    fun niveausBeginnenBeimErstenPunktUndLassenSichAusblenden() {
        val fib = Drawing.FibRetracement("fib", Anchor(4, 200.0), Anchor(6, 800.0))
        val half = plot.point(Anchor(8, 500.0))
        assertEquals(fib, plot.drawingsAt(half, listOf(fib), reach = 24f).firstOrNull())
        assertNull(plot.drawingsAt(plot.point(Anchor(1, 500.0)), listOf(fib), reach = 24f).firstOrNull())
        val looks = mapOf(fib.id to DrawingLook(DrawingStyle(hiddenRatios = setOf(0.5))))
        assertNull(plot.drawingsAt(half, listOf(fib), reach = 24f, looks).firstOrNull())
    }
}
