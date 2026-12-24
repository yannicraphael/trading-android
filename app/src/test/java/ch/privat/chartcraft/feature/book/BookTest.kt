package ch.privat.chartcraft.feature.book

import ch.privat.chartcraft.data.content.QUESTION_PATHS
import ch.privat.chartcraft.data.content.parseCards
import ch.privat.chartcraft.data.content.parseQuestions
import ch.privat.chartcraft.domain.Topic
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookTest {
    private fun asset(path: String) = File("src/main/assets", path).readText()

    private val book = bookOf(parseCards(asset("content/cards.json")), QUESTION_PATHS.flatMap { parseQuestions(asset(it)) })

    @Test
    fun jedesKapitelHatNummerLektionUndFragen() {
        assertEquals(Topic.entries, book.parts.map { it.topic })
        assertEquals("1.1", book.chapters.first().number)
        assertEquals("2.1", book.parts[1].chapters.first().number)
        book.chapters.forEach {
            assertTrue(it.id, it.card.lesson != null)
            assertTrue(it.id, it.questions.size >= 3)
        }
    }

    @Test
    fun blaetternFuehrtDurchDasGanzeBuch() {
        val pages = generateSequence(book.chapters.first(), book::after).toList()
        assertEquals(book.chapters, pages)
        assertEquals(book.chapters.reversed(), generateSequence(pages.last(), book::before).toList())
        assertNull(book.chapter("gibt-es-nicht"))
    }

    @Test
    fun sucheFindetTitelUndText() {
        assertEquals(book.parts, book.search("  "))
        val byTitle = book.search("doppeltop").flatMap { it.chapters }
        assertTrue(byTitle.any { it.id == "double-top" })
        // Beide Wörter müssen vorkommen, die Reihenfolge ist egal.
        val both = book.search("Nackenlinie doppeltop").flatMap { it.chapters }
        assertTrue(both.any { it.id == "double-top" } && both.size < book.chapters.size)
        assertTrue(book.search("xyzxyz").isEmpty())
    }

    @Test
    fun vorDerAntwortFehltDieLoesung() {
        book.chapters.flatMap { it.questions }.forEach { question ->
            val before = question.chartData(answered = false)
            assertEquals(question.id, question.chart.visible, before.candles.size)
            assertEquals(question.id, question.chart.drawings, before.drawings)
            assertEquals(question.id, question.chart.candles().size, question.chartData(answered = true).candles.size)
            assertEquals(question.id, question.choices.toSet(), question.shuffledChoices().toSet())
        }
    }
}
