package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/** Geprüfte Werte aus dem Brief, Kapitel 4.2. */
class FibonacciTest {
    @Test
    fun retracementAufwaertsUndAbwaerts() {
        val up = RETRACEMENT_RATIOS.map { retracement(100.0, 150.0, it) }
        assertPrices(listOf(138.2, 130.9, 125.0, 119.1, 110.7), up)
        val down = RETRACEMENT_RATIOS.map { retracement(150.0, 100.0, it) }
        assertPrices(listOf(111.8, 119.1, 125.0, 130.9, 139.3), down)
    }

    @Test
    fun extensionSetztAmEndeDerKorrekturAn() {
        val targets = EXTENSION_RATIOS.map { extension(100.0, 150.0, 130.0, it) }
        assertPrices(listOf(160.9, 180.0, 193.6, 210.9, 260.9), targets)
    }

    @Test
    fun clusterBrauchtZweiVerschiedeneMessungen() {
        val first = Drawing.FibRetracement("a", Anchor(0, 100.0), Anchor(9, 150.0)).fibLevels()
        val second = Drawing.FibRetracement("b", Anchor(3, 110.0), Anchor(9, 150.0)).fibLevels()
        val clusters = findClusters(first + second, tolerance = 1.0)
        assertPrices(listOf(118.56, 125.0, 130.0), clusters.map { it.low })
        assertPrices(listOf(119.1, 125.28, 130.9), clusters.map { it.high })
        assertEquals(emptyList<FibCluster>(), findClusters(first, tolerance = 50.0))
    }

    private fun assertPrices(expected: List<Double>, actual: List<Double>) {
        assertEquals("Anzahl", expected.size, actual.size)
        expected.zip(actual).forEach { (e, a) -> assertEquals(e, a, 0.000001) }
    }
}
