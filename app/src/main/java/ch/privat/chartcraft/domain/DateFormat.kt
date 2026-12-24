package ch.privat.chartcraft.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Einheitliche Schreibweise von Daten, unabhängig von der Sprache des Geräts. */
object DateFormat {
    private val DAY = DateTimeFormatter.ofPattern("dd.MM.uuuu")
    private val MINUTE = DateTimeFormatter.ofPattern("dd.MM.uuuu, HH:mm")

    /** `12.01.2027` */
    fun day(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        DAY.format(Instant.ofEpochMilli(millis).atZone(zone))

    /** `12.01.2027, 14:05` */
    fun minute(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        MINUTE.format(Instant.ofEpochMilli(millis).atZone(zone))

    /** `2027-01-12`, damit sich Dateinamen nach Datum sortieren. */
    fun fileDay(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toString()
}
