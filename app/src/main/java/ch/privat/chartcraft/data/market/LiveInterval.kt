package ch.privat.chartcraft.data.market

import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.domain.merged
import java.time.Instant
import java.time.ZoneOffset

internal const val MINUTE_MS = 60_000L
private const val HOUR_MS = 60 * MINUTE_MS
private const val DAY_MS = 24 * HOUR_MS

/** Der 5. Januar 1970 war der erste Montag. */
private const val FIRST_MONDAY_MS = 4 * DAY_MS

/**
 * Länge einer Kerze im Live-Chart, in UTC. Die Namen stehen in den Einstellungen und ändern nie.
 * [sourceMs] ist die Länge der Kerzen, aus denen sie entsteht, wo die Quelle keine eigenen anbietet.
 */
enum class LiveInterval(val label: String, val stepMs: Long, val sourceMs: Long = stepMs) {
    M1("1m", MINUTE_MS),
    M5("5m", 5 * MINUTE_MS),
    M10("10m", 10 * MINUTE_MS, sourceMs = 5 * MINUTE_MS),
    M15("15m", 15 * MINUTE_MS),
    M30("30m", 30 * MINUTE_MS),
    H1("1h", HOUR_MS),
    H2("2h", 2 * HOUR_MS),
    H3("3h", 3 * HOUR_MS, sourceMs = HOUR_MS),
    H4("4h", ARCHIVE_STEP_MS),
    H6("6h", 6 * HOUR_MS),
    H12("12h", 12 * HOUR_MS, sourceMs = ARCHIVE_STEP_MS),
    D1("1T", DAY_MS, sourceMs = ARCHIVE_STEP_MS),
    W1("1W", 7 * DAY_MS, sourceMs = ARCHIVE_STEP_MS),

    /** Ein Monat ist unterschiedlich lang. Der längste zählt, sonst begänne der nächste zu früh. */
    MONTH("1M", 31 * DAY_MS, sourceMs = ARCHIVE_STEP_MS),
    ;

    /** Beginn der Kerze, in der [time] liegt. */
    fun startOf(time: Long): Long = when (this) {
        W1 -> Math.floorDiv(time - FIRST_MONDAY_MS, stepMs) * stepMs + FIRST_MONDAY_MS
        MONTH -> Instant.ofEpochMilli(time).atZone(ZoneOffset.UTC).toLocalDate().withDayOfMonth(1)
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        else -> Math.floorDiv(time, stepMs) * stepMs
    }
}

/** Länge der mitgelieferten Kerzen. */
internal const val ARCHIVE_STEP_MS = 4 * HOUR_MS

/** Fasst die Kerzen zu [interval] zusammen. Die erste ist nur dann ganz, wenn [times] an ihrem Beginn anfängt. */
internal fun groupCandles(times: List<Long>, candles: List<Candle>, interval: LiveInterval): PriceSeries {
    if (interval.sourceMs == interval.stepMs) return PriceSeries(candles, times, interval.stepMs)
    val starts = mutableListOf<Long>()
    val firsts = mutableListOf<Int>()
    times.forEachIndexed { index, time ->
        val start = interval.startOf(time)
        if (starts.lastOrNull() != start) {
            starts += start
            firsts += index
        }
    }
    val merged = firsts.mapIndexed { i, first ->
        candles.subList(first, firsts.getOrElse(i + 1) { candles.size }).merged()
    }
    return PriceSeries(merged, starts, interval.stepMs)
}
