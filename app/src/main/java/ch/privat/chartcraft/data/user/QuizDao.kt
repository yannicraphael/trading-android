package ch.privat.chartcraft.data.user

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import ch.privat.chartcraft.domain.Topic
import kotlinx.coroutines.flow.Flow

/** Letzte Antwort auf eine Frage über alle Durchgänge. */
data class LastAnswer(val questionId: String, val correct: Boolean, val answeredAt: Long)

@Dao
interface QuizDao {
    @Insert
    suspend fun addSession(session: QuizSession)

    @Insert
    suspend fun addAnswer(answer: QuizAnswer)

    @Query("UPDATE quiz_session SET finishedAt = :at, updatedAt = :at WHERE id = :sessionId")
    suspend fun finish(sessionId: String, at: Long)

    @Query("SELECT * FROM quiz_session WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun openSession(): QuizSession?

    @Query("SELECT * FROM quiz_answer WHERE sessionId = :sessionId")
    suspend fun answers(sessionId: String): List<QuizAnswer>

    /** SQLite nimmt bei MAX die übrigen Spalten aus derselben Zeile. */
    @Query("SELECT questionId, correct, MAX(answeredAt) AS answeredAt FROM quiz_answer GROUP BY questionId")
    suspend fun lastAnswers(): List<LastAnswer>

    @Query("SELECT correct FROM quiz_answer WHERE topic = :topic ORDER BY answeredAt DESC LIMIT :limit")
    fun observeRecent(topic: Topic, limit: Int): Flow<List<Boolean>>
}
