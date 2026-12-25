package ch.privat.chartcraft.domain

import ch.privat.chartcraft.ui.chart.label
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IndicatorSettingsTest {
    private val candles = List(60) { Candle(100.0 + it, 104.0 + it, 98.0 + it, 102.0 + it % 7, 10) }

    private fun settings(vararg values: Pair<IndicatorField, Double>) = IndicatorSettings(values.toMap())

    @Test
    fun eigeneLaengeUndQuelleGelten() {
        val own = settings(IndicatorField.LENGTH to 5.0).copy(source = PriceSource.HIGH)
        val average = Indicator.SMA_200.valuesFor(candles, own).lines.single()
        assertEquals(candles.takeLast(5).map { it.high }.average(), checkNotNull(average.last()), 1e-9)
        assertNull(average[3])
        assertEquals("SMA 5 H", Indicator.SMA_200.label(own))
    }

    /** Jeder Indikator rechnet mit den kleinsten und grössten erlaubten Werten ohne Absturz. */
    @Test
    fun grenzwerteSindErlaubt() {
        Indicator.entries.forEach { indicator ->
            listOf(indicator.fields.keys.associateWith { it.min }, indicator.fields.keys.associateWith { it.max }).forEach {
                val result = indicator.valuesFor(candles, IndicatorSettings(it))
                assertTrue(indicator.name, result.lines.all { line -> line.size == candles.size })
                assertTrue(indicator.name, result.lines.flatten().filterNotNull().all { value -> value.isFinite() })
            }
        }
    }

    @Test
    fun namenZeigenDieZahlen() {
        assertEquals("SMA 10", Indicator.SMA_10.label())
        assertEquals("Bollinger 20, 2", Indicator.BOLLINGER.label())
        assertEquals("Stochastik 14, 3, 3", Indicator.STOCHASTIC.label())
        assertEquals("MACD 12, 26, 9", Indicator.MACD.label())
        assertEquals("SAR 0.02, 0.2", Indicator.PARABOLIC_SAR.label())
        assertEquals("RSI 9", Indicator.RSI.label(settings(IndicatorField.LENGTH to 9.0)))
        assertEquals("OBV", Indicator.ON_BALANCE_VOLUME.label())
    }

    @Test
    fun einstellungenBleibenLesbar() {
        val all = mapOf(
            Indicator.RSI to settings(IndicatorField.UPPER_LEVEL to 80.0)
                .copy(color = DrawingColor.PINK, width = 3, dash = LineDash.DOTTED),
        )
        assertEquals(all, indicatorSettings(all.toJson()))
        assertTrue(indicatorSettings(null).isEmpty())
        assertTrue(indicatorSettings("kaputt").isEmpty())
        assertTrue(indicatorSettings("""{"NEU":{}}""").isEmpty())
    }

    @Test
    fun vorgabeWirdNichtGespeichert() {
        val own = IndicatorSettings().with(Indicator.RSI, IndicatorField.LENGTH, 9.0)
        assertEquals(9.0, Indicator.RSI.value(IndicatorField.LENGTH, own), 0.0)
        assertEquals(IndicatorSettings(), own.with(Indicator.RSI, IndicatorField.LENGTH, 14.0))
    }

    @Test
    fun schritteBleibenInDenGrenzen() {
        assertEquals(15.0, IndicatorField.LENGTH.stepped(14.0, 1), 0.0)
        assertEquals(2.0, IndicatorField.LENGTH.stepped(2.0, -1), 0.0)
        assertEquals(0.03, IndicatorField.START_STEP.stepped(0.02, 1), 0.0)
        assertEquals(-105.0, checkNotNull(NumberFormat.parseNumber("−105")), 0.0)
        assertEquals("−100", NumberFormat.plain(-100.0))
        assertNull(NumberFormat.parseNumber("--1"))
    }
}
