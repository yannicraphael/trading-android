package ch.privat.chartcraft.data.books

import ch.privat.chartcraft.data.content.Book
import org.junit.Assert.assertEquals
import org.junit.Test

class BookFilesTest {
    @Test
    fun jederBereichFuehrtZuSeinerErstenSeite() {
        assertEquals(listOf("68-72" to 68, "97" to 97), startPages("68-72, 97"))
    }

    /** Gemessen an den gedruckten Seitenzahlen: Buchseite 164 liegt bei Salomon auf Seite 166 der Datei. */
    @Test
    fun seitenVorDerBuchseiteEins() {
        assertEquals(listOf(2, 1, 2), listOf(Book.SALOMON, Book.MURPHY, Book.ROLLER).map { it.usualOffset })
    }
}
