package ch.privat.chartcraft.data.market

import ch.privat.chartcraft.data.content.CandleArchive
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.HighLow
import ch.privat.chartcraft.domain.KeyLevels
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val HOUR = 60 * MINUTE_MS
private const val DAY = 24 * HOUR

/** Der Kurs einer erfundenen Kerze ist die Nummer ihrer Stunde, so fällt jede Lücke auf. */
class LiveCandlesTest {
    private var now = at("2026-12-25T13:30:00Z")
    private val requests = mutableListOf<String>()

    private fun at(text: String) = Instant.parse(text).toEpochMilli()

    private fun candle(time: Long, step: Long): Candle {
        val open = time.toDouble() / HOUR
        val close = (time + step).toDouble() / HOUR
        return Candle(open, close + 1, open - 1, close, 100)
    }

    /** Antwortet wie die Börse: bis zu 1000 Kerzen, die letzte enthält das Ende. */
    private val exchange: HttpGet = { url, _ ->
        requests += url
        val values = url.substringAfter('?').split('&').map { it.split('=') }.associate { (key, value) -> key to value.toLong() }
        val step = values.getValue("step") * 1000
        val last = (values["end"]?.times(1000) ?: now) / step
        val first = maxOf(last - values.getValue("limit") + 1, BEGIN / step)
        val rows = (first..last).joinToString(",") {
            val candle = candle(it * step, step)
            """{"timestamp":"${it * step / 1000}","open":"${candle.open}","high":"${candle.high}","low":"${candle.low}",""" +
                """"close":"${candle.close}","volume":"1.0"}"""
        }
        """{"data":{"pair":"BTC/USD","ohlc":[$rows]}}"""
    }

    private val archive = run {
        val step = ARCHIVE_STEP_MS
        val first = at("2013-01-01T00:00:00Z")
        val count = ((at("2026-06-01T00:00:00Z") - first) / step).toInt()
        CandleArchive(first, step, List(count) { candle(first + it * step, step) })
    }

    private val candles = LiveCandles(Bitstamp(exchange), { archive }) { now }

    private suspend fun check(interval: LiveInterval, count: Int, expected: Int = count) {
        val series = candles.latest(interval, count)
        assertEquals(interval.name, expected, series.candles.size)
        assertEquals(interval.name, interval.startOf(now), series.times.last())
        assertTrue(interval.name, series.times.all { it == interval.startOf(it) })
        series.candles.zipWithNext { a, b -> assertEquals("${interval.name} ohne Lücke", a.close, b.open, 0.0) }
        // Auch die älteste Kerze ist ganz.
        assertEquals(interval.name, series.times.first().toDouble() / HOUR, series.candles.first().open, 0.0)
    }

    @Test
    fun jedeLaengeLiefertGanzeKerzenOhneLuecke() = runBlocking {
        val short = LiveInterval.entries - listOf(LiveInterval.W1, LiveInterval.MONTH)
        short.forEach { check(it, 1_000) }
        check(LiveInterval.W1, 500)
        check(LiveInterval.MONTH, 100)
    }

    /** Ein Stop-Loss, den der Kurs nur kurz erreichte, darf nicht verloren gehen, ein älterer Kurs nicht zählen. */
    @Test
    fun verlaufSeitDerLetztenPruefungIstLueckenlos() = runBlocking {
        listOf("2026-12-25T13:27:20Z", "2026-12-25T02:00:10Z", "2026-12-21T09:13:00Z", "2026-11-03T01:44:30Z").forEach {
            requests.clear()
            val since = at(it)
            val spans = candles.spans(since)
            assertTrue("$it beginnt mit der nächsten Minute", spans.first().time - since in 0..<MINUTE_MS)
            spans.zipWithNext { a, b -> assertEquals("$it ohne Lücke", a.close, b.low + 1, 1e-6) }
            assertTrue(it, now - spans.last().time < ARCHIVE_STEP_MS)
            assertTrue("$it braucht ${requests.size} Abrufe", requests.size <= 2)
        }
    }

    @Test
    fun zurueckblaetternReichtBisZumAnfang() = runBlocking {
        check(LiveInterval.M10, 3_000)
        val asked = requests.size
        check(LiveInterval.M10, 3_000)
        assertEquals("Schon Geladenes kommt aus dem Speicher", asked, requests.size)
        // Von Januar 2013 bis Dezember 2026, die laufende Kerze gehört dazu.
        check(LiveInterval.MONTH, 1_000, expected = 14 * 12)
        check(LiveInterval.D1, 9_000, expected = ((LiveInterval.D1.startOf(now) - archive.firstOpen) / DAY + 1).toInt())
    }

    @Test
    fun neueKerzenKommenDazu() = runBlocking {
        check(LiveInterval.M5, 1_000)
        now += 40 * MINUTE_MS
        check(LiveInterval.M5, 1_000)
        assertTrue(requests.last(), "limit=10" in requests.last())
        // Nach langer Pause passt das Alte nicht mehr lückenlos an.
        now += 30 * DAY
        check(LiveInterval.M5, 1_000)
    }

    @Test
    fun wochenBeginnenAmMontag() {
        assertEquals(at("2026-12-21T00:00:00Z"), LiveInterval.W1.startOf(now))
        assertEquals(at("2026-12-01T00:00:00Z"), LiveInterval.MONTH.startOf(now))
        assertEquals(at("2026-12-25T12:00:00Z"), LiveInterval.H3.startOf(now))
        assertEquals("Mitgeliefert sind 4-Stunden-Kerzen", 4 * HOUR, ARCHIVE_STEP_MS)
    }

    private companion object {
        const val BEGIN = 1_356_998_400_000L
    }

    @Test
    fun vortagUndVorwocheKommenAusGanzenTagen() {
        val today = at("2026-12-25T00:00:00Z")
        val days = (1..14).map { TimedCandle(today - it * DAY, candle(today - it * DAY, DAY)) }.reversed()
        val past = pastDays(days, today)
        assertEquals("Schluss des Vortags ist der Beginn von heute", today / HOUR.toDouble(), past.close!!, 1e-9)
        assertEquals(HighLow(today / HOUR + 1.0, today / HOUR - 25.0), past.levels.day)
        // Freitag, 25. Dezember: Die Vorwoche reicht vom 14. bis zum 20.
        val monday = at("2026-12-21T00:00:00Z") / HOUR
        assertEquals(HighLow(monday + 1.0, monday - 7 * 24 - 1.0), past.levels.week)
    }

    @Test
    fun lueckenErgebenKeineFalschenMarken() {
        val today = at("2026-12-25T00:00:00Z")
        val days = (2..10).map { TimedCandle(today - it * DAY, candle(today - it * DAY, DAY)) }.reversed()
        assertEquals("Vortag und Teile der Vorwoche fehlen", KeyLevels(), pastDays(days, today).levels)
        assertEquals(PastDays(), pastDays(emptyList(), today))
    }
}
