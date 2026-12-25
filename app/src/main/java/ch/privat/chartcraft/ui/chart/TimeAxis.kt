package ch.privat.chartcraft.ui.chart

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

private const val HOUR_MS = 3_600_000L
private const val DAY_MS = 24 * HOUR_MS

private val TIME = DateTimeFormatter.ofPattern("HH:mm")
private val DAY = DateTimeFormatter.ofPattern("dd.MM.")
private val MONTH = DateTimeFormatter.ofPattern("MM.uuuu")
private val FULL = DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm")

/** Abstände der Beschriftung. Jede Stufe beginnt an einer runden Stelle des Kalenders. */
private enum class Tick(val millis: Long, val bucket: (LocalDateTime) -> Long) {
    HOUR(HOUR_MS, { it.epochHour }),
    THREE_HOURS(3 * HOUR_MS, { it.epochHour / 3 }),
    SIX_HOURS(6 * HOUR_MS, { it.epochHour / 6 }),
    TWELVE_HOURS(12 * HOUR_MS, { it.epochHour / 12 }),
    DAY(DAY_MS, { it.toLocalDate().toEpochDay() }),
    TWO_DAYS(2 * DAY_MS, { it.toLocalDate().toEpochDay() / 2 }),
    WEEK(7 * DAY_MS, { (it.toLocalDate().toEpochDay() + 3) / 7 }),
    TWO_WEEKS(14 * DAY_MS, { (it.toLocalDate().toEpochDay() + 3) / 14 }),
    MONTH(30 * DAY_MS, { it.year * 12L + it.monthValue - 1 }),
    QUARTER(91 * DAY_MS, { (it.year * 12L + it.monthValue - 1) / 3 }),
    YEAR(365 * DAY_MS, { it.year.toLong() }),
}

private val LocalDateTime.epochHour: Long
    get() = toLocalDate().toEpochDay() * 24 + truncatedTo(ChronoUnit.HOURS).hour

/** Beginn jeder Kerze. Rechts davon geht es im Abstand [stepMs] weiter. */
data class TimeAxis(val times: List<Long>, val stepMs: Long, val zone: ZoneId) {
    fun timeAt(index: Int): Long = when {
        times.isEmpty() -> 0
        index < 0 -> times.first() + index * stepMs
        index > times.lastIndex -> times.last() + (index - times.lastIndex) * stepMs
        else -> times[index]
    }

    /** Kerze, in der [time] liegt. Davor und danach wird mit [stepMs] weitergezählt. */
    fun indexAt(time: Long): Int {
        if (times.isEmpty()) return 0
        if (time < times.first()) return Math.floorDiv(time - times.first(), stepMs).toInt()
        if (time >= times.last()) return times.lastIndex + ((time - times.last()) / stepMs).toInt()
        val found = times.binarySearch(time)
        return if (found >= 0) found else -found - 2
    }

    internal fun fullLabel(index: Int): String = FULL.format(at(index))

    private fun at(index: Int): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(timeAt(index)), zone)

    /** Nummer der Kerze und Text, so dicht wie ohne Überdecken möglich. */
    internal fun labels(viewport: ChartViewport, candleWidth: Float, minDistance: Float): List<Pair<Int, String>> {
        val tick = Tick.entries.firstOrNull { it.millis.toDouble() / stepMs * candleWidth >= minDistance } ?: Tick.YEAR
        val shown = viewport.firstIndex.toInt()..ceil(viewport.lastIndex).toInt()
        return shown.filter { tick.bucket(at(it)) != tick.bucket(at(it - 1)) }.map { index ->
            val time = at(index)
            val isNewDay = time.toLocalDate() != at(index - 1).toLocalDate()
            val format = when {
                tick.millis >= 30 * DAY_MS -> MONTH
                tick.millis >= DAY_MS || isNewDay -> DAY
                else -> TIME
            }
            index to format.format(time)
        }
    }
}
