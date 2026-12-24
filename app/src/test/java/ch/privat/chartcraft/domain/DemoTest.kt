package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DemoTest {
    private val long = TradePlan(Direction.LONG, stopLoss = 95.0, takeProfit = 110.0)
    private val short = TradePlan(Direction.SHORT, stopLoss = 105.0, takeProfit = 90.0)

    @Test
    fun stueckzahlErgibtDasGewaehlteRisiko() {
        val quantity = positionSize(long, entry = 100.0, balance = 10_000.0, riskShare = 0.01, available = 10_000.0)
        assertEquals(20.0, quantity, 1e-9)
        assertEquals(-100.0, profit(Direction.LONG, quantity, 100.0, 95.0), 1e-9)
        assertEquals(-100.0, profit(Direction.SHORT, quantity, 100.0, 105.0), 1e-9)
    }

    /** Bei engem SL bräuchte es mehr Geld, als da ist. Einsatz und Gebühr passen trotzdem ins Konto. */
    @Test
    fun gekauftWirdNieMehrAlsVerfuegbarIst() {
        val tight = TradePlan(Direction.LONG, stopLoss = 99.9, takeProfit = 110.0)
        val quantity = positionSize(tight, 100.0, 10_000.0, 0.02, available = 4_000.0)
        assertEquals(4_000.0, quantity * 100.0 + fee(quantity, 100.0), 1e-6)
        assertEquals(0.0, positionSize(tight, 100.0, 10_000.0, 0.02, available = 0.0), 0.0)
        assertEquals(0.0, positionSize(long, entry = 95.0, 10_000.0, 0.02, 10_000.0), 0.0)
        assertEquals(0.0, positionSize(long, 100.0, balance = -5.0, 0.02, available = 0.0), 0.0)
    }

    @Test
    fun ersterErreichterKursBeendetDenTrade() {
        val spans = listOf(PriceSpan(3, 94.0, 96.0), PriceSpan(1, 98.0, 104.0), PriceSpan(2, 101.0, 111.0))
        assertEquals(TimedExit(110.0, ExitReason.TAKE_PROFIT, 2), long.firstExit(spans))
        assertEquals(TimedExit(105.0, ExitReason.STOP_LOSS, 2), short.firstExit(spans))
        assertNull(long.firstExit(spans.filter { it.time == 1L }))
        assertNull(long.firstExit(emptyList()))
    }

    @Test
    fun wurdenBeideKurseErreichtZaehltDerStopLoss() {
        val wide = listOf(PriceSpan(1, 80.0, 120.0))
        assertEquals(ExitReason.STOP_LOSS, long.firstExit(wide)?.reason)
        assertEquals(ExitReason.STOP_LOSS, short.firstExit(wide)?.reason)
    }
}
