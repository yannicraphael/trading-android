package ch.privat.chartcraft.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Termine aus den USA, vor und nach denen der Bitcoin-Kurs oft stark schwankt. */
enum class EventKind(private val hour: Int, private val minute: Int) {
    /** Zinsentscheid der US-Notenbank. */
    RATES(14, 0),

    /** Teuerung in den USA (CPI). */
    INFLATION(8, 30),
    ;

    /** Die Behörden nennen die Uhrzeit von Washington. Dort beginnt die Sommerzeit früher als in der Schweiz. */
    internal fun at(day: String): Long =
        LocalDate.parse(day).atTime(LocalTime.of(hour, minute)).atZone(WASHINGTON).toInstant().toEpochMilli()
}

private val WASHINGTON = ZoneId.of("America/New_York")

data class EconomicEvent(val kind: EventKind, val time: Long)

/**
 * Jeweils der zweite Sitzungstag, an dem der Entscheid kommt. Die Sitzung vom 26. und 27. Oktober 2027 fehlt, weil dort
 * kein Entscheid vorgesehen ist. Quellen und Stand: `docs/quellen.md`.
 */
private val RATE_DAYS = listOf(
    "2026-01-28", "2026-03-18", "2026-04-29", "2026-06-17", "2026-07-29", "2026-09-16", "2026-10-28", "2026-12-09",
    "2027-01-27", "2027-03-17", "2027-04-28", "2027-06-09", "2027-07-28", "2027-09-15", "2027-11-17", "2028-01-26",
)

private val INFLATION_DAYS = listOf(
    "2026-11-10", "2026-12-10", "2027-01-13", "2027-02-11", "2027-03-10", "2027-04-13", "2027-05-12", "2027-06-10",
    "2027-07-14", "2027-08-11", "2027-09-14", "2027-10-14", "2027-11-10", "2027-12-10",
)

/** Alle bekannten Termine, der früheste zuerst. */
val EconomicEvents: List<EconomicEvent> =
    (RATE_DAYS.map { EconomicEvent(EventKind.RATES, EventKind.RATES.at(it)) } +
        INFLATION_DAYS.map { EconomicEvent(EventKind.INFLATION, EventKind.INFLATION.at(it)) })
        .sortedBy { it.time }

fun nextEvents(now: Long, count: Int): List<EconomicEvent> = EconomicEvents.filter { it.time >= now }.take(count)
