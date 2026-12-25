package ch.privat.chartcraft.data.user

import android.content.SharedPreferences
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.DrawingStyle
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.FEE_RATE
import ch.privat.chartcraft.domain.LEVERAGES
import ch.privat.chartcraft.domain.MARGIN_SHARES
import ch.privat.chartcraft.domain.RISK_SHARES
import ch.privat.chartcraft.domain.currency
import ch.privat.chartcraft.domain.sizeForRisk
import ch.privat.chartcraft.domain.toJson
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
    private val lock = Mutex()

    /**
     * Liest den Stand und lässt ihn von [change] verändern, ohne dass eine andere Änderung dazwischenkommt. Sonst
     * überschriebe zum Beispiel die laufende Kursprüfung eine Position, die inzwischen geschlossen ist. In [change]
     * darf weder ein weiterer Aufruf noch das Netz vorkommen.
     */
    suspend fun <T> edit(kind: AccountKind, change: suspend (Ledger) -> T): T =
        lock.withLock { change(ledger(kind).first()) }

    /** Stand des jüngsten Kontos dieser Art. */
    fun ledger(kind: AccountKind): Flow<Ledger> = combine(
        dao.observeAccounts(),
        dao.observeDeposits(),
        dao.observeOrders(),
        dao.observePositions(),
        dao.observeNotes(),
    ) { accounts, deposits, orders, positions, notes ->
        val current = accounts.lastOrNull { it.kind == kind } ?: firstAccount(kind)
        Ledger(
            account = current,
            deposits = deposits.filter { it.accountId == current.id },
            orders = orders.filter { it.accountId == current.id },
            positions = positions.filter { it.accountId == current.id },
            journal = notes.associate { it.positionId to it.toEntry() }.filterValues { !it.isEmpty },
        )
    }

    /** Buchungen aus Übungen über alle Konten, nach der ID ihres [SimTrade]. */
    val exercisePositions: Flow<Map<String, Position>> = dao.observePositions().map { positions ->
        positions.filter { it.isExercise }.associateBy { it.id }
    }

    /**
     * Speichert den Auftrag beim Kurs [price] und gibt seine ID zurück, mehrere zusammen als Scaled Order. null, wenn einer
     * ungültig ist oder das Geld fehlt.
     */
    suspend fun place(
        ledger: Ledger,
        requests: List<OrderRequest>,
        price: Double,
        at: Long = now(),
        replayId: String? = null,
        rate: Double? = null,
    ): String? {
        val id = newId()
        val single = requests.singleOrNull()
        val change = if (single != null) {
            ledger.place(single, price, at, id, replayId, rate)
        } else {
            ledger.placeScaled(requests, price, at, id, replayId, rate)
        } ?: return null
        save(ledger, change)
        return id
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

    /** Das laufende Replay dieses Kontos, damit es nach einem Neustart der App weitergeht. */
    suspend fun openReplay(ledger: Ledger): ReplaySession? = dao.openReplay(ledger.account.id)

    /** Beginnt ein Replay und beendet zugleich [previous] mit [change], alles oder nichts. */
    suspend fun startReplay(
        ledger: Ledger,
        dataset: String,
        timeframe: String,
        time: Long,
        hidden: Boolean,
        previous: ReplaySession?,
        change: LedgerChange,
    ): ReplaySession {
        val at = now()
        val next = ReplaySession(
            id = newId(),
            accountId = ledger.account.id,
            dataset = dataset,
            timeframe = timeframe,
            startTime = time,
            currentTime = time,
            hidden = hidden,
            startedAt = at,
            finishedAt = null,
            updatedAt = at,
        )
        dao.switchReplay(
            account = ledger.account,
            previous = previous?.copy(finishedAt = at, updatedAt = at),
            next = next,
            orders = change.orders.map { it.copy(updatedAt = at) },
            positions = change.positions.map { it.copy(updatedAt = at) },
        )
        return next
    }

    /** Zeichnungen eines Replays oder mit null jene am Live-Markt, die älteste zuerst. */
    suspend fun drawings(replayId: String?): List<SavedDrawing> = dao.drawings(replayId)

    /** Rechnet Zeichnungen im Live-Chart um, die noch in Franken stehen. false, wenn es keine gab. */
    suspend fun convertDrawings(rate: Double): Boolean {
        val old = dao.drawings(null).filter { !it.inDollars }
        old.forEach { dao.saveDrawing(it.inDollars(rate)) }
        return old.isNotEmpty()
    }

    fun newDrawing(replayId: String?, tool: DrawingTool, points: List<TimePoint>, style: DrawingStyle?) =
        SavedDrawing(newId(), replayId, tool.name, points.toJson(), now(), styleJson = style?.toJson(), inDollars = true)

    /** Dieselbe Zeichnung nochmals, unter eigener ID und immer beweglich. */
    fun copyOf(drawing: SavedDrawing) = drawing.copy(id = newId(), updatedAt = now(), locked = false)

    /** Legt die Zeichnung an oder ersetzt sie. */
    suspend fun saveDrawing(drawing: SavedDrawing) = dao.saveDrawing(drawing.copy(updatedAt = now()))

    suspend fun removeDrawing(id: String) = dao.removeDrawing(id)

    suspend fun saveNote(positionId: String, entry: JournalEntry) = dao.saveNote(entry.toNote(positionId, now()))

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
private const val EXERCISE_RISK = "exerciseRisk"
private const val MARGIN = "marginShare"
private const val LEVERAGE = "leverage"
private const val LOSS_LIMIT = "lossLimit"

/** Nach so vielen Verlusten am Tag ist Schluss. 0 heisst ohne Grenze. */
val LOSS_LIMITS = listOf(0, 2, 3, 5)

/** Womit ein neuer Auftrag beginnt. */
data class TradeDefaults(val riskShare: Double = 0.01, val leverage: Int = 1, val lossLimit: Int = 0)

/** Vorgaben für neue Aufträge und zuletzt gewählte Grössen. Bleibt auf diesem Gerät. */
class AccountSettings(private val preferences: SharedPreferences) {
    private val _defaults = MutableStateFlow(
        TradeDefaults().let { start ->
            TradeDefaults(
                riskShare = share(RISK, RISK_SHARES) ?: start.riskShare,
                leverage = preferences.getInt(LEVERAGE, start.leverage).takeIf { it in LEVERAGES } ?: start.leverage,
                lossLimit = preferences.getInt(LOSS_LIMIT, start.lossLimit).takeIf { it in LOSS_LIMITS } ?: start.lossLimit,
            )
        },
    )
    val defaults: StateFlow<TradeDefaults> = _defaults.asStateFlow()

    fun setDefaults(value: TradeDefaults) {
        preferences.edit()
            .putString(RISK, value.riskShare.toString())
            .putInt(LEVERAGE, value.leverage)
            .putInt(LOSS_LIMIT, value.lossLimit)
            .apply()
        _defaults.value = value
    }

    /** Gilt nur in den Übungen, bis dort ein anderes Risiko gewählt wird. */
    var exerciseRisk: Double
        get() = share(EXERCISE_RISK, RISK_SHARES) ?: defaults.value.riskShare
        set(value) = preferences.edit().putString(EXERCISE_RISK, value.toString()).apply()

    var marginShare: Double
        get() = share(MARGIN, MARGIN_SHARES) ?: DEFAULT_MARGIN
        set(value) = preferences.edit().putString(MARGIN, value.toString()).apply()

    private fun share(key: String, options: List<Double>): Double? =
        preferences.getString(key, null)?.toDoubleOrNull()?.takeIf { it in options }

    private companion object {
        const val DEFAULT_MARGIN = 0.1
    }
}
