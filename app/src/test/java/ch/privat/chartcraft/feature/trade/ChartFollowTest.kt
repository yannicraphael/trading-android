package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.ui.chart.ChartViewport
import org.junit.Assert.assertEquals
import org.junit.Test

private const val ROOM = 10

class ChartFollowTest {

    private fun series(times: LongRange) =
        PriceSeries(times.map { Candle(1.0, 1.0, 1.0, 1.0, 0) }, times.toList(), stepMs = 1)

    @Test
    fun neuesteKerzeBleibtSichtbarUndDerZoomGleich() {
        val old = series(0L..99L)
        val new = series(0L..100L)
        val next = ChartViewport(60f, 50f).follow(old, new, new.candles.size + ROOM)
        assertEquals(ChartViewport(61f, 50f), next)
    }

    @Test
    fun werZurueckgeblaettertHatBleibtAnDerselbenZeit() {
        val old = series(0L..99L)
        val view = ChartViewport(20f, 40f)
        assertEquals(view, view.follow(old, series(0L..100L), 111))
        // Vorne fällt eine Kerze weg, dieselbe Zeit steht darum eine Stelle weiter links.
        assertEquals(ChartViewport(19f, 40f), view.follow(old, series(1L..100L), 110))
    }

    @Test
    fun rutschtDasFensterBleibtDieNeuesteKerzeAmRand() {
        val view = ChartViewport(70f, 40f)
        assertEquals(view, view.follow(series(0L..99L), series(1L..100L), 110))
    }
}
