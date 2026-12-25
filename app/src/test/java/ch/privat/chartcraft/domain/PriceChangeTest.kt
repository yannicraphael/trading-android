package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PriceChangeTest {
    private val series = PriceSeries(
        candles = listOf(Candle(10.0, 12.0, 9.0, 11.0, 5), Candle(11.0, 13.0, 10.0, 12.0, 5)),
        times = listOf(0, 100),
        stepMs = 100,
    )

    @Test
    fun rechnetBetragUndAnteil() {
        val change = checkNotNull(priceChange(100.0, 95.0))
        assertEquals(-5.0, change.amount, 0.0)
        assertEquals(-0.05, change.share, 1e-9)
        assertNull(priceChange(null, 95.0))
        assertNull(priceChange(100.0, null))
    }

    @Test
    fun laufendeKerzeUebernimmtDenKurs() {
        assertEquals(Candle(11.0, 14.0, 10.0, 14.0, 5), series.withPrice(14.0, 150).candles.last())
        assertEquals(Candle(11.0, 13.0, 8.0, 8.0, 5), series.withPrice(8.0, 199).candles.last())
        assertEquals("ein älterer Kurs ändert nichts", series, series.withPrice(14.0, 99))
    }

    @Test
    fun nachDemEndeDerKerzeBeginntEineNeue() {
        val next = series.withPrice(14.0, 350)
        assertEquals(listOf(0L, 100L, 300L), next.times)
        assertEquals(Candle(12.0, 14.0, 12.0, 14.0, 0), next.candles.last())
        assertEquals(series.candles, next.candles.dropLast(1))
    }
}
