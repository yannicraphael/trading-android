package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MarginTest {
    @Test
    fun stueckzahlErgibtDasGewaehlteRisiko() {
        val quantity = sizeForRisk(100.0, entry = 100.0, stopLoss = 95.0, available = 10_000.0)
        assertEquals(20.0, quantity, 1e-9)
        assertEquals(-100.0, profit(Direction.LONG, quantity, 100.0, 95.0), 1e-9)
        assertEquals(-100.0, profit(Direction.SHORT, quantity, 100.0, 105.0), 1e-9)
        assertEquals("Hebel ändert das Risiko nicht", quantity, sizeForRisk(100.0, 100.0, 95.0, 10_000.0, 10), 1e-9)
    }

    /** Bei engem SL bräuchte es mehr Geld, als da ist. Margin und Gebühr passen trotzdem ins Konto. */
    @Test
    fun gekauftWirdNieMehrAlsVerfuegbarIst() {
        listOf(1, 10, 100).forEach { leverage ->
            val quantity = sizeForRisk(1e9, 100.0, stopLoss = 99.9, available = 4_000.0, leverage)
            assertEquals(4_000.0, costOf(quantity, 100.0, leverage), 1e-6)
        }
        assertEquals(0.0, sizeForRisk(200.0, 100.0, 99.9, available = 0.0), 0.0)
        assertEquals(0.0, sizeForRisk(200.0, 95.0, 95.0, 10_000.0), 0.0)
        assertEquals(0.0, sizeForRisk(-5.0, 100.0, 95.0, available = 0.0), 0.0)
        assertEquals(0.0, affordable(100.0, entry = 0.0, leverage = 1), 0.0)
    }

    @Test
    fun liquidationsPreiseWieImBrief() {
        val expected = mapOf(5 to 80.5, 10 to 90.5, 25 to 96.5, 50 to 98.5, 100 to 99.5)
        expected.forEach { (leverage, price) ->
            assertEquals(price, liquidationPrice(Direction.LONG, 100.0, leverage), 1e-9)
            assertEquals(200 - price, liquidationPrice(Direction.SHORT, 100.0, leverage), 1e-9)
        }
    }
}
