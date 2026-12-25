package ch.privat.chartcraft.data.user.backup

import ch.privat.chartcraft.data.user.Account
import ch.privat.chartcraft.data.user.AccountDeposit
import ch.privat.chartcraft.data.user.CardProgress
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.PriceAlert
import ch.privat.chartcraft.data.user.QuizAnswer
import ch.privat.chartcraft.data.user.QuizSession
import ch.privat.chartcraft.data.user.ReplaySession
import ch.privat.chartcraft.data.user.SavedDrawing
import ch.privat.chartcraft.data.user.SimDrawing
import ch.privat.chartcraft.data.user.SimSession
import ch.privat.chartcraft.data.user.SimTrade
import ch.privat.chartcraft.data.user.TradeNote
import ch.privat.chartcraft.data.user.TradeOrder
import ch.privat.chartcraft.data.user.accountId
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val APP_MARKER = "chartcraft"

/** Erhöhen, sobald sich ein Feld in [UserData] ändert. Ältere Versionen müssen lesbar bleiben. */
private const val FORMAT_VERSION = 9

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
    /** Seit Version 3, vorher siehe [LegacyData]. */
    val accounts: List<Account> = emptyList(),
    val deposits: List<AccountDeposit> = emptyList(),
    val replays: List<ReplaySession> = emptyList(),
    val orders: List<TradeOrder> = emptyList(),
    val positions: List<Position> = emptyList(),
    val drawings: List<SavedDrawing> = emptyList(),
    /** Seit Version 5. */
    val notes: List<TradeNote> = emptyList(),
    /** Seit Version 9. */
    val alerts: List<PriceAlert> = emptyList(),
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
        if (version < 3) {
            Json.decodeFromJsonElement<LegacyFile>(root).data.converted()
        } else {
            Json.decodeFromJsonElement<BackupFile>(root).data
        }
    } catch (e: SerializationException) {
        throw InvalidBackupException(BackupProblem.NOT_A_BACKUP, e)
    } catch (e: IllegalArgumentException) {
        throw InvalidBackupException(BackupProblem.NOT_A_BACKUP, e)
    }
    if (!data.isConsistent()) throw InvalidBackupException(BackupProblem.NOT_A_BACKUP)
    return data
}

/** Eindeutige IDs, und jeder Verweis auf einen Durchgang, ein Konto oder ein Replay hat einen Eintrag in der Datei. */
private fun UserData.isConsistent(): Boolean {
    val ids = listOf(
        cards.map { it.cardId },
        quizSessions.map { it.id },
        quizAnswers.map { it.id },
        quizAnswers.map { it.sessionId to it.questionId },
        simSessions.map { it.id },
        simTrades.map { it.id },
        simDrawings.map { it.id },
        accounts.map { it.id },
        deposits.map { it.id },
        replays.map { it.id },
        orders.map { it.id },
        positions.map { it.id },
        drawings.map { it.id },
        notes.map { it.positionId },
        alerts.map { it.id },
    )
    val quizIds = quizSessions.map { it.id }.toSet()
    val simIds = simSessions.map { it.id }.toSet()
    val accountIds = accounts.map { it.id }.toSet()
    val replayIds = replays.map { it.id }.toSet()
    val usedAccounts = deposits.map { it.accountId } + replays.map { it.accountId } + orders.map { it.accountId } +
        positions.map { it.accountId }
    val usedReplays = (orders.map { it.replayId } + positions.map { it.replayId } + drawings.map { it.replayId })
        .filterNotNull()
    return ids.all { it.size == it.toSet().size } &&
        quizAnswers.all { it.sessionId in quizIds } &&
        simTrades.all { it.sessionId in simIds } &&
        simDrawings.all { it.sessionId in simIds } &&
        accounts.all { it.id == accountId(it.kind, it.number) } &&
        accountIds.containsAll(usedAccounts) &&
        replayIds.containsAll(usedReplays) &&
        positions.map { it.id }.containsAll(notes.map { it.positionId })
}
