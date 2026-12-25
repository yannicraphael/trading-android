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
            assertEquals("x", tool.create("x", tool.completed(points.take(tool.taps)))?.id)
            assertNull(tool.create("x", points.take(tool.points - 1)))
        }
    }

    @Test
    fun planSchlaegtDoppelteChanceVorUndKipptNie() {
        fun plan(entry: Double, stop: Double): Drawing.Plan {
            val points = DrawingTool.PLAN.completed(listOf(Anchor(5, entry), Anchor(2, stop)))
            return DrawingTool.PLAN.create("x", points) as Drawing.Plan
        }
        val long = plan(100.0, 98.0)
        assertEquals(Direction.LONG to 104.0, long.direction to long.target.price)
        assertEquals(2.0, long.riskReward, 1e-9)
        assertEquals(Direction.SHORT to 96.0, plan(100.0, 102.0).let { it.direction to it.target.price })
        assertTrue(plan(100.0, 190.0).target.price > 0)
        assertNull("Stop-Loss über dem Einstieg", long.withPoint(1, Anchor(5, 101.0)))
        assertNull("Ziel unter dem Einstieg", long.withPoint(2, Anchor(20, 99.0)))
        assertTrue((long.withPoint(2, Anchor(1, 110.0)) as Drawing.Plan).end > 5)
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

    @Test
    fun schwacherMagnetZiehtNurAusDerNaehe() {
        val near = Anchor(2, 105.8)
        val far = Anchor(2, 120.0)
        assertEquals(near, near.snapped(candles, Magnet.OFF, reach = 1.0))
        assertEquals(Anchor(2, 106.0), near.snapped(candles, Magnet.WEAK, reach = 1.0))
        assertEquals(far, far.snapped(candles, Magnet.WEAK, reach = 1.0))
        assertEquals(Anchor(2, 106.0), far.snapped(candles, Magnet.STRONG, reach = 1.0))
        assertEquals(Anchor(9, 105.8), Anchor(9, 105.8).snapped(candles, Magnet.STRONG, reach = 1.0))
    }

    @Test
    fun jedeZeichnungLaesstSichAnIhrenPunktenVerschieben() {
        val at = listOf(Anchor(1, 100.0), Anchor(2, 106.0), Anchor(4, 103.0))
        DrawingTool.entries.forEach { tool ->
            val drawing = checkNotNull(tool.create("x", tool.completed(at.take(tool.taps))))
            assertEquals(tool, drawing.tool)
            assertEquals(drawing, drawing.withPoints(drawing.points))
            val moved = checkNotNull(drawing.movedBy(candles = 2, price = 5.0, total = 20))
            assertEquals(drawing.points.map { it.price + 5.0 }, moved.points.map { it.price })
            assertEquals(drawing, moved.movedBy(candles = -2, price = -5.0, total = 20))
        }
    }

    @Test
    fun verschiebenHaeltAmRandDerKerzenAn() {
        val line = Drawing.TrendLine("x", Anchor(1, 100.0), Anchor(4, 103.0))
        assertEquals(listOf(0, 3), line.movedBy(-9, 0.0, total = 10)?.points?.map { it.index })
        assertEquals(listOf(6, 9), line.movedBy(9, 0.0, total = 10)?.points?.map { it.index })
    }
}
