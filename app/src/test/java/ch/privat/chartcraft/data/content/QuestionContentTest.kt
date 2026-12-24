package ch.privat.chartcraft.data.content

import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.domain.fibLevels
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Prüft die mitgelieferten Fragen, damit ein Fehler im PR auffällt und nicht auf dem Handy. */
class QuestionContentTest {
    private val texts = QUESTION_PATHS.map { File("src/main/assets", it).readText() }
    private val questions = texts.flatMap(::parseQuestions)
    private val cards = parseCards(File("src/main/assets/content/cards.json").readText())

    @Test
    fun mindestensZehnFragenProThema() {
        val counts = questions.groupingBy { it.topic }.eachCount()
        Topic.entries.forEach { assertTrue(it.name, counts.getValue(it) >= 10) }
        assertEquals(questions.size, questions.map { it.id }.distinct().size)
        assertTrue(texts.none { "ß" in it })
    }

    /** Wer immer dasselbe Bild sieht, lernt das Bild und nicht die Regel. */
    @Test
    fun mindestensDreiFragenProKarte() {
        val counts = questions.groupingBy { it.cardId }.eachCount()
        cards.forEach { assertTrue(it.id, (counts[it.id] ?: 0) >= 3) }
    }

    @Test
    fun jedeFrageHatGenauEineRichtigeAntwortUndBegruendungen() = questions.forEach { question ->
        val id = question.id
        assertTrue(id, question.prompt.isNotBlank() && question.rule.isNotBlank())
        assertEquals(id, question.expectedChoices(), question.choices.size)
        assertEquals(id, question.choices.size, question.choices.map { it.id }.distinct().size)
        assertEquals(id, question.choices.size, question.choices.map { it.label }.distinct().size)
        assertEquals(id, 1, question.choices.count { it.id == question.correctId })
        question.choices.forEach {
            if (it.id == question.correctId) assertNull(id, it.whyNot) else assertNotNull(id, it.whyNot)
        }
        assertTrue(id, cards.any { it.id == question.cardId })
    }

    @Test
    fun kerzenSindStimmigUndEsBleibtEtwasVerdeckt() = questions.forEach { question ->
        val candles = question.chart.candles()
        assertTrue(question.id, question.chart.visible in 30 until candles.size)
        candles.forEach {
            assertTrue(question.id, it.high >= maxOf(it.open, it.close) && it.low <= minOf(it.open, it.close))
            assertTrue(question.id, it.low > 0 && it.volume > 0)
        }
    }

    /** Zeichnungen vor der Antwort dürfen nicht in den verdeckten Bereich zeigen. */
    @Test
    fun zeichnungenVerratenKeineVerdecktenKerzen() = questions.forEach { question ->
        val indices = question.chart.drawings.flatMap {
            when (it) {
                is Drawing.TrendLine -> listOf(it.a.index, it.b.index)
                is Drawing.Mark -> listOf(it.at.index)
                else -> emptyList()
            }
        }
        assertTrue(question.id, indices.all { it < question.chart.visible })
        val ids = (question.chart.drawings + question.chart.solution).map { it.id }
        assertEquals(question.id, ids.size, ids.distinct().size)
    }

    @Test
    fun clusterZoneEnthaeltNiveausAusZweiMessungen() = questions
        .filter { it.type == QuestionType.FIB_CLUSTER }
        .forEach { question ->
            val levels = question.chart.solution.flatMap { it.fibLevels() }
            question.chart.drawings.filterIsInstance<Drawing.Zone>().forEach { zone ->
                val sources = levels.filter { it.price in zone.low..zone.high }.map { it.sourceId }.distinct().size
                val expected = if (question.correctId == "zone-${zone.label.lowercase()}") 2 else 1
                assertEquals("${question.id} ${zone.label}", expected, sources)
            }
        }

    private fun QuizQuestion.expectedChoices() = when (type) {
        QuestionType.BREAKOUT -> 2
        QuestionType.FIB_CLUSTER -> 3
        else -> 4
    }
}
