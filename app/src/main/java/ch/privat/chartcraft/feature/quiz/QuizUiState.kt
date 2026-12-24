package ch.privat.chartcraft.feature.quiz

import ch.privat.chartcraft.data.content.QuizQuestion
import ch.privat.chartcraft.data.user.LastAnswer
import ch.privat.chartcraft.data.user.QuizAnswer
import ch.privat.chartcraft.data.user.QuizRun
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.domain.candles
import ch.privat.chartcraft.ui.chart.ChartData
import kotlin.random.Random

const val QUIZ_LENGTH = 10

sealed interface QuizUiState {
    /** Eine leere Auswahl bedeutet alle Themen. [length] ist die Anzahl Fragen des nächsten Quiz. */
    data class Setup(val selected: Set<Topic>, val length: Int) : QuizUiState

    /** [result] ist null, bis geantwortet wurde. Vorher enthält [chart] keine verdeckten Kerzen. */
    data class Question(
        val id: String,
        val index: Int,
        val total: Int,
        val prompt: String,
        val spoken: String?,
        val chart: ChartData,
        val choices: List<Choice>,
        val result: AnswerResult?,
    ) : QuizUiState

    data class Summary(
        val correct: Int,
        val unknown: Int,
        val total: Int,
        val byTopic: Map<Topic, Score>,
        val mistakes: List<Mistake>,
    ) : QuizUiState
}

data class Choice(val id: String, val label: String)

/** [whyNot] begründet, warum die gewählte falsche Antwort nicht passt. */
data class AnswerResult(
    val chosenId: String?,
    val correctId: String,
    val correctLabel: String,
    val rule: String,
    val whyNot: String?,
    val cardId: String,
) {
    val isCorrect: Boolean get() = chosenId == correctId
}

data class Score(val correct: Int, val total: Int)

data class Mistake(val questionId: String, val prompt: String, val correctLabel: String, val cardId: String)

/** Laufender Durchgang. [position] ist die angezeigte Frage, nach der letzten folgt die Auswertung. */
internal data class ActiveQuiz(
    val sessionId: String,
    val questions: List<QuizQuestion>,
    val answers: Map<String, QuizAnswer>,
    val position: Int,
) {
    val current: QuizQuestion? get() = questions.getOrNull(position)
}

/** Fragen, die es nach einem App-Update nicht mehr gibt, fallen weg. Weiter geht es bei der ersten offenen. */
internal fun QuizRun.toActive(questions: List<QuizQuestion>): ActiveQuiz {
    val byId = questions.associateBy { it.id }
    val known = questionIds.mapNotNull(byId::get)
    val answered = answers.associateBy { it.questionId }
    val open = known.indexOfFirst { it.id !in answered }
    return ActiveQuiz(sessionId, known, answered, position = if (open < 0) known.size else open)
}

internal fun ActiveQuiz.toUiState(): QuizUiState {
    val question = current ?: return summary()
    val answer = answers[question.id]
    val candles = question.chart.path.candles()
    return QuizUiState.Question(
        id = question.id,
        index = position,
        total = questions.size,
        prompt = question.prompt,
        spoken = question.spoken,
        chart = if (answer == null) {
            ChartData(candles.take(question.chart.visible), question.chart.drawings, question.chart.indicators)
        } else {
            ChartData(candles, question.chart.drawings + question.chart.solution, question.chart.indicators)
        },
        // Gemischt, aber für diesen Durchgang immer gleich, auch nach Rotation oder App-Ende.
        choices = question.choices
            .sortedBy { "$sessionId${question.id}".hashCode() xor it.id.hashCode() * 31 }
            .map { Choice(it.id, it.label) },
        result = answer?.let { question.result(it.choiceId) },
    )
}

private fun QuizQuestion.result(chosenId: String?) = AnswerResult(
    chosenId = chosenId,
    correctId = correctId,
    correctLabel = correctLabel,
    rule = rule,
    whyNot = choices.find { it.id == chosenId }?.whyNot,
    cardId = cardId,
)

private val QuizQuestion.correctLabel: String get() = choices.first { it.id == correctId }.label

private fun ActiveQuiz.summary(): QuizUiState.Summary {
    val results = questions.mapNotNull { question -> answers[question.id]?.let { question to it } }
    return QuizUiState.Summary(
        correct = results.count { (_, answer) -> answer.correct },
        unknown = results.count { (_, answer) -> answer.choiceId == null },
        total = results.size,
        byTopic = results.groupBy { (question, _) -> question.topic }
            .toSortedMap()
            .mapValues { (_, group) -> Score(group.count { (_, answer) -> answer.correct }, group.size) },
        mistakes = results.filterNot { (_, answer) -> answer.correct }
            .map { (question, _) -> Mistake(question.id, question.prompt, question.correctLabel, question.cardId) },
    )
}

/** Zuerst nie gesehene Fragen, dann zuletzt falsche, dann die am längsten nicht gestellten. */
internal fun selectQuestions(
    questions: List<QuizQuestion>,
    topics: Set<Topic>,
    lastAnswers: Map<String, LastAnswer>,
    random: Random = Random.Default,
): List<QuizQuestion> = questions
    .filter { topics.isEmpty() || it.topic in topics }
    .shuffled(random)
    .sortedWith(
        compareBy<QuizQuestion>(
            { question -> lastAnswers[question.id]?.let { if (it.correct) 2 else 1 } ?: 0 },
            { question -> lastAnswers[question.id]?.answeredAt ?: 0L },
        ),
    )
    .take(QUIZ_LENGTH)
    .shuffled(random)
