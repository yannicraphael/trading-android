package ch.privat.chartcraft.feature.simulator

import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.TradePlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TradeDraftTest {
    @Test
    fun gueltigeEingabeErgibtDenPlan() {
        val draft = TradeDraft(Direction.LONG, close = 100.0, stopText = "95", targetText = "110,5")
        assertEquals(TradePlan(Direction.LONG, 95.0, 110.5), draft.plan)
        assertEquals(-0.05, checkNotNull(draft.risk), 1e-9)
        assertEquals(0.105, checkNotNull(draft.chance), 1e-9)
        assertEquals(2.1, checkNotNull(draft.riskReward), 1e-9)
    }

    @Test
    fun fehlerStehenAmRichtigenFeld() {
        val long = TradeDraft(Direction.LONG, close = 100.0, stopText = "100", targetText = "99")
        assertEquals(R.string.stop_error_long, long.stopError)
        assertEquals(R.string.target_error_long, long.targetError)
        assertNull(long.plan)
        val short = TradeDraft(Direction.SHORT, close = 100.0, stopText = "105", targetText = "abc")
        assertNull(short.stopError)
        assertEquals(R.string.price_error, short.targetError)
        assertNull(short.riskReward)
    }

    @Test
    fun schrittknoepfeVeraendernNurLesbareKurse() {
        assertEquals("100.10", stepPrice("100", 1))
        assertEquals("0.00", stepPrice("0.05", -1))
        assertEquals("abc", stepPrice("abc", 1))
    }
}
