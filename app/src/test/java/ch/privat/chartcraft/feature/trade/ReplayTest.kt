package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.data.content.CandleArchive
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.HighLow
import ch.privat.chartcraft.domain.KeyLevels
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplayTest {
    private val step = 14_400_000L
    private val archive = CandleArchive(0, step, List(6_000) { Candle(it + 0.5, it + 2.0, it - 2.0, it + 1.0, 10) })

    @Test
    fun zeigtNieEineSpaetereKerze() {
        listOf(0, 1, 5, 6, 1_400, 5_999).forEach { cursor ->
            Timeframe.entries.forEach { zoom ->
                val series = archive.seriesUntil(cursor, zoom)
                assertEquals("$cursor $zoom", cursor + 1.0, series.candles.last().close, 0.0)
                assertEquals(cursor + 2.0, series.candles.maxOf { it.high }, 0.0)
                assertEquals(series.candles.size, series.times.size)
                assertTrue(series.times.last() <= archive.openTime(cursor))
            }
        }
    }

    @Test
    fun tageskerzeFasstSechsKerzenZusammen() {
        val series = archive.seriesUntil(11, Timeframe.D1)
        assertEquals(listOf(Candle(0.5, 7.0, -2.0, 6.0, 60), Candle(6.5, 13.0, 4.0, 12.0, 60)), series.candles)
        assertEquals(listOf(0L, 6 * step), series.times)
        val open = archive.seriesUntil(7, Timeframe.D1).candles.last()
        assertEquals("Tag läuft noch", Candle(6.5, 9.0, 4.0, 8.0, 20), open)
    }

    /** Die Kursgeschichte des Tests beginnt an einem Donnerstag. Bis zum Montag sind es 24 Kerzen. */
    @Test
    fun wocheBeginntAmMontag() {
        val series = archive.seriesUntil(70, Timeframe.W1)
        assertEquals(listOf(0.5, 24.5, 66.5), series.candles.map { it.open })
        assertEquals(listOf(24.0, 66.0, 71.0), series.candles.map { it.close })
        assertEquals(24 * step, series.times[1])
        assertEquals(DayOfWeek.MONDAY, Instant.ofEpochMilli(series.times[2]).atZone(ZoneOffset.UTC).dayOfWeek)
        assertEquals(42 * step, series.stepMs)
        assertEquals(107, archive.stepEnd(70, Timeframe.W1))
        assertEquals(149, archive.stepEnd(107, Timeframe.W1))
    }

    /** Jede Kerze [i] des Tests reicht von `i - 2` bis `i + 2`. */
    @Test
    fun markenKommenNurAusGanzenZeitraeumen() {
        assertEquals(KeyLevels(), archive.keyLevels(3))
        assertEquals(KeyLevels(day = HighLow(7.0, -2.0)), archive.keyLevels(6))
        assertEquals("Vortag bleibt den ganzen Tag gleich", archive.keyLevels(66), archive.keyLevels(71))
        // Die erste Woche ist unvollständig, die zweite reicht von Kerze 24 bis 65.
        assertEquals(null, archive.keyLevels(65).week)
        assertEquals(HighLow(67.0, 22.0), archive.keyLevels(66).week)
    }

    @Test
    fun vortagEndetUmMitternacht() {
        assertEquals("erste Kerze des zweiten Tages", 6.0, checkNotNull(archive.previousClose(6)), 0.0)
        assertEquals("letzte Kerze des zweiten Tages", 6.0, checkNotNull(archive.previousClose(11)), 0.0)
        assertEquals(12.0, checkNotNull(archive.previousClose(12)), 0.0)
        assertEquals(null, archive.previousClose(3))
    }

    @Test
    fun schrittEndetMitDemTagUndAmEndeDerDaten() {
        assertEquals(8, archive.stepEnd(7, Timeframe.H4))
        assertEquals(11, archive.stepEnd(7, Timeframe.D1))
        assertEquals(17, archive.stepEnd(11, Timeframe.D1))
        assertEquals(5_999, archive.stepEnd(5_999, Timeframe.D1))
        assertEquals(7, archive.indexAt(7 * step + 5))
        assertEquals(archive.openTime(8), archive.closeTime(7))
    }

    @Test
    fun zufallsstartHatGenugVorherUndNachher() {
        repeat(200) {
            val start = archive.randomStart(Random(it))
            assertEquals(5, start % 6)
            assertTrue(start >= 1_300 && archive.candles.lastIndex - start >= 1_000)
        }
    }
}
