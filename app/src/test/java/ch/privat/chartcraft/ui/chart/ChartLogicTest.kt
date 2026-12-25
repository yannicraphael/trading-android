package ch.privat.chartcraft.ui.chart

import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.ChartPath
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.FibLevel
import ch.privat.chartcraft.domain.candles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartLogicTest {
    @Test
    fun ausschnittBleibtInDenDaten() {
        val start = ChartViewport.latest(140)
        assertEquals(ChartViewport(0f, 140f), start)
        assertEquals(ChartViewport(100f, 200f), ChartViewport.latest(300))

        val zoomed = start.zoomBy(2f, focus = 1f, total = 140)
        assertEquals(ChartViewport(70f, 70f), zoomed)
        assertEquals(zoomed, zoomed.panBy(500f, 140))
        assertEquals(0f, zoomed.panBy(-500f, 140).firstIndex)
        assertEquals(15f, start.zoomBy(100f, 0.5f, 140).visibleCount)
        assertEquals("bis 500 Kerzen", 500f, ChartViewport.latest(900).zoomBy(0.01f, 0.5f, 900).visibleCount)
        assertEquals(start, zoomed.zoomBy(0.01f, 0.5f, 140))
        assertEquals(ChartViewport(0f, 12f), ChartViewport.latest(12).zoomBy(3f, 0.5f, 12))
    }

    @Test
    fun preisbereichUmfasstKerzenUndZeichnungen() {
        val candles = listOf(Candle(100.0, 110.0, 95.0, 105.0, 1))
        val range = priceRange(candles, listOf(Drawing.HorizontalLine("a", 120.0)))
        assertTrue(range.low < 95.0 && range.high > 120.0)
        // Ein sehr weites Fibonacci-Ziel darf den Kurs nicht zusammendrücken.
        val far = Drawing.FibProjection("b", Anchor(0, 95.0), Anchor(1, 110.0), Anchor(2, 105.0))
        assertTrue(priceRange(candles, listOf(far)).high < 120.0)
        val flat = priceRange(listOf(Candle(5.0, 5.0, 5.0, 5.0, 0)), emptyList())
        assertTrue(flat.size > 0)
    }

    @Test
    fun logarithmischeAchseSetztGleicheProzenteAufGleicheAbstaende() {
        val candles = listOf(Candle(100.0, 1600.0, 100.0, 400.0, 1))
        val range = priceRange(candles, emptyList(), logarithmic = true)
        assertTrue(range.low > 0 && range.low < 100.0 && range.high > 1600.0)
        val first = range.fractionOf(100.0) - range.fractionOf(200.0)
        assertEquals(first, range.fractionOf(800.0) - range.fractionOf(1600.0), 1e-9)
        assertEquals(400.0, range.priceAt(range.fractionOf(400.0)), 1e-6)
        val linear = priceRange(candles, emptyList())
        assertEquals(400.0, linear.priceAt(linear.fractionOf(400.0)), 1e-6)
    }

    @Test
    fun achseHatRundeWerte() {
        assertEquals(listOf(100.0, 110.0, 120.0, 130.0), axisSteps(PriceRange(98.0, 133.0), 5))
        assertEquals(listOf(0.5, 1.0), axisSteps(PriceRange(0.3, 1.2), 2))
        val decades = axisSteps(PriceRange(4.0, 150_000.0, logarithmic = true), 5)
        assertEquals(listOf(10.0, 100.0, 1_000.0, 10_000.0, 100_000.0), decades)
    }

    @Test
    fun beschreibungNenntDieWendepunkte() {
        val path = ChartPath(listOf(Anchor(0, 100.0), Anchor(20, 130.0), Anchor(35, 110.0), Anchor(50, 120.0)), 3, 1.0)
        val points = turningPoints(path.candles())
        assertEquals(4, points.size)
        listOf(100.0, 130.0, 110.0, 120.0).zip(points).forEach { (e, a) -> assertEquals(e, a, 1.0) }
        assertEquals(emptyList<Double>(), turningPoints(emptyList()))
    }

    @Test
    fun neueKerzeRuecktInsBildOhneDieVergroesserungZuAendern() {
        assertEquals(ChartViewport(40f, 60f), ChartViewport.latest(100, limit = 60f))
        assertEquals(ChartViewport(41f, 60f), ChartViewport(10f, 60f).toLatest(101))
    }

    @Test
    fun markenDesTradesSindImmerImBild() {
        val candles = List(30) { Candle(100.0, 101.0, 99.0, 100.0, 1_000) }
        val lines = listOf(PriceLine(PriceLineKind.STOP_LOSS, 90.0), PriceLine(PriceLineKind.TAKE_PROFIT, 120.0))
        val range = priceRange(candles, emptyList(), lines)
        assertTrue(range.low < 90.0 && range.high > 120.0)
    }

    @Test
    fun beschriftungenUeberdeckenSichNicht() {
        val levels = listOf(0.236, 0.382, 0.5, 0.618, 0.786).map { FibLevel("a", it, it * 100) }
        val y = { level: FibLevel -> level.price.toFloat() }
        assertEquals(5, readableLevels(levels, 10f, y).size)
        assertEquals(listOf(0.618, 0.382), readableLevels(levels, 20f, y).map { it.ratio })
    }

    @Test
    fun engeSchilderRueckenAuseinander() {
        fun spread(vararg y: Float) = spread(y.toList(), gap = 10f, top = 5f, bottom = 95f)
        assertEquals("genug Platz", listOf(60f, 20f), spread(60f, 20f))
        assertEquals("beide weichen gleich weit aus", listOf(45f, 55f, 80f), spread(49f, 51f, 80f))
        assertEquals("die Reihenfolge bleibt", listOf(55f, 45f), spread(51f, 49f))
        assertEquals("nicht über den Rand", listOf(5f, 15f), spread(0f, 4f))
        assertEquals(listOf(85f, 95f), spread(94f, 99f))
        assertEquals(emptyList<Float>(), spread())
    }

    @Test
    fun einAusreisserDruecktDieAnderenVolumenNichtFlach() {
        val usual = List(40) { 100L + it }
        assertEquals(139f, volumeScale(usual))
        assertTrue(volumeScale(usual + 9_000L) < 250f)
        assertEquals(1f, volumeScale(listOf(0L, 0L)))
    }
}
