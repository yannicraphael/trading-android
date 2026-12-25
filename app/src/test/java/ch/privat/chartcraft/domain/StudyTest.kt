package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StudyTest {
    private fun candle(price: Double, volume: Long = 100) = Candle(price, price, price, price, volume)

    /** Die Zahlen stehen als Beispiel im Kapitel VWAP. */
    @Test
    fun vwapGewichtetNachVolumen() {
        val values = volumeWeightedAverage(listOf(candle(100.0, 200), candle(102.0, 300), candle(105.0, 500)))
        assertEquals(103.10, values.last()!!, 0.001)
    }

    @Test
    fun vwapFehltOhneVolumen() {
        assertEquals(listOf(null, 101.0), volumeWeightedAverage(listOf(candle(100.0, 0), candle(101.0, 10))))
    }

    @Test
    fun linienZeigenDieMitteDerSpanne() {
        val values = rangeMiddle(listOf(candle(104.0), candle(112.0), candle(106.0)), 3)
        assertNull(values[1])
        assertEquals(108.0, values[2]!!, 0.001)
    }

    @Test
    fun wolkeReichtUeberDieLetzteKerzeHinaus() {
        val candles = List(100) { candle(100.0 + it) }
        val study = Study.ICHIMOKU.valuesFor(candles)
        val (first, second) = study.cloud!!
        assertEquals(candles.size + Study.ICHIMOKU.lead, first.size)
        assertEquals(first.size, second.size)
        // Letzter Rand: Mitte der letzten 52 Kerzen, also von 148 bis 199.
        assertEquals(173.5, second.last()!!, 0.001)
        assertNull(second[Study.ICHIMOKU.warmUp - 1])
        assertEquals(125.5, second[Study.ICHIMOKU.warmUp]!!, 0.001)
    }

    @Test
    fun nachDemWeglassenSindAlleLinienVollstaendig() {
        val study = Study.ICHIMOKU.valuesFor(List(100) { candle(100.0 + it) }).drop(Study.ICHIMOKU.warmUp)
        assertEquals(0, study.lines.sumOf { line -> line.values.count { it == null } })
        assertEquals(0, study.cloud!!.first.count { it == null })
    }
}
