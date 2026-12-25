package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumberFormatTest {
    private val space = '\u00A0'

    @Test
    fun kurs() {
        assertEquals("1'234.50", NumberFormat.price(1234.5))
        assertEquals("999.00", NumberFormat.price(999.0))
        assertEquals("0.00", NumberFormat.price(0.0))
        assertEquals("−1'234.50", NumberFormat.price(-1234.5))
        assertEquals("110.70", NumberFormat.price(110.69999999999999))
    }

    @Test
    fun sehrGrosseUndKleineKurse() {
        assertEquals("1'234'567'890.12", NumberFormat.price(1_234_567_890.12))
        assertEquals("1'000'000'000'000'000.00", NumberFormat.price(1e15))
        assertEquals("0.00", NumberFormat.price(0.0001))
    }

    @Test
    fun prozentMitVorzeichen() {
        assertEquals("+2.4$space%", NumberFormat.signedPercent(0.024))
        assertEquals("−0.8$space%", NumberFormat.signedPercent(-0.008))
        assertEquals("+2.5$space%", NumberFormat.signedPercent(0.0245))
        assertEquals("+1'234.5$space%", NumberFormat.signedPercent(12.345))
    }

    @Test
    fun nullUndGerundeteNullHabenKeinVorzeichen() {
        listOf(0.0, -0.0, 0.0004, -0.0004).forEach {
            assertEquals("0.0$space%", NumberFormat.signedPercent(it))
        }
        assertEquals("0.0${space}R", NumberFormat.resultInR(-0.04))
        assertEquals("0.00", NumberFormat.price(-0.001))
    }

    @Test
    fun fibonacciNiveau() {
        assertEquals("61.8$space%", NumberFormat.fibLevel(0.618))
        assertEquals("100.0$space%", NumberFormat.fibLevel(1.0))
        assertEquals("261.8$space%", NumberFormat.fibLevel(2.618))
    }

    @Test
    fun verhaeltnisUndErgebnis() {
        assertEquals("1:2.5", NumberFormat.riskReward(2.5))
        assertEquals("1:2.0", NumberFormat.riskReward(2.0))
        assertEquals("+1.8${space}R", NumberFormat.resultInR(1.8))
        assertEquals("−1.4${space}R", NumberFormat.resultInR(-1.4))
        assertEquals("67${space}%", NumberFormat.wholePercent(2.0 / 3))
        assertEquals("+0.21${space}R", NumberFormat.averageInR(0.214))
    }

    @Test
    fun fehlendeWerte() {
        listOf(null, Double.NaN, Double.POSITIVE_INFINITY).forEach {
            assertEquals("–", NumberFormat.price(it))
            assertEquals("–", NumberFormat.signedPercent(it))
            assertEquals("–", NumberFormat.fibLevel(it))
            assertEquals("–", NumberFormat.riskReward(it))
            assertEquals("–", NumberFormat.resultInR(it))
        }
    }

    @Test
    fun kursEingabe() {
        mapOf("99.80" to 99.8, "99,80" to 99.8, " 1'234.50 " to 1234.5, "1’234" to 1234.0, "5." to 5.0, ".5" to 0.5)
            .forEach { (text, expected) -> assertEquals(text, expected, NumberFormat.parsePrice(text)!!, 1e-9) }
        listOf("", ".", "abc", "-5", "1.234,50", "1.2.3", "1e5").forEach { assertNull(it, NumberFormat.parsePrice(it)) }
    }
}
