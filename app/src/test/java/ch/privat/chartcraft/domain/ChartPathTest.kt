package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartPathTest {
    private val path = ChartPath(
        points = listOf(Anchor(0, 100.0), Anchor(20, 130.0), Anchor(30, 115.0), Anchor(40, 125.0)),
        seed = 7,
        noise = 2.0,
    )

    @Test
    fun wendepunkteWerdenGenauErreicht() {
        val candles = path.candles()
        assertEquals(41, candles.size)
        assertEquals(100.0, candles.minOf { it.low }, 0.0)
        assertEquals(130.0, candles.maxOf { it.high }, 0.0)
        assertEquals(130.0, candles[20].high, 0.0)
        assertEquals(115.0, candles.drop(20).minOf { it.low }, 0.0)
        assertEquals(125.0, candles.last().close, 0.0)
    }

    @Test
    fun derselbeBauplanErgibtDieselbenKerzen() {
        assertEquals(path.candles(), path.candles())
        assertTrue(path.candles() != path.copy(seed = 8).candles())
    }

    @Test
    fun volumenUndKursluecke() {
        val points = listOf(Anchor(0, 100.0), Anchor(10, 102.0), Anchor(11, 110.0), Anchor(20, 115.0))
        val volumes = listOf(VolumePhase(11, 12, 3.0))
        val candles = ChartPath(points, seed = 7, noise = 1.0, gaps = listOf(11), volumes = volumes).candles()
        assertTrue(candles[11].low > candles[10].high)
        assertTrue(candles[11].volume > 2 * candles[10].volume)
    }

    @Test
    fun vorgegebeneKerzeErsetztNurDieEine() {
        val candles = path.copy(shapes = listOf(CandleShape(25, 120.0, 121.0, 116.0, 120.8))).candles()
        assertEquals(120.0, candles[25].open, 0.0)
        assertEquals(121.0, candles[25].high, 0.0)
        assertEquals(116.0, candles[25].low, 0.0)
        assertEquals(120.8, candles[25].close, 0.0)
        assertEquals(path.candles().take(25), candles.take(25))
        assertEquals(path.candles().drop(27), candles.drop(27))
    }

    @Test(expected = IllegalArgumentException::class)
    fun unmoeglicheKerzeWirdAbgelehnt() {
        CandleShape(1, open = 100.0, high = 99.0, low = 95.0, close = 98.0)
    }
}
