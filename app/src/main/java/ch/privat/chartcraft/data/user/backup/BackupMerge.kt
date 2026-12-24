package ch.privat.chartcraft.data.user.backup

import ch.privat.chartcraft.data.user.CardProgress
import ch.privat.chartcraft.data.user.DemoAccount
import ch.privat.chartcraft.data.user.DemoTrade
import ch.privat.chartcraft.data.user.QuizAnswer
import ch.privat.chartcraft.data.user.QuizSession
import ch.privat.chartcraft.data.user.SimDrawing
import ch.privat.chartcraft.data.user.SimSession
import ch.privat.chartcraft.data.user.SimTrade

/** Was ein Import in einer Tabelle ändert. Gelöscht wird nie etwas. */
data class Changes<T>(val total: Int, val added: List<T>, val updated: List<T>) {
    val count: Int get() = added.size + updated.size
}

data class BackupChanges(
    val cards: Changes<CardProgress>,
    val quizSessions: Changes<QuizSession>,
    val quizAnswers: Changes<QuizAnswer>,
    val simSessions: Changes<SimSession>,
    val simTrades: Changes<SimTrade>,
    val simDrawings: Changes<SimDrawing>,
    val demoAccounts: Changes<DemoAccount>,
    val demoTrades: Changes<DemoTrade>,
) {
    val isEmpty: Boolean
        get() = listOf(
            cards,
            quizSessions,
            quizAnswers,
            simSessions,
            simTrades,
            simDrawings,
            demoAccounts,
            demoTrades,
        ).all { it.count == 0 }
}

/** Der Import ergänzt. Bei gleicher ID gewinnt der neuere Stand, bei gleichem Alter der vorhandene. */
internal fun changesFor(existing: UserData, incoming: UserData) = BackupChanges(
    cards = changes(existing.cards, incoming.cards, { it.cardId }, { it.updatedAt }),
    quizSessions = changes(existing.quizSessions, incoming.quizSessions, { it.id }, { it.updatedAt }),
    quizAnswers = newAnswers(existing.quizAnswers, incoming.quizAnswers),
    simSessions = changes(existing.simSessions, incoming.simSessions, { it.id }, { it.updatedAt }),
    simTrades = changes(existing.simTrades, incoming.simTrades, { it.id }, { it.updatedAt }),
    simDrawings = changes(existing.simDrawings, incoming.simDrawings, { it.id }, { it.updatedAt }),
    demoAccounts = changes(existing.demoAccounts, incoming.demoAccounts, { it.number.toString() }, { it.updatedAt }),
    demoTrades = changes(existing.demoTrades, incoming.demoTrades, { it.id }, { it.updatedAt }),
)

private fun <T> changes(
    existing: List<T>,
    incoming: List<T>,
    id: (T) -> String,
    updatedAt: (T) -> Long,
): Changes<T> {
    val existingById = existing.associateBy(id)
    val (known, added) = incoming.partition { id(it) in existingById }
    val updated = known.filter { updatedAt(it) > updatedAt(existingById.getValue(id(it))) }
    return Changes(incoming.size, added, updated)
}

/** Antworten ändern nie. Eine bereits beantwortete Frage im selben Durchgang bleibt, wie sie ist. */
private fun newAnswers(existing: List<QuizAnswer>, incoming: List<QuizAnswer>): Changes<QuizAnswer> {
    val ids = existing.map { it.id }.toSet()
    val answered = existing.map { it.sessionId to it.questionId }.toSet()
    val added = incoming.filter { it.id !in ids && (it.sessionId to it.questionId) !in answered }
    return Changes(incoming.size, added, updated = emptyList())
}
