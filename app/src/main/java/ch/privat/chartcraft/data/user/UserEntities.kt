package ch.privat.chartcraft.data.user

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.Topic
import kotlinx.serialization.Serializable

/*
 * Nutzerdaten gemäss Brief 4.6. Alle Zeitpunkte sind UTC-Millisekunden, alle `id` sind UUIDs.
 * Enums stehen mit ihrem Namen in der Datenbank, darum darf ein Name nie ändern.
 * Jede Änderung hier braucht eine neue Version, eine Migration und einen Test dafür. Dieselben Felder
 * stehen in der Sicherungsdatei, darum ist auch deren `FORMAT_VERSION` zu prüfen.
 */

@Serializable
@Entity(tableName = "card_progress")
data class CardProgress(
    @PrimaryKey val cardId: String,
    val understood: Boolean,
    val updatedAt: Long,
)

/** [questionIds] ist eine JSON-Liste in der Reihenfolge der Fragen. */
@Serializable
@Entity(tableName = "quiz_session")
data class QuizSession(
    @PrimaryKey val id: String,
    val questionIds: String,
    val startedAt: Long,
    val finishedAt: Long?,
    val updatedAt: Long,
)

/** Pro Durchgang zählt jede Frage höchstens einmal. [choiceId] ist null bei «Weiss ich nicht». */
@Serializable
@Entity(
    tableName = "quiz_answer",
    foreignKeys = [ForeignKey(entity = QuizSession::class, parentColumns = ["id"], childColumns = ["sessionId"])],
    indices = [Index("sessionId", "questionId", unique = true), Index("topic", "answeredAt")],
)
data class QuizAnswer(
    @PrimaryKey val id: String,
    val sessionId: String,
    val questionId: String,
    val topic: Topic,
    val choiceId: String?,
    val correct: Boolean,
    val answeredAt: Long,
)

/** [isRepeat]: Die Übung war schon bekannt und zählt nicht in die Statistik. */
@Serializable
@Entity(tableName = "sim_session")
data class SimSession(
    @PrimaryKey val id: String,
    val scenarioId: String,
    val visibleCount: Int,
    val isRepeat: Boolean,
    val startedAt: Long,
    val finishedAt: Long?,
    val updatedAt: Long,
)

/** [entry] und [exit] sind null, solange der Auftrag wartet oder der Trade offen ist. */
@Serializable
@Entity(
    tableName = "sim_trade",
    foreignKeys = [ForeignKey(entity = SimSession::class, parentColumns = ["id"], childColumns = ["sessionId"])],
    indices = [Index("sessionId")],
)
data class SimTrade(
    @PrimaryKey val id: String,
    val sessionId: String,
    val direction: Direction,
    val stopLoss: Double,
    val takeProfit: Double,
    val decisionIndex: Int,
    val entry: Double?,
    val exit: Double?,
    val exitReason: ExitReason?,
    val ambiguous: Boolean,
    /** JSON-Liste der angehakten Punkte. */
    val checkedItems: String,
    val updatedAt: Long,
)

@Serializable
@Entity(
    tableName = "sim_drawing",
    foreignKeys = [ForeignKey(entity = SimSession::class, parentColumns = ["id"], childColumns = ["sessionId"])],
    indices = [Index("sessionId")],
)
data class SimDrawing(
    @PrimaryKey val id: String,
    val sessionId: String,
    val kind: String,
    val anchorsJson: String,
    val updatedAt: Long,
)
