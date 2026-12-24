package ch.privat.chartcraft.data.user.backup

import ch.privat.chartcraft.data.user.CardProgress
import ch.privat.chartcraft.data.user.DemoAccount
import ch.privat.chartcraft.data.user.DemoTrade
import ch.privat.chartcraft.data.user.QuizAnswer
import ch.privat.chartcraft.data.user.QuizSession
import ch.privat.chartcraft.data.user.SimDrawing
import ch.privat.chartcraft.data.user.SimSession
import ch.privat.chartcraft.data.user.SimTrade
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val APP_MARKER = "chartcraft"

/** Erhöhen, sobald sich ein Feld in [UserData] ändert. Ältere Versionen müssen lesbar bleiben. */
private const val FORMAT_VERSION = 2

@Serializable
private data class BackupFile(val app: String, val formatVersion: Int, val createdAt: Long, val data: UserData)

/** Alle Nutzerdaten der App. */
@Serializable
data class UserData(
    val cards: List<CardProgress> = emptyList(),
    val quizSessions: List<QuizSession> = emptyList(),
    val quizAnswers: List<QuizAnswer> = emptyList(),
    val simSessions: List<SimSession> = emptyList(),
    val simTrades: List<SimTrade> = emptyList(),
    val simDrawings: List<SimDrawing> = emptyList(),
    /** Seit Version 2. */
    val demoAccounts: List<DemoAccount> = emptyList(),
    val demoTrades: List<DemoTrade> = emptyList(),
)

enum class BackupProblem { NOT_A_BACKUP, NEWER_APP_VERSION }

class InvalidBackupException(val problem: BackupProblem, cause: Throwable? = null) :
    Exception("Sicherung nicht lesbar: $problem", cause)

internal fun encodeBackup(data: UserData, createdAt: Long): String =
    Json.encodeToString(BackupFile(APP_MARKER, FORMAT_VERSION, createdAt, data))

/** @throws InvalidBackupException wenn die Datei beschädigt, fremd oder aus einer neueren App ist */
internal fun decodeBackup(text: String): UserData {
    val data = try {
        val root = Json.parseToJsonElement(text).jsonObject
        val version = root["formatVersion"]?.jsonPrimitive?.intOrNull
        if (root["app"]?.jsonPrimitive?.content != APP_MARKER || version == null || version < 1) {
            throw InvalidBackupException(BackupProblem.NOT_A_BACKUP)
        }
        if (version > FORMAT_VERSION) throw InvalidBackupException(BackupProblem.NEWER_APP_VERSION)
        Json.decodeFromJsonElement<BackupFile>(root).data
    } catch (e: SerializationException) {
        throw InvalidBackupException(BackupProblem.NOT_A_BACKUP, e)
    } catch (e: IllegalArgumentException) {
        throw InvalidBackupException(BackupProblem.NOT_A_BACKUP, e)
    }
    if (!data.isConsistent()) throw InvalidBackupException(BackupProblem.NOT_A_BACKUP)
    return data
}

/** Eindeutige IDs, und jede Antwort, jeder Trade und jede Zeichnung gehört zu einem Eintrag in der Datei. */
private fun UserData.isConsistent(): Boolean {
    val ids = listOf(
        cards.map { it.cardId },
        quizSessions.map { it.id },
        quizAnswers.map { it.id },
        quizAnswers.map { it.sessionId to it.questionId },
        simSessions.map { it.id },
        simTrades.map { it.id },
        simDrawings.map { it.id },
        demoAccounts.map { it.number },
        demoTrades.map { it.id },
    )
    val quizIds = quizSessions.map { it.id }.toSet()
    val simIds = simSessions.map { it.id }.toSet()
    val accounts = demoAccounts.map { it.number }.toSet()
    return ids.all { it.size == it.toSet().size } &&
        quizAnswers.all { it.sessionId in quizIds } &&
        simTrades.all { it.sessionId in simIds } &&
        simDrawings.all { it.sessionId in simIds } &&
        demoTrades.all { it.account in accounts }
}
