package ch.privat.chartcraft.domain

import ch.privat.chartcraft.domain.ExitReason.LIQUIDATION
import ch.privat.chartcraft.domain.ExitReason.STOP_LOSS
import ch.privat.chartcraft.domain.ExitReason.TAKE_PROFIT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Alle Fälle aus `docs/brief-redesign-v2.md`, Kapitel 4.2: Long ab 100, 10x, SL 95, TP 110. */
class ExecutionTest {
    private val long = Marks(Direction.LONG, stopLoss = 95.0, takeProfit = 110.0, liquidation = 90.5)
    private val noStop = long.copy(stopLoss = null)

    private fun candle(open: Double, high: Double, low: Double, close: Double) = Candle(open, high, low, close, 0)

    @Test
    fun imZweifelGiltDerSchlechtereAusgang() {
        assertEquals("SL vor Liquidation", Exit(95.0, STOP_LOSS), long.exitIn(candle(100.0, 101.0, 90.0, 92.0)))
        assertEquals("SL und TP", Exit(95.0, STOP_LOSS, true), long.exitIn(candle(100.0, 111.0, 94.0, 100.0)))
        assertEquals("ohne SL", Exit(90.5, LIQUIDATION, true), noStop.exitIn(candle(100.0, 111.0, 90.0, 100.0)))
        assertEquals("nur TP", Exit(110.0, TAKE_PROFIT), long.exitIn(candle(100.0, 110.0, 96.0, 101.0)))
        assertNull("nichts", long.exitIn(candle(100.0, 105.0, 96.0, 101.0)))
        val short = Marks(Direction.SHORT, stopLoss = null, takeProfit = 90.0, liquidation = 109.5)
        assertEquals("Short", Exit(109.5, LIQUIDATION), short.exitIn(candle(100.0, 110.0, 99.0, 100.0)))
    }

    @Test
    fun kursSprungZaehltZurEroeffnung() {
        assertEquals(Exit(90.5, LIQUIDATION), long.exitIn(candle(89.0, 91.0, 88.0, 90.0)))
        assertEquals(Exit(94.0, STOP_LOSS), long.exitIn(candle(94.0, 96.0, 93.0, 95.0)))
        assertEquals(Exit(112.0, TAKE_PROFIT), long.exitIn(candle(112.0, 113.0, 90.0, 95.0)))
        // Am Live-Markt gab es die Marke auf dem Weg wirklich.
        assertEquals(Exit(95.0, STOP_LOSS), long.exitIn(candle(89.0, 89.0, 89.0, 89.0), hasGaps = false))
    }

    @Test
    fun einstiegInDerselbenKerze() {
        assertNull("Limit, TP nur Docht", long.exitIn(candle(105.0, 111.0, 99.0, 104.0), OrderType.LIMIT))
        assertEquals("Limit, TP Schluss", 110.0, long.exitIn(candle(105.0, 112.0, 99.0, 111.0), OrderType.LIMIT)?.price)
        val stopWick = long.exitIn(candle(99.0, 106.0, 94.0, 100.0), OrderType.STOP)
        assertEquals("Stop, SL nur Docht", Exit(95.0, STOP_LOSS, true), stopWick)
        val stopTarget = long.exitIn(candle(99.0, 111.0, 98.0, 104.0), OrderType.STOP)
        assertEquals("Stop, TP Docht", Exit(110.0, TAKE_PROFIT), stopTarget)
    }

    @Test
    fun auftraegeWartenAufIhrenKurs() {
        val l = Direction.LONG
        assertEquals(98.0, fillPrice(OrderType.LIMIT, l, 98.0, candle(100.0, 101.0, 97.0, 99.0)))
        assertEquals("besser", 97.0, fillPrice(OrderType.LIMIT, l, 98.0, candle(97.0, 101.0, 96.0, 99.0)))
        assertEquals(98.0, fillPrice(OrderType.LIMIT, l, 98.0, candle(97.0, 101.0, 96.0, 99.0), hasGaps = false))
        assertNull(fillPrice(OrderType.LIMIT, l, 98.0, candle(100.0, 101.0, 99.0, 99.0)))
        assertEquals("schlechter", 104.0, fillPrice(OrderType.STOP, l, 102.0, candle(104.0, 105.0, 101.0, 103.0)))
        assertEquals(97.0, fillPrice(OrderType.STOP, Direction.SHORT, 98.0, candle(97.0, 99.0, 96.0, 99.0)))
    }

    @Test
    fun markenMuessenAufDerRichtigenSeiteLiegen() {
        assertTrue(long.isValidAt(100.0))
        assertFalse("SL jenseits der Liquidation", long.copy(stopLoss = 90.0).isValidAt(100.0))
        assertFalse(long.isValidAt(94.0))
        assertFalse(long.isValidAt(111.0))
        assertTrue(Marks(Direction.LONG, null, null, 90.5).isValidAt(100.0))
        assertTrue(isTriggerValid(OrderType.LIMIT, Direction.LONG, trigger = 98.0, price = 100.0))
        assertFalse(isTriggerValid(OrderType.STOP, Direction.LONG, trigger = 98.0, price = 100.0))
        assertTrue(isTriggerValid(OrderType.STOP, Direction.SHORT, trigger = 98.0, price = 100.0))
    }
}
