package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RangeIndicatorsTest {
    private fun candle(close: Double, half: Double = 1.0, volume: Long = 100) =
        Candle(close, close + half, close - half, close, volume)

    @Test
    fun spanneZaehltDieLueckeZurKerzeDavorMit() {
        // Spannen: 2, dann von 100 bis 106 = 6, dann 2 (Lücke 0).
        val range = averageTrueRange(listOf(candle(100.0), candle(105.0), candle(105.0)), 2)
        assertNull(range[0])
        assertEquals(4.0, range[1]!!, 1e-9)
        assertEquals("nach Wilder geglättet", 3.0, range[2]!!, 1e-9)
    }

    @Test
    fun ueblicheSpanneBrauchtGenugKerzen() {
        assertNull(usualRange(List(13) { candle(100.0) }))
        assertEquals(2.0, usualRange(List(14) { candle(100.0) })!!, 1e-9)
        assertNull("ohne Bewegung", usualRange(List(14) { candle(100.0, half = 0.0) }))
    }

    @Test
    fun keltnerLiegtZweiSpannenUmDenDurchschnitt() {
        val (middle, upper, lower) = Indicator.KELTNER.valuesFor(List(30) { candle(100.0) }).lines.map { it.last()!! }
        assertEquals(100.0, middle, 1e-9)
        assertEquals(104.0, upper, 1e-9)
        assertEquals(96.0, lower, 1e-9)
    }

    @Test
    fun superTrendRuecktNurNachUndWechseltDieSeite() {
        val candles = (List(40) { 100.0 + it } + List(40) { 139.0 - 2 * it }).map { candle(it) }
        val (up, down) = Indicator.SUPERTREND.valuesFor(candles).lines
        assertNull(up[8])
        (9..39).forEach { assertTrue("Kerze $it", up[it]!! < candles[it].low && down[it] == null) }
        (10..39).forEach { assertTrue("Kerze $it", up[it]!! >= up[it - 1]!!) }
        (50..79).forEach { assertTrue("Kerze $it", down[it]!! > candles[it].high && up[it] == null) }
        (51..79).forEach { assertTrue("Kerze $it", down[it]!! <= down[it - 1]!!) }
    }

    @Test
    fun superTrendZeigtProKerzeHoechstensEineSeite() {
        val candles = List(200) { candle(100 + 10 * kotlin.math.sin(it / 7.0)) }
        val (up, down) = Indicator.SUPERTREND.valuesFor(candles).lines
        candles.indices.drop(9).forEach { assertTrue("Kerze $it", (up[it] == null) != (down[it] == null)) }
    }

    @Test
    fun volumenVerteiltSichUeberDieSpanne() {
        // Eine Kerze über 0 bis 10 und eine zweite nur in der untersten Hälfte.
        val profile = volumeProfile(
            listOf(Candle(0.0, 10.0, 0.0, 10.0, 100), Candle(0.0, 5.0, 0.0, 5.0, 100)),
            rows = 10,
            share = 0.5,
        )!!
        assertEquals(1.0, profile.step, 1e-9)
        assertEquals(200.0, profile.volumes.sum(), 1e-6)
        assertEquals(30.0, profile.volumes[0], 1e-6)
        assertEquals(10.0, profile.volumes[9], 1e-6)
        assertTrue(profile.peak in 0..4)
        assertTrue("Wertzone unten", profile.valueArea.last <= 4)
        assertTrue(profile.valueArea.sumOf { profile.volumes[it] } >= 100.0 - 1e-6)
    }

    @Test
    fun profilOhneVolumenOderSpanneFehlt() {
        assertNull(volumeProfile(emptyList(), 30, 0.7))
        assertNull(volumeProfile(listOf(candle(100.0, volume = 0)), 30, 0.7))
        assertNull(volumeProfile(listOf(candle(100.0, half = 0.0)), 30, 0.7))
        val flat = volumeProfile(listOf(candle(100.0), candle(100.5, half = 0.0)), 4, 0.7)!!
        assertEquals("Kerze ohne Spanne zählt ganz", 200.0, flat.volumes.sum(), 1e-6)
        assertEquals(0..3, volumeProfile(listOf(candle(100.0)), 4, 1.0)!!.valueArea)
    }

    @Test
    fun vektorkerzenVergleichenMitDenZehnDavor() {
        fun strength(volume: Long, half: Double = 0.1) =
            volumeStrengths(List(10) { candle(100.0) } + candle(100.0, half, volume), 10, 2.0, 1.5).last()
        assertEquals(VolumeStrength.NORMAL, strength(149))
        assertEquals(VolumeStrength.RAISED, strength(150))
        assertEquals(VolumeStrength.CLIMAX, strength(200))
        assertEquals("Spanne mal Volumen", VolumeStrength.CLIMAX, strength(100, half = 1.1))
        assertEquals("gleich viel ist nicht mehr", VolumeStrength.NORMAL, strength(100, half = 1.0))
        val early = volumeStrengths(listOf(candle(100.0), candle(100.0, volume = 900)), 10, 2.0, 1.5)
        assertEquals("zu wenige Kerzen davor", List(2) { VolumeStrength.NORMAL }, early)
    }
}
