package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingToolTest {
    private val candles = listOf(100.0, 102.0, 105.0, 103.0, 101.0, 99.0).map { Candle(it, it + 1, it - 1, it, 1_000) }

    @Test
    fun punktRastetAufDemNaechstenHochOderTiefEin() {
        assertEquals(Anchor(2, 106.0), snapToExtreme(Anchor(1, 104.5), candles))
        assertEquals(Anchor(5, 98.0), snapToExtreme(Anchor(4, 99.0), candles))
    }

    @Test
    fun jedesWerkzeugErgibtMitSeinenPunktenEineZeichnung() {
        val points = listOf(Anchor(0, 100.0), Anchor(2, 106.0), Anchor(4, 103.0))
        DrawingTool.entries.forEach { tool ->
            assertEquals("x", tool.create("x", points.take(tool.points))?.id)
            assertNull(tool.create("x", points.take(tool.points - 1)))
        }
    }

    @Test
    fun zweimalDerselbePunktErgibtKeineZeichnung() {
        val same = listOf(Anchor(2, 106.0), Anchor(2, 106.0))
        assertNull(DrawingTool.TREND_LINE.create("x", same))
        assertNull(DrawingTool.FIB_RETRACEMENT.create("x", same))
    }

    @Test
    fun clusterBrauchtZweiZeichnungenInDerNaeheDesKurses() {
        val visible = List(20) { Candle(125.0, 150.0, 100.0, 125.0, 1_000) }
        val long = Drawing.FibRetracement("a", Anchor(0, 100.0), Anchor(9, 150.0))
        val short = Drawing.FibRetracement("b", Anchor(4, 110.0), Anchor(9, 150.0))
        assertTrue(clusterZones(listOf(long), visible, "Cluster").isEmpty())
        assertTrue(clusterZones(listOf(long, short), visible, "Cluster").any { 125.0 in it.low..it.high })
        val far = listOf(long, short).mapIndexed { index, it ->
            it.copy(start = Anchor(0, it.start.price + 900), end = Anchor(9, it.end.price + 900), id = "$index")
        }
        assertTrue(clusterZones(far, visible, "Cluster").isEmpty())
    }
}
