package ch.privat.chartcraft.data.user

import android.content.SharedPreferences
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.RISK_SHARES
import ch.privat.chartcraft.domain.TradePlan
import ch.privat.chartcraft.domain.TradeStats
import ch.privat.chartcraft.domain.fee
import ch.privat.chartcraft.domain.positionSize
import ch.privat.chartcraft.domain.profit
import ch.privat.chartcraft.domain.tradeStats
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

const val START_BALANCE = 10_000.0
private const val LIVE_MARKET = "BTC"

/** Gilt, bis das erste Konto gespeichert ist. Ohne Zeitpunkt, damit es auf jedem Gerät gleich ist. */
private val FIRST_ACCOUNT = DemoAccount(number = 1, startBalance = START_BALANCE, openedAt = 0, updatedAt = 0)

val DemoTrade.plan: TradePlan get() = TradePlan(direction, stopLoss, takeProfit)

/** Gewinn oder Verlust nach Gebühren, wenn der Trade bei [price] endet. */
fun DemoTrade.resultAt(price: Double): Double =
    profit(direction, quantity, entry, price) - fee(quantity, entry) - fee(quantity, price)

/** null, solange der Trade offen ist. */
val DemoTrade.result: Double? get() = exit?.let(::resultAt)

/** Stand des aktuellen Demokontos. */
data class DemoLedger(val account: DemoAccount, val trades: List<DemoTrade>) {
    /** Abgeschlossene Trades, der älteste zuerst. */
    val closed: List<DemoTrade> = trades.filter { it.closedAt != null }.sortedBy { it.closedAt }

    /** Offene Positionen am Live-Markt. Ein offener Trade im Simulator gehört zu seiner Übung. */
    val open: List<DemoTrade> = trades.filter { it.closedAt == null && it.source == TradeSource.LIVE }

    val balance: Double = account.startBalance + closed.sumOf { it.result ?: 0.0 }

    /** Geld, das nicht in offenen Positionen steckt. */
    val available: Double = (balance - open.sumOf { it.quantity * it.entry }).coerceAtLeast(0.0)

    val stats: TradeStats? = tradeStats(account.startBalance, closed.mapNotNull { it.result })
}

/** Lesen und Speichern können mit `android.database.SQLException` fehlschlagen. */
class DemoRepository(
    private val dao: DemoDao,
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    val ledger: Flow<DemoLedger> = combine(dao.observeAccounts(), dao.observeTrades()) { accounts, trades ->
        val current = accounts.lastOrNull() ?: FIRST_ACCOUNT
        DemoLedger(current, trades.filter { it.account == current.number })
    }

    /** Trades aus dem Simulator über alle Konten, nach ihrer ID. */
    val simulatorTrades: Flow<Map<String, DemoTrade>> = dao.observeTrades().map { trades ->
        trades.filter { it.source == TradeSource.SIMULATOR }.associateBy { it.id }
    }

    /** Kauft oder verkauft Bitcoin zum aktuellen Kurs [price]. false, wenn das Geld nicht reicht. */
    suspend fun openLive(ledger: DemoLedger, plan: TradePlan, price: Double, riskShare: Double): Boolean {
        val quantity = positionSize(plan, price, ledger.balance, riskShare, ledger.available)
        if (quantity <= 0.0) return false
        val at = now()
        val trade = DemoTrade(
            id = newId(),
            account = ledger.account.number,
            source = TradeSource.LIVE,
            market = LIVE_MARKET,
            direction = plan.direction,
            stopLoss = plan.stopLoss,
            takeProfit = plan.takeProfit,
            quantity = quantity,
            entry = price,
            openedAt = at,
            checkedUntil = at,
            exit = null,
            exitReason = null,
            closedAt = null,
            updatedAt = at,
        )
        dao.open(ledger.account, trade)
        return true
    }

    /** Speichert geschlossene oder weiter geprüfte Positionen. */
    suspend fun update(trades: List<DemoTrade>) {
        if (trades.isNotEmpty()) dao.updateTrades(trades.map { it.copy(updatedAt = now()) })
    }

    /**
     * Buchung zu einem Trade aus dem Simulator, gespeichert wird sie zusammen mit der Übung. Die Stückzahl steht
     * seit dem Einstieg fest. null, solange der Auftrag wartet.
     */
    suspend fun bookingFor(trade: SimTrade, scenarioId: String, riskShare: Double): DemoTrade? {
        val entry = trade.entry ?: return null
        val at = now()
        return (dao.trade(trade.id) ?: newBooking(trade, entry, scenarioId, riskShare, at)).copy(
            exit = trade.exit,
            exitReason = trade.exitReason,
            closedAt = if (trade.exit == null) null else at,
            updatedAt = at,
        )
    }

    private suspend fun newBooking(
        trade: SimTrade,
        entry: Double,
        scenarioId: String,
        riskShare: Double,
        at: Long,
    ): DemoTrade {
        val current = ledger.first()
        dao.addAccount(current.account)
        return DemoTrade(
            id = trade.id,
            account = current.account.number,
            source = TradeSource.SIMULATOR,
            market = scenarioId,
            direction = trade.direction,
            stopLoss = trade.stopLoss,
            takeProfit = trade.takeProfit,
            quantity = positionSize(trade.plan, entry, current.balance, riskShare, current.balance),
            entry = entry,
            openedAt = at,
            checkedUntil = at,
            exit = null,
            exitReason = null,
            closedAt = null,
            updatedAt = at,
        )
    }

    /** Beginnt neu mit dem Startbetrag. Das bisherige Konto bleibt gespeichert. */
    suspend fun restart(ledger: DemoLedger) {
        val at = now()
        dao.addAccount(DemoAccount(ledger.account.number + 1, START_BALANCE, openedAt = at, updatedAt = at))
    }
}

fun DemoTrade.closed(price: Double, reason: ExitReason, at: Long): DemoTrade =
    copy(exit = price, exitReason = reason, closedAt = at, checkedUntil = at)

private const val RISK = "demoRisk"

/** Merkt sich das zuletzt gewählte Risiko pro Trade auf diesem Gerät. */
class DemoSettings(private val preferences: SharedPreferences) {
    var riskShare: Double
        get() = preferences.getString(RISK, null)?.toDoubleOrNull()?.takeIf { it in RISK_SHARES } ?: DEFAULT_RISK
        set(value) = preferences.edit().putString(RISK, value.toString()).apply()

    private companion object {
        const val DEFAULT_RISK = 0.01
    }
}
