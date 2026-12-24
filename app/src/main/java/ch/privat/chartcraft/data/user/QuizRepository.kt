package ch.privat.chartcraft.data.user

import android.content.SharedPreferences
import ch.privat.chartcraft.data.content.QuizQuestion
import ch.privat.chartcraft.domain.MASTERY_WINDOW
import ch.privat.chartcraft.domain.Topic
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.json.Json

/** Ein Durchgang mit seinen bisherigen Antworten. */
data class QuizRun(val sessionId: String, val questionIds: List<String>, val answers: List<QuizAnswer>)

/** Lesen und Speichern können mit `android.database.SQLException` fehlschlagen. */
class QuizRepository(
    private val dao: QuizDao,
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    /** Die neuesten Antworten pro Thema, true = richtig. */
    val recentAnswers: Flow<Map<Topic, List<Boolean>>> =
        combine(Topic.entries.map { dao.observeRecent(it, MASTERY_WINDOW) }) { Topic.entries.zip(it).toMap() }

    suspend fun start(questionIds: List<String>): QuizRun {
        val at = now()
        val session = QuizSession(newId(), Json.encodeToString(questionIds), at, finishedAt = null, updatedAt = at)
        dao.addSession(session)
        return QuizRun(session.id, questionIds, emptyList())
    }

    /** Der angefangene Durchgang oder null. */
    suspend fun resume(): QuizRun? = dao.openSession()?.let {
        QuizRun(it.id, Json.decodeFromString(it.questionIds), dao.answers(it.id))
    }

    /** [choiceId] ist null bei «Weiss ich nicht», das zählt als falsch. */
    suspend fun answer(sessionId: String, question: QuizQuestion, choiceId: String?): QuizAnswer {
        val answer = QuizAnswer(
            id = newId(),
            sessionId = sessionId,
            questionId = question.id,
            topic = question.topic,
            choiceId = choiceId,
            correct = choiceId == question.correctId,
            answeredAt = now(),
        )
        dao.addAnswer(answer)
        return answer
    }

    suspend fun finish(sessionId: String) = dao.finish(sessionId, now())

    suspend fun lastAnswers(): Map<String, LastAnswer> = dao.lastAnswers().associateBy { it.questionId }
}

private const val TOPICS = "quizTopics"

/** Merkt sich die zuletzt gewählten Themen auf diesem Gerät. */
class QuizSettings(private val preferences: SharedPreferences) {
    var topics: Set<Topic>
        get() {
            val names = preferences.getStringSet(TOPICS, null).orEmpty()
            return Topic.entries.filter { it.name in names }.toSet()
        }
        set(value) = preferences.edit().putStringSet(TOPICS, value.map { it.name }.toSet()).apply()
}
