package ch.privat.chartcraft.ui.chart

import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Drawing
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeAxisTest {
    private val step = 4 * 3_600_000L

    /** 1.1.2024, 00:00 UTC, danach 200 Kerzen zu 4 Stunden. */
    private val axis = TimeAxis(List(200) { 1_704_067_200_000 + it * step }, step, ZoneOffset.UTC)

    @Test
    fun zeitUndKerzePassenAuchAusserhalbDerDatenZusammen() {
        listOf(-7, 0, 5, 199, 215).forEach { assertEquals(it, axis.indexAt(axis.timeAt(it))) }
        assertEquals("mitten in der Kerze", 5, axis.indexAt(axis.timeAt(5) + step / 2))
        assertEquals("vor der ersten", -1, axis.indexAt(axis.timeAt(0) - 1))
    }

    @Test
    fun beschriftungLiegtAnRundenZeitenUndNieZuDicht() {
        val near = axis.labels(ChartViewport(0f, 30f), candleWidth = 30f, minDistance = 72f)
        assertEquals(listOf("12:00", "02.01.", "12:00"), near.take(4).drop(1).map { it.second })
        val far = axis.labels(ChartViewport(0f, 200f), candleWidth = 5f, minDistance = 72f)
        assertTrue(far.zipWithNext().drop(1).all { (a, b) -> (b.first - a.first) * 5 >= 72 })
        val days = TimeAxis(List(800) { it * 86_400_000L }, 86_400_000L, ZoneOffset.UTC)
        val months = days.labels(ChartViewport(0f, 200f), candleWidth = 5f, minDistance = 72f)
        assertTrue(months.all { it.second.matches(Regex("""\d\d\.\d{4}""")) })
    }

    @Test
    fun imArbeitsChartVeraendernZeichnungenDenMassstabNicht() {
        val candles = List(40) { Candle(100.0, 110.0, 90.0, 100.0, 0) }
        val far = listOf(Drawing.HorizontalLine("a", 500.0))
        val plain = priceRange(candles, emptyList(), isWorkspace = true)
        assertEquals(plain, priceRange(candles, far, listOf(PriceLine(PriceLineKind.LIQUIDATION, 300.0)), true))
        val near = priceRange(candles, far, listOf(PriceLine(PriceLineKind.STOP_LOSS, 85.0)), true)
        assertTrue(near.low < 85)
        assertEquals(plain.size * 2, plain.scaledBy(2.0).size, 1e-9)
    }
}
