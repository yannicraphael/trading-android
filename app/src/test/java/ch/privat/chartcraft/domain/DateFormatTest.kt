package ch.privat.chartcraft.domain

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DateFormatTest {
    /** 2027-01-11, 23:30 Uhr UTC. In Zürich ist es bereits der 12. */
    private val lateEvening = 1_799_710_200_000

    @Test
    fun datumGiltInDerZeitzoneDesGeraets() {
        assertEquals("12.01.2027", DateFormat.day(lateEvening, ZoneId.of("Europe/Zurich")))
        assertEquals("2027-01-12", DateFormat.fileDay(lateEvening, ZoneId.of("Europe/Zurich")))
        assertEquals("12. Januar, 00:30", DateFormat.namedMinute(lateEvening, ZoneId.of("Europe/Zurich")))
        assertEquals("11.01.2027", DateFormat.day(lateEvening, ZoneId.of("UTC")))
    }
}
