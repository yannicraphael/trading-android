package ch.privat.chartcraft.data.user

import android.content.SharedPreferences
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.FEE_RATE
import ch.privat.chartcraft.domain.RISK_SHARES
import ch.privat.chartcraft.domain.currency
import ch.privat.chartcraft.domain.sizeForRisk
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

const val START_BALANCE = 10_000.0

/** Gilt, bis das erste Konto gespeichert ist. Ohne Zeitpunkt, damit es auf jedem Gerät gleich ist. */
private fun firstAccount(kind: AccountKind) = newAccount(kind, number = 1, at = 0)

private fun newAccount(kind: AccountKind, number: Int, at: Long) =
    Account(accountId(kind, number), kind, number, kind.currency, START_BALANCE, openedAt = at, updatedAt = at)

/** Lesen und Speichern können mit `android.database.SQLException` fehlschlagen. */
class AccountRepository(
    private val dao: AccountDao,
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    /** Stand des jüngsten Kontos dieser Art. */
    fun ledger(kind: AccountKind): Flow<Ledger> = combine(
        dao.observeAccounts(),
        dao.observeDeposits(),
        dao.observeOrders(),
        dao.observePositions(),
    ) { accounts, deposits, orders, positions ->
        val current = accounts.lastOrNull { it.kind == kind } ?: firstAccount(kind)
        Ledger(
            account = current,
            deposits = deposits.filter { it.accountId == current.id },
            orders = orders.filter { it.accountId == current.id },
            positions = positions.filter { it.accountId == current.id },
        )
    }

    /** Buchungen aus Übungen über alle Konten, nach der ID ihres [SimTrade]. */
    val exercisePositions: Flow<Map<String, Position>> = dao.observePositions().map { positions ->
        positions.filter { it.isExercise }.associateBy { it.id }
    }

    /** Speichert den Auftrag beim Kurs [price]. false, wenn er nicht gültig ist oder das Geld fehlt. */
    suspend fun place(
        ledger: Ledger,
        request: OrderRequest,
        price: Double,
        at: Long = now(),
        replayId: String? = null,
    ): Boolean {
        val change = ledger.place(request, price, at, newId(), replayId) ?: return false
        save(ledger, change)
        return true
    }

    /** Speichert eine Veränderung und mit [replay] zugleich dessen Stand. */
    suspend fun save(ledger: Ledger, change: LedgerChange, replay: ReplaySession? = null) {
        val at = now()
        dao.save(
            account = ledger.account,
            replay = replay?.copy(updatedAt = at),
            orders = change.orders.map { it.copy(updatedAt = at) },
            positions = change.positions.map { it.copy(updatedAt = at) },
        )
    }

    suspend fun deposit(ledger: Ledger, amount: Double) {
        require(amount > 0) { "Betrag muss positiv sein" }
        val at = now()
        dao.deposit(ledger.account, AccountDeposit(newId(), ledger.account.id, amount, at, updatedAt = at))
    }

    /** Beginnt neu mit dem Startbetrag. Das bisherige Konto bleibt gespeichert. */
    suspend fun restart(ledger: Ledger) {
        dao.addAccount(ledger.account)
        dao.addAccount(newAccount(ledger.account.kind, ledger.account.number + 1, now()))
    }

    /**
     * Buchung zu einem Trade aus einer Übung, gespeichert wird sie zusammen mit der Übung. Die Stückzahl steht
     * seit dem Einstieg fest. null, solange der Auftrag wartet.
     */
    suspend fun bookingFor(trade: SimTrade, scenarioId: String, riskShare: Double): Position? {
        val entry = trade.entry ?: return null
        val at = now()
        return (dao.position(trade.id) ?: newBooking(trade, entry, scenarioId, riskShare, at)).copy(
            exit = trade.exit,
            exitReason = trade.exitReason,
            ambiguous = trade.ambiguous,
            closedAt = if (trade.exit == null) null else at,
            updatedAt = at,
        )
    }

    /** Übungen handeln immer ohne Hebel und mit dem ganzen Kontostand. */
    private suspend fun newBooking(
        trade: SimTrade,
        entry: Double,
        scenarioId: String,
        riskShare: Double,
        at: Long,
    ): Position {
        val current = ledger(AccountKind.REPLAY).first()
        dao.addAccount(current.account)
        val quantity = sizeForRisk(current.balance * riskShare, entry, trade.stopLoss, current.balance)
        return Position(
            id = trade.id,
            accountId = current.account.id,
            replayId = null,
            market = scenarioId,
            direction = trade.direction,
            quantity = quantity,
            entry = entry,
            leverage = 1,
            margin = quantity * entry,
            feeRate = FEE_RATE,
            liquidationPrice = null,
            stopLoss = trade.stopLoss,
            takeProfit = trade.takeProfit,
            openedAt = at,
            checkedUntil = at,
            exit = null,
            exitReason = null,
            ambiguous = false,
            closedAt = null,
            updatedAt = at,
        )
    }
}

private const val RISK = "demoRisk"

/** Merkt sich das zuletzt gewählte Risiko pro Trade auf diesem Gerät. */
class AccountSettings(private val preferences: SharedPreferences) {
    var riskShare: Double
        get() = preferences.getString(RISK, null)?.toDoubleOrNull()?.takeIf { it in RISK_SHARES } ?: DEFAULT_RISK
        set(value) = preferences.edit().putString(RISK, value.toString()).apply()

    private companion object {
        const val DEFAULT_RISK = 0.01
    }
}
