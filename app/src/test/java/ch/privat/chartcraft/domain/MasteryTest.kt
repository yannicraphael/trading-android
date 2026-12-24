package ch.privat.chartcraft.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MasteryTest {
    @Test
    fun stufenGemaessBrief() {
        assertEquals(MasteryLevel.NEW, masteryOf(correct = 0, total = 0))
        assertEquals(MasteryLevel.NEW, masteryOf(correct = 9, total = 9))
        assertEquals(MasteryLevel.BUILDING, masteryOf(correct = 5, total = 10))
        assertEquals(MasteryLevel.SOLID, masteryOf(correct = 6, total = 10))
        assertEquals(MasteryLevel.SOLID, masteryOf(correct = 16, total = 20))
        assertEquals(MasteryLevel.SECURE, masteryOf(correct = 17, total = 20))
    }
}
