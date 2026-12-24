package ch.privat.chartcraft.feature.quiz

import ch.privat.chartcraft.data.content.AnswerOption
import ch.privat.chartcraft.data.content.QuestionChart
import ch.privat.chartcraft.data.content.QuestionType
import ch.privat.chartcraft.data.content.QuizQuestion
import ch.privat.chartcraft.data.user.LastAnswer
import ch.privat.chartcraft.data.user.QuizAnswer
import ch.privat.chartcraft.data.user.QuizRun
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.ChartPath
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.Topic
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuizStateTest {
    private val questions = listOf(question("a"), question("b", Topic.ELLIOTT), question("c"))
    private val run = QuizRun("s", listOf("a", "geloescht", "b", "c"), answers = emptyList())

    @Test
    fun vorDerAntwortFehlenVerdeckteKerzenUndLoesung() {
        val before = run.toActive(questions).toUiState() as QuizUiState.Question
        assertEquals(30, before.chart.candles.size)
        assertEquals(emptyList<Drawing>(), before.chart.drawings)
        assertNull(before.result)

        val quiz = run.toActive(questions).let { it.copy(answers = mapOf("a" to answer("a", "wrong"))) }
        val after = quiz.toUiState() as QuizUiState.Question
        assertEquals(41, after.chart.candles.size)
        assertEquals(1, after.chart.drawings.size)
        assertEquals("Darum nicht", after.result?.whyNot)
        assertEquals(before.choices, after.choices)
    }

    @Test
    fun weiterBeiDerErstenOffenenFrage() {
        val resumed = run.copy(answers = listOf(answer("a", "right"))).toActive(questions)
        val state = resumed.toUiState() as QuizUiState.Question
        assertEquals("b", state.id)
        assertEquals(1 to 3, state.index to state.total)
    }

    @Test
    fun auswertungZaehltProThema() {
        val answers = listOf(answer("a", "right"), answer("b", null), answer("c", "wrong"))
        val summary = run.copy(answers = answers).toActive(questions).toUiState() as QuizUiState.Summary
        assertEquals(listOf(1, 1, 3), listOf(summary.correct, summary.unknown, summary.total))
        assertEquals(mapOf(Topic.FORMATIONS to Score(1, 2), Topic.ELLIOTT to Score(0, 1)), summary.byTopic)
        assertEquals(listOf("b", "c"), summary.mistakes.map { it.questionId })
    }

    @Test
    fun auswahlNimmtZuerstNeueDannFalscheDannAlteFragen() {
        val pool = (1..14).map { question("q$it") }
        val last = (1..12).associate { "q$it" to LastAnswer("q$it", correct = it > 3, answeredAt = it.toLong()) }
        val selected = selectQuestions(pool, emptySet(), last, Random(1)).map { it.id }.toSet()
        // Neu: 13, 14. Falsch: 1 bis 3. Danach die ältesten richtigen: 4 bis 8.
        assertEquals((listOf(13, 14) + (1..8)).map { "q$it" }.toSet(), selected)
        assertEquals(listOf("b"), selectQuestions(questions, setOf(Topic.ELLIOTT), emptyMap()).map { it.id })
    }

    private fun answer(questionId: String, choiceId: String?) =
        QuizAnswer("id-$questionId", "s", questionId, Topic.FORMATIONS, choiceId, choiceId == "right", 1)

    private fun question(id: String, topic: Topic = Topic.FORMATIONS) = QuizQuestion(
        id = id,
        type = QuestionType.PATTERN,
        topic = topic,
        cardId = "card",
        prompt = "?",
        chart = QuestionChart(
            path = ChartPath(listOf(Anchor(0, 100.0), Anchor(20, 120.0), Anchor(40, 110.0)), seed = 1, noise = 1.0),
            visible = 30,
            solution = listOf(Drawing.HorizontalLine("d1", 115.0)),
        ),
        choices = listOf(AnswerOption("right", "Ja"), AnswerOption("wrong", "Nein", whyNot = "Darum nicht")),
        correctId = "right",
        rule = "Darum",
    )
}
