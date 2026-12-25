package ch.privat.chartcraft.ui.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingTool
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
        assertEquals(line, plot.drawingAt(on + Offset(0f, 20f), listOf(line), reach = 24f))
        assertNull(plot.drawingAt(on + Offset(0f, 60f), listOf(line), reach = 24f))
    }

    @Test
    fun trendlinieEndetUndStrahlLaeuftWeiter() {
        val beyond = plot.point(Anchor(8, 900.0))
        assertNull(plot.drawingAt(beyond, listOf(line), reach = 24f))
        val ray = Drawing.Ray("ray", line.a, line.b)
        assertEquals(ray, plot.drawingAt(beyond, listOf(ray), reach = 24f))
    }

    @Test
    fun linieInEinemRechteckBleibtErreichbar() {
        val on = middle(plot.point(line.a), plot.point(line.b))
        assertEquals(line, plot.drawingAt(on, listOf(line, area), reach = 24f))
        assertEquals(area, plot.drawingAt(on + Offset(0f, 100f), listOf(line, area), reach = 24f))
    }

    @Test
    fun vonZweiGleichenGewinntDieObere() {
        val on = middle(plot.point(line.a), plot.point(line.b))
        assertEquals("oben", plot.drawingAt(on, listOf(line, line.copy(id = "oben")), reach = 24f)?.id)
    }

    @Test
    fun jedesWerkzeugIstAnSeinenGriffenAntippbar() {
        val points = listOf(Anchor(1, 200.0), Anchor(5, 600.0), Anchor(7, 400.0))
        DrawingTool.entries.forEach { tool ->
            val drawing = checkNotNull(tool.create("x", points.take(tool.points)))
            plot.handles(drawing).forEachIndexed { index, handle ->
                assertEquals(index, plot.handleAt(handle, drawing, reach = 24f))
                assertNotNull(tool.name, plot.drawingAt(handle, listOf(drawing), reach = 24f))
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
}
