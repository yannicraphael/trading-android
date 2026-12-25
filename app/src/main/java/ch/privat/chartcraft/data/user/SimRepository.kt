package ch.privat.chartcraft.data.user

import android.content.SharedPreferences
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.Exit
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.Magnet
import ch.privat.chartcraft.domain.TradePlan
import ch.privat.chartcraft.domain.resultInR
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Ein Durchgang mit seinen Trades in der Reihenfolge der Entscheide. */
data class SimRun(val session: SimSession, val trades: List<SimTrade> = emptyList())

val SimTrade.plan: TradePlan get() = TradePlan(direction, stopLoss, takeProfit)

/** null, solange der Trade nicht abgeschlossen ist. */
val SimTrade.result: Double?
    get() = if (entry != null && exit != null) plan.resultInR(entry, exit) else null

val SimTrade.checkedIds: List<String> get() = Json.decodeFromString(checkedItems)

/** Summe aller abgeschlossenen Trades oder null, wenn es keinen gibt. */
fun List<SimTrade>.sumOfResults(): Double? = mapNotNull { it.result }.takeIf { it.isNotEmpty() }?.sum()

/** Lesen und Speichern können mit `android.database.SQLException` fehlschlagen. */
class SimRepository(
    private val dao: SimDao,
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    /** Alle Durchgänge, der älteste zuerst. */
    val runs: Flow<List<SimRun>> = combine(dao.observeSessions(), dao.observeTrades()) { sessions, trades ->
        val bySession = trades.groupBy { it.sessionId }
        sessions.map { SimRun(it, bySession[it.id].orEmpty()) }
    }

    /** Wer eine Übung schon einmal begonnen hat, kennt ihren Verlauf. Darum zählt nur der erste Durchgang. */
    suspend fun start(scenarioId: String, visibleCount: Int): SimRun {
        val at = now()
        val session = SimSession(
            id = newId(),
            scenarioId = scenarioId,
            visibleCount = visibleCount,
            isRepeat = dao.sessionCount(scenarioId) > 0,
            startedAt = at,
            finishedAt = null,
            updatedAt = at,
        )
        dao.addSession(session)
        return SimRun(session)
    }

    suspend fun order(session: SimSession, plan: TradePlan, checked: Collection<String>): SimTrade {
        val trade = SimTrade(
            id = newId(),
            sessionId = session.id,
            direction = plan.direction,
            stopLoss = plan.stopLoss,
            takeProfit = plan.takeProfit,
            decisionIndex = session.visibleCount - 1,
            entry = null,
            exit = null,
            exitReason = null,
            ambiguous = false,
            checkedItems = Json.encodeToString(checked.toList()),
            updatedAt = now(),
        )
        dao.saveTrade(trade)
        return trade
    }

    /** Speichert eine neu aufgedeckte Kerze, zusammen mit dem Trade und seiner Buchung, falls er sich verändert hat. */
    suspend fun reveal(
        session: SimSession,
        finished: Boolean,
        trade: SimTrade?,
        booking: Position? = null,
    ): SimSession {
        val at = now()
        val next = session.copy(
            visibleCount = session.visibleCount + 1,
            finishedAt = if (finished) at else null,
            updatedAt = at,
        )
        dao.saveStep(next, trade?.copy(updatedAt = at), booking)
        return next
    }

    /** null, wenn die Punkte keine Zeichnung ergeben. */
    suspend fun draw(sessionId: String, tool: DrawingTool, at: List<Anchor>): Drawing? {
        val drawing = tool.create(newId(), at) ?: return null
        dao.addDrawing(SimDrawing(drawing.id, sessionId, tool.name, Json.encodeToString<Drawing>(drawing), now()))
        return drawing
    }

    suspend fun removeDrawing(id: String) = dao.removeDrawing(id)

    /** Eine Zeichnung aus einer neueren App-Version bleibt gespeichert, wird aber nicht angezeigt. */
    suspend fun drawings(sessionId: String): List<Drawing> = dao.drawings(sessionId).mapNotNull {
        try {
            Json.decodeFromString<Drawing>(it.anchorsJson)
        } catch (_: SerializationException) {
            null
        }
    }
}

fun SimTrade.with(entry: Double, exit: Exit?): SimTrade =
    copy(entry = entry, exit = exit?.price, exitReason = exit?.reason, ambiguous = exit?.ambiguous == true)

private const val INDICATORS = "simulatorIndicators"
private const val MAGNET = "chartMagnet"

/** Merkt sich die zuletzt eingeblendeten Indikatoren und den Magnet auf diesem Gerät. */
class SimulatorSettings(private val preferences: SharedPreferences) {
    var indicators: List<Indicator>
        get() {
            val names = preferences.getStringSet(INDICATORS, null).orEmpty()
            return Indicator.entries.filter { it.name in names }
        }
        set(value) = preferences.edit().putStringSet(INDICATORS, value.map { it.name }.toSet()).apply()

    var magnet: Magnet
        get() = Magnet.entries.find { it.name == preferences.getString(MAGNET, null) } ?: Magnet.WEAK
        set(value) = preferences.edit().putString(MAGNET, value.name).apply()
}
