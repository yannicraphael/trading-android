package ch.privat.chartcraft.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Einheitliche Schreibweise von Daten, unabhängig von der Sprache des Geräts. */
object DateFormat {
    private val DAY = DateTimeFormatter.ofPattern("dd.MM.uuuu")
    private val MINUTE = DateTimeFormatter.ofPattern("dd.MM.uuuu, HH:mm")
    private val NAMED_MINUTE = DateTimeFormatter.ofPattern("d. MMMM, HH:mm", Locale.GERMAN)

    /** `12.01.2027` */
    fun day(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        DAY.format(Instant.ofEpochMilli(millis).atZone(zone))

    /** `12.01.2027, 14:05` */
    fun minute(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        MINUTE.format(Instant.ofEpochMilli(millis).atZone(zone))

    /** `12. Januar, 14:05` für nahe Termine */
    fun namedMinute(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        NAMED_MINUTE.format(Instant.ofEpochMilli(millis).atZone(zone))

    /** Kalendertage von [from] bis [to]. Um Mitternacht beginnt ein neuer, auch wenn noch keine 24 Stunden um sind. */
    fun daysBetween(from: Long, to: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
        fun dayOf(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(dayOf(from), dayOf(to)).toInt()
    }

    /** `2027-01-12`, damit sich Dateinamen nach Datum sortieren. */
    fun fileDay(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toString()
}
