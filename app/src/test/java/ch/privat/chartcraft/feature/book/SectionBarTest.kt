package ch.privat.chartcraft.feature.book

import org.junit.Assert.assertEquals
import org.junit.Test

class SectionBarTest {
    private val tops = listOf(300, 900, 1500, 1800)

    private fun at(scroll: Int) = currentSection(tops, scroll, maxScroll = 1400, reach = 50)

    @Test
    fun `Der Abschnitt wechselt, sobald sein Titel oben ankommt`() {
        assertEquals(0, at(849))
        assertEquals(1, at(850))
    }

    @Test
    fun `Über dem ersten Titel gilt der erste Abschnitt`() = assertEquals(0, at(0))

    @Test
    fun `Ganz unten gilt der letzte, auch wenn er nie oben ankommt`() = assertEquals(3, at(1400))

    @Test
    fun `Passt alles auf den Bildschirm, gilt der erste`() =
        assertEquals(0, currentSection(tops, scroll = 0, maxScroll = 0, reach = 50))

    @Test
    fun `Ohne Abschnitte bleibt es beim Anfang`() =
        assertEquals(0, currentSection(emptyList(), scroll = 0, maxScroll = 0, reach = 50))
}
