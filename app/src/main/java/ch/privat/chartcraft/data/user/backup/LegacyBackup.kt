package ch.privat.chartcraft.data.user.backup

import ch.privat.chartcraft.data.user.Account
import ch.privat.chartcraft.data.user.CardProgress
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.QuizAnswer
import ch.privat.chartcraft.data.user.QuizSession
import ch.privat.chartcraft.data.user.SimDrawing
import ch.privat.chartcraft.data.user.SimSession
import ch.privat.chartcraft.data.user.SimTrade
import ch.privat.chartcraft.data.user.accountId
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.currency
import kotlinx.serialization.Serializable

/** Gebühr, mit der alle Trades vor Version 3 gerechnet wurden. */
private const val LEGACY_FEE_RATE = 0.001

/** Sicherung der Versionen 1 und 2. Die Felder hier ändern nie mehr. */
@Serializable
internal data class LegacyFile(val app: String, val formatVersion: Int, val createdAt: Long, val data: LegacyData)

@Serializable
internal data class LegacyData(
    val cards: List<CardProgress> = emptyList(),
    val quizSessions: List<QuizSession> = emptyList(),
    val quizAnswers: List<QuizAnswer> = emptyList(),
    val simSessions: List<SimSession> = emptyList(),
    val simTrades: List<SimTrade> = emptyList(),
    val simDrawings: List<SimDrawing> = emptyList(),
    /** Seit Version 2. */
    val demoAccounts: List<LegacyAccount> = emptyList(),
    val demoTrades: List<LegacyTrade> = emptyList(),
)

@Serializable
internal data class LegacyAccount(val number: Int, val startBalance: Double, val openedAt: Long, val updatedAt: Long)

@Serializable
internal enum class LegacySource { SIMULATOR, LIVE }

@Serializable
internal data class LegacyTrade(
    val id: String,
    val account: Int,
    val source: LegacySource,
    val market: String,
    val direction: Direction,
    val stopLoss: Double,
    val takeProfit: Double,
    val quantity: Double,
    val entry: Double,
    val openedAt: Long,
    val checkedUntil: Long,
    val exit: Double?,
    val exitReason: ExitReason?,
    val closedAt: Long?,
    val updatedAt: Long,
)

/** Dieselbe Regel wie `SEPARATE_ACCOUNTS`. So ändert eine Sicherung von vor dem Update danach nichts. */
internal fun LegacyData.converted(): UserData {
    val ambiguous = simTrades.filter { it.ambiguous }.map { it.id }.toSet()
    return UserData(
        cards = cards,
        quizSessions = quizSessions,
        quizAnswers = quizAnswers,
        simSessions = simSessions,
        simTrades = simTrades,
        simDrawings = simDrawings,
        accounts = AccountKind.entries.flatMap { kind -> demoAccounts.map { it.toAccount(kind) } },
        positions = demoTrades.map { it.toPosition(it.id in ambiguous) },
    )
}

private fun LegacyAccount.toAccount(kind: AccountKind) =
    Account(accountId(kind, number), kind, number, kind.currency, startBalance, openedAt, updatedAt)

private fun LegacyTrade.toPosition(ambiguous: Boolean) = Position(
    id = id,
    accountId = accountId(if (source == LegacySource.LIVE) AccountKind.LIVE else AccountKind.REPLAY, account),
    replayId = null,
    market = market,
    direction = direction,
    quantity = quantity,
    entry = entry,
    leverage = 1,
    margin = quantity * entry,
    feeRate = LEGACY_FEE_RATE,
    liquidationPrice = null,
    stopLoss = stopLoss,
    takeProfit = takeProfit,
    openedAt = openedAt,
    checkedUntil = checkedUntil,
    exit = exit,
    exitReason = exitReason,
    ambiguous = ambiguous,
    closedAt = closedAt,
    updatedAt = updatedAt,
)
