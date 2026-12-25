package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun projektionSetztAmEndeDerKorrekturAn() {
        val targets = PROJECTION_RATIOS.map { projection(100.0, 150.0, 130.0, it) }
        assertPrices(listOf(160.9, 180.0, 193.6, 210.9, 260.9), targets)
    }

    @Test
    fun extensionLaeuftUeberDenAnfangDerBewegungHinaus() {
        val up = Drawing.FibExtension("a", Anchor(0, 100.0), Anchor(9, 140.0)).fibLevels()
        assertPrices(listOf(89.12, 75.28, 35.28), up.map { it.price })
        val down = Drawing.FibExtension("b", Anchor(0, 140.0), Anchor(9, 100.0)).fibLevels()
        assertPrices(listOf(150.88, 164.72, 204.72), down.map { it.price })
    }

    @Test
    fun expansionSetztAmEndeDerBewegungAn() {
        val up = Drawing.FibExpansion("a", Anchor(0, 100.0), Anchor(9, 140.0)).fibLevels()
        assertPrices(listOf(150.88, 164.72, 204.72), up.map { it.price })
        val down = Drawing.FibExpansion("b", Anchor(0, 140.0), Anchor(9, 100.0)).fibLevels()
        assertPrices(listOf(89.12, 75.28, 35.28), down.map { it.price })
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

    @Test
    fun eigeneNiveausKommenDazu() {
        val tool = DrawingTool.FIB_RETRACEMENT
        val style = DrawingStyle()
        val ratio = checkNotNull(style.newRatio("88.6", tool))
        assertEquals(0.886, ratio, 0.0)
        val own = style.copy(extraRatios = setOf(ratio))
        assertEquals(RETRACEMENT_RATIOS + 0.886, own.ratiosOf(tool))
        assertEquals(own, drawingStyle(own.toJson()))
        val fib = Drawing.FibRetracement("a", Anchor(0, 100.0), Anchor(9, 200.0))
        assertEquals(111.4, fib.fibLevels(own.ratiosOf(tool)).last().price, 1e-9)
        listOf("", "61.8", "abc", "-5", "1001").forEach { assertNull(it, style.newRatio(it, tool)) }
        assertNull(own.newRatio("88.6", tool))
        assertEquals(emptyList<Double>(), own.ratiosOf(DrawingTool.TREND_LINE))
    }
}
