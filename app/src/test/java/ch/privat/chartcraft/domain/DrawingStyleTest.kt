package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingStyleTest {
    @Test
    fun stilBleibtBeimSpeichernGleich() {
        val style = DrawingStyle(DrawingColor.PINK, 4, LineDash.DOTTED, 30, LineExtension.BOTH, true, setOf(0.5, 0.786))
        assertEquals(style, drawingStyle(style.toJson()))
    }

    @Test
    fun unbekanntesAusNeuererVersionFaelltAufDieVorgabeZurueck() {
        assertEquals(DrawingStyle(width = 3), drawingStyle("""{"color":"NEON","width":3,"glow":true}"""))
        assertEquals(DrawingStyle(), drawingStyle("{}"))
    }

    @Test
    fun fehlenderOderDefekterStilIstKeiner() {
        assertNull(drawingStyle(null))
        assertNull(drawingStyle("{kaputt"))
    }

    @Test
    fun jedesFibonacciWerkzeugKenntSeineNiveaus() {
        val points = listOf(Anchor(1, 100.0), Anchor(5, 200.0), Anchor(7, 150.0))
        DrawingTool.entries.forEach { tool ->
            val drawing = checkNotNull(tool.create("x", tool.completed(points.take(tool.taps))))
            assertEquals(tool.name, tool.ratios, drawing.fibLevels().map { it.ratio })
        }
    }

    @Test
    fun vorgabeLiegtInDerAuswahl() = DrawingTool.entries.forEach {
        assertTrue(it.factoryStyle.width in LINE_WIDTHS)
        assertTrue(it.factoryStyle.fill in FILL_PERCENTS)
    }
}
