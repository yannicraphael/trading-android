package ch.privat.chartcraft.ui.chart

import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.IndicatorValues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaneRangeTest {
    @Test
    fun macdZeigtImmerDieNulllinie() {
        val (low, high) = paneRange(Indicator.MACD, IndicatorValues(listOf(listOf(null, -4.0, -2.0))), 0..2)
        assertEquals(-4.4, low, 1e-9)
        assertEquals(0.4, high, 1e-9)
    }

    @Test
    fun ohneWerteBleibtEineHoehe() {
        val (low, high) = paneRange(Indicator.MACD, IndicatorValues(listOf(listOf(null, null))), 0..1)
        assertTrue(high > low)
    }

    @Test
    fun rsiLaeuftVonNullBisHundert() {
        assertEquals(0.0 to 100.0, paneRange(Indicator.RSI, IndicatorValues(listOf(listOf(55.0))), 0..0))
    }
}
