package ch.privat.chartcraft.feature.trade

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.ui.chart.ChartViewport
import ch.privat.chartcraft.ui.chart.towards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    /** Eine neue Kerze gleitet herein: Beginn ist das alte Bild, Ende der mitgelaufene Ausschnitt. */
    @Test
    fun eineEinzelneNeueKerzeGleitet() {
        val old = series(0L..99L)
        val view = ChartViewport(70f, 40f)
        val next = series(1L..100L)
        val from = view.stay(old, next, 110)
        val to = view.follow(old, next, 110)
        assertEquals("dieselben Kerzen wie vorher", ChartViewport(69f, 40f), from)
        assertTrue(ReplayState().glides(from, to))
        assertFalse("nichts bewegt sich", ReplayState().glides(to, to))
        assertFalse("grosser Sprung", ReplayState().glides(view, ChartViewport(75f, 40f)))
        assertFalse(ReplayState(isPlaying = true, speed = ReplaySpeed.FAST).glides(from, to))
        assertTrue(ReplayState(isPlaying = true, speed = ReplaySpeed.NORMAL).glides(from, to))
        assertEquals(ChartViewport(69.5f, 40f), from.towards(to, 0.5f))
    }

    @Test
    fun nurWichtigesVibriert() {
        fun event(reason: ExitReason?, filled: Int = 0) =
            TradeNotice.Events(filled, 0, reason, null, Currency.USD, isAmbiguous = false, positionId = null).haptic
        assertEquals(HapticFeedbackType.Reject, event(ExitReason.STOP_LOSS, filled = 1))
        assertEquals(HapticFeedbackType.Confirm, event(ExitReason.TAKE_PROFIT))
        assertEquals(HapticFeedbackType.Confirm, event(null, filled = 1))
        assertNull(event(null))
    }
}
