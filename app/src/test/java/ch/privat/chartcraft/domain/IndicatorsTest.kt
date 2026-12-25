package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IndicatorsTest {
    private fun candles(closes: List<Double>) = closes.map { Candle(it, it + 1, it - 1, it, 100) }
    private val rising = candles(List(60) { 100.0 + it })

    @Test
    fun einfacherDurchschnittBrauchtGenugKerzen() {
        val average = movingAverage(listOf(100.0, 101.0, 102.0, 103.0, 104.0, 108.0, 106.0), 5)
        assertTrue(average.take(4).all { it == null })
        assertEquals(102.0, average[4]!!, 1e-9)
        assertEquals(103.6, average[5]!!, 1e-9)
        assertEquals(104.6, average[6]!!, 1e-9)
    }

    @Test
    fun exponentiellerDurchschnittGewichtetNeueWerteStaerker() {
        val average = exponentialAverage(listOf(1.0, 2.0, 3.0, 7.0), 3)
        assertNull(average[1])
        assertEquals(2.0, average[2]!!, 1e-9)
        assertEquals(4.5, average[3]!!, 1e-9)
    }

    @Test
    fun rsiAusGewinnUndVerlust() {
        // Durchschnittlicher Gewinn 3, Verlust 1: 100 - 100 / (1 + 3) = 75
        assertEquals(75.0, relativeStrength(listOf(10.0, 16.0, 14.0), period = 2).last()!!, 1e-9)
        assertEquals(50.0, relativeStrength(List(20) { 10.0 }).last()!!, 1e-9)
        assertEquals(100.0, Indicator.RSI.valuesFor(rising).lines[0].last()!!, 1e-9)
    }

    @Test
    fun stochastikZeigtDieLageInDerSpanne() {
        // Spanne der letzten 14 Kerzen: 15 Punkte, der Schluss liegt 14 über dem Tief.
        val (fast, slow) = Indicator.STOCHASTIC.valuesFor(rising).lines
        assertEquals(100 * 14.0 / 15, fast.last()!!, 1e-9)
        assertEquals(100 * 14.0 / 15, slow.last()!!, 1e-9)
        assertNull(fast[14])
    }

    @Test
    fun bollingerBaenderLiegenZweiAbweichungenVonDerMitte() {
        val alternating = candles(List(20) { if (it % 2 == 0) 98.0 else 102.0 })
        val (middle, upper, lower) = Indicator.BOLLINGER.valuesFor(alternating).lines.map { it.last()!! }
        assertEquals(100.0, middle, 1e-9)
        assertEquals(104.0, upper, 1e-9)
        assertEquals(96.0, lower, 1e-9)
    }

    @Test
    fun macdImGleichmaessigenTrend() {
        val values = Indicator.MACD.valuesFor(rising)
        // Bei stetigem Anstieg um 1 hinkt ein EMA um (Periode - 1) / 2 nach: 12.5 - 5.5 = 7
        assertEquals(7.0, values.lines[0].last()!!, 1e-9)
        assertEquals(7.0, values.lines[1].last()!!, 1e-9)
        assertEquals(0.0, values.histogram.last()!!, 1e-9)
    }

    @Test
    fun zuWenigeKerzenErgebenKeineWerteUndKeinenAbsturz() = Indicator.entries.forEach { indicator ->
        val series = indicator.valuesFor(rising.take(5)).let { it.lines + listOf(it.histogram) }
        // SAR und OBV rechnen ohne festes Fenster und beginnen darum sofort.
        val startsAtOnce = indicator == Indicator.PARABOLIC_SAR || indicator == Indicator.ON_BALANCE_VOLUME
        assertEquals(indicator.name, startsAtOnce, series.flatten().any { it != null })
        indicator.valuesFor(emptyList())
        indicator.valuesFor(rising.take(1))
    }

    @Test
    fun jedeLinieHatEinenWertProKerze() = Indicator.entries.forEach { indicator ->
        listOf(0, 1, 5, 14, 60).forEach { size ->
            val values = indicator.valuesFor(rising.take(size))
            values.lines.forEach { assertEquals("${indicator.name} mit $size Kerzen", size, it.size) }
        }
    }

    @Test
    fun donchianKanalKenntDieAktuelleKerzeNicht() {
        val (upper, lower) = Indicator.DONCHIAN.valuesFor(rising).lines
        assertNull(upper[19])
        // Kerzen 0 bis 19: höchstes Hoch 119 + 1, tiefstes Tief 100 - 1.
        assertEquals(120.0, upper[20]!!, 1e-9)
        assertEquals(99.0, lower[20]!!, 1e-9)
    }

    @Test
    fun parabolicSarFolgtDemTrendUndWechseltDieSeite() {
        val closes = List(30) { 100.0 + it } + List(30) { 129.0 - 2 * it }
        val candles = candles(closes)
        val stops = Indicator.PARABOLIC_SAR.valuesFor(candles).lines[0]
        (2..29).forEach { assertTrue("Kerze $it", stops[it]!! < candles[it].low) }
        (3..29).forEach { assertTrue("Kerze $it", stops[it]!! >= stops[it - 1]!!) }
        (45..59).forEach { assertTrue("Kerze $it", stops[it]!! > candles[it].high) }
    }

    @Test
    fun adxMisstDieStaerkeOhneRichtung() {
        val falling = candles(List(60) { 200.0 - it })
        val (strength, plus, minus) = Indicator.ADX.valuesFor(falling).lines
        assertNull(strength[26])
        assertEquals(100.0, strength[27]!!, 1e-9)
        assertEquals(0.0, plus.last()!!, 1e-9)
        // Bewegung 1 pro Kerze bei einer Spanne von 2.
        assertEquals(50.0, minus.last()!!, 1e-9)
    }

    @Test
    fun cciMomentumUndVolumenlinieRechnenNachBuch() {
        // Der Kurs liegt 9.5 über dem Durchschnitt, die mittlere Abweichung beträgt 5: 9.5 / (0.015 * 5)
        assertEquals(9.5 / 0.075, Indicator.CCI.valuesFor(rising).lines[0].last()!!, 1e-9)
        assertEquals(100 * 10.0 / 149, Indicator.MOMENTUM.valuesFor(rising).lines[0].last()!!, 1e-9)
        val volume = Indicator.ON_BALANCE_VOLUME.valuesFor(candles(listOf(10.0, 11.0, 11.0, 12.0, 9.0))).lines[0]
        assertEquals(listOf(0.0, 100.0, 100.0, 200.0, 100.0), volume)
    }

    @Test
    fun auswahlBleibtLesbar() {
        val averages = listOf(Indicator.SMA_10).toggled(Indicator.SMA_20).toggled(Indicator.RSI)
        assertEquals(listOf(Indicator.SMA_10, Indicator.SMA_20, Indicator.RSI), averages)
        val two = averages.toggled(Indicator.MACD)
        assertEquals(averages + Indicator.MACD, two)
        val third = listOf(Indicator.SMA_10, Indicator.SMA_20, Indicator.STOCHASTIC, Indicator.MACD)
        assertEquals("höchstens zwei Felder", third, two.toggled(Indicator.STOCHASTIC))
        assertEquals(listOf(Indicator.SMA_10, Indicator.SMA_20), averages.toggled(Indicator.RSI))
    }

    @Test
    fun langeDurchschnitteBeginnenErstMitGenugKerzen() {
        val candles = (1..250).map { Candle(it.toDouble(), it + 1.0, it - 1.0, it.toDouble(), 0) }
        val simple = Indicator.SMA_200.valuesFor(candles).lines.single()
        assertNull(simple[198])
        assertEquals(100.5, checkNotNull(simple[199]), 1e-9)
        assertEquals(150.5, checkNotNull(simple[249]), 1e-9)
        val exponential = Indicator.EMA_50.valuesFor(candles).lines.single()
        assertNull(exponential[48])
        // Bei gleichmässigem Anstieg läuft auch der gewichtete Durchschnitt 24.5 Kerzen hinterher.
        assertEquals(225.5, checkNotNull(exponential[249]), 1e-9)
    }
}
