package ch.privat.chartcraft.domain

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EconomicEventTest {
    private val zurich = ZoneId.of("Europe/Zurich")

    @Test
    fun zeitenGeltenInWashington() {
        val times = EconomicEvents.associate { DateFormat.minute(it.time, zurich) to it.kind }
        assertEquals(EventKind.INFLATION, times["13.01.2027, 14:30"])
        assertEquals(EventKind.RATES, times["27.01.2027, 20:00"])
        // In den USA gilt am 17. März schon Sommerzeit, in der Schweiz noch nicht.
        assertEquals(EventKind.RATES, times["17.03.2027, 19:00"])
    }

    @Test
    fun termineStehenDerReiheNachUndLiegenAufWerktagen() {
        assertEquals(EconomicEvents, EconomicEvents.sortedBy { it.time }.distinct())
        assertTrue(EconomicEvents.all { Instant.ofEpochMilli(it.time).atZone(zurich).dayOfWeek.value <= 5 })
        assertTrue(
            "Der Zinsentscheid kommt am Mittwoch",
            EconomicEvents.filter { it.kind == EventKind.RATES }
                .all { Instant.ofEpochMilli(it.time).atZone(zurich).dayOfWeek.value == 3 },
        )
    }

    @Test
    fun naechsteTermineAbJetzt() {
        val now = Instant.parse("2026-12-25T15:00:00Z").toEpochMilli()
        assertEquals(listOf(EventKind.INFLATION, EventKind.RATES), nextEvents(now, 2).map { it.kind })
        assertEquals(19, DateFormat.daysBetween(now, nextEvents(now, 1).single().time, zurich))
        assertTrue(nextEvents(Long.MAX_VALUE, 3).isEmpty())
    }

    @Test
    fun morgenBeginntUmMitternacht() {
        fun at(text: String) = Instant.parse(text).toEpochMilli()
        assertEquals(1, DateFormat.daysBetween(at("2026-12-25T22:59:00Z"), at("2026-12-25T23:01:00Z"), zurich))
        assertEquals(0, DateFormat.daysBetween(at("2026-12-25T23:01:00Z"), at("2026-12-26T22:00:00Z"), zurich))
    }
}
