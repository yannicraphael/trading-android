package ch.privat.chartcraft.data.user

import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.FEE_RATE
import ch.privat.chartcraft.domain.Marks
import ch.privat.chartcraft.domain.Mistake
import ch.privat.chartcraft.domain.OrderStatus
import ch.privat.chartcraft.domain.OrderType
import ch.privat.chartcraft.domain.PriceSpan
import ch.privat.chartcraft.domain.ResultGroup
import ch.privat.chartcraft.domain.RiskResult
import ch.privat.chartcraft.domain.RiskStats
import ch.privat.chartcraft.domain.Setup
import ch.privat.chartcraft.domain.TradeStats
import ch.privat.chartcraft.domain.costOf
import ch.privat.chartcraft.domain.exitIn
import ch.privat.chartcraft.domain.fillPrice
import ch.privat.chartcraft.domain.fundingBetween
import ch.privat.chartcraft.domain.isTriggerValid
import ch.privat.chartcraft.domain.liquidationPrice
import ch.privat.chartcraft.domain.margin
import ch.privat.chartcraft.domain.profit
import ch.privat.chartcraft.domain.resultsBy
import ch.privat.chartcraft.domain.riskStats
import ch.privat.chartcraft.domain.tradeStats
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlinx.serialization.Serializable

const val BITCOIN = "BTC"

/** Rundungsfehler beim Rechnen mit Kommazahlen dürfen keinen Auftrag verhindern. */
private const val ROUNDING = 1e-6

/** Übungen laufen neben dem Konto her: Offen binden sie kein Geld, geschlossen zählt ihr Ergebnis. */
val Position.isExercise: Boolean get() = market != BITCOIN

/** Ein Live-Trade von vor der Umstellung auf Dollar. Seine Kurse stehen in Franken. */
val Position.isInFrancs: Boolean get() = rate == null && replayId == null && !isExercise

/** Trennt in der ID eines teilweise geschlossenen Trades seine ID von der Nummer des Teils. */
private const val PART = "-teil-"

/** Trennt in der ID eines Auftrags aus einer Scaled Order die gemeinsame ID von seiner Nummer. */
private const val SCALED = "-scaled-"

/** Teilweise geschlossene Positionen bestehen aus mehreren Einträgen, die diese ID teilen. */
val Position.tradeId: String get() = id.substringBefore(PART)

/** Alle Positionen aus einer Scaled Order sind zusammen ein Trade. Sonst zählte sie mehrfach, auch als Verlust. */
val Position.groupId: String get() = id.substringBefore(SCALED).substringBefore(PART)

/** ID der Scaled Order, zu der der Auftrag gehört. null bei einem einzelnen Auftrag. */
val TradeOrder.scaledId: String? get() = id.substringBefore(SCALED).takeIf { SCALED in id }

/** Nummer in der Scaled Order, die erste ist 1. */
val TradeOrder.scaledNumber: Int? get() = id.substringAfter(SCALED, "").toIntOrNull()

val Position.isPart: Boolean get() = PART in id

val Position.isOpen: Boolean get() = closedAt == null

val Position.marks: Marks get() = Marks(direction, stopLoss, takeProfit, liquidationPrice)

/** Rechnet einen Betrag in Dollar in die Währung des Kontos um. */
val Position.money: Double get() = rate ?: 1.0

/**
 * Gewinn oder Verlust nach Gebühren und bisherigem Funding, wenn die Position bei [price] endet. Mehr als die Margin
 * kostet der Kurs nie.
 */
fun Position.resultAt(price: Double, reason: ExitReason? = null): Double {
    val entryFee = quantity * entry * feeRate * money
    val gain = (profit(direction, quantity, entry, price) - quantity * price * feeRate) * money
    return when {
        reason == ExitReason.LIQUIDATION -> -margin
        liquidationPrice != null -> maxOf(gain, -margin)
        else -> gain
    } - entryFee - funding
}

/** null, solange die Position offen ist. */
val Position.result: Double? get() = exit?.let { resultAt(it, exitReason) }

/** Von der letzten Kerze zählt nur der Ausstieg. Ob ihr Hoch oder Tief davor oder danach kam, ist nicht bekannt. */
fun Position.closed(price: Double, reason: ExitReason, at: Long, ambiguous: Boolean = false): Position =
    seen(price, price).funded(price, at).copy(exit = price, exitReason = reason, ambiguous = ambiguous, closedAt = at, checkedUntil = at)

private val Position.samePosition: List<Any?> get() = listOf(groupId, stopLoss, takeProfit, rate, leverage)

private fun List<Position>.merged(): Position {
    val quantity = sumOf { it.quantity }
    return first().copy(
        quantity = quantity,
        entry = sumOf { it.quantity * it.entry } / quantity,
        margin = sumOf { it.margin },
        funding = sumOf { it.funding },
        // Die erste Grenze zählt, denn dort endet der erste Teil.
        liquidationPrice = mapNotNull { it.liquidationPrice }.let { all ->
            if (first().direction == Direction.LONG) all.maxOrNull() else all.minOrNull()
        },
    )
}

/** Derselbe Trade mit nur einem Anteil von Stückzahl, Margin und bisherigem Funding. */
private fun Position.portion(share: Double): Position =
    copy(quantity = quantity * share, margin = margin * share, funding = funding * share)

/** Verbucht das Funding seit der letzten Prüfung. */
private fun Position.funded(price: Double, until: Long): Position =
    copy(
        funding = funding +
            fundingBetween(direction, leverage, quantity, price, from = checkedUntil, until = until) * money,
    )

private fun Position.seen(high: Double, low: Double): Position =
    copy(highest = highest?.let { maxOf(it, high) }, lowest = lowest?.let { minOf(it, low) })

/** Bei diesem Kurs decken Gewinn und Verlust genau Gebühren und bisheriges Funding. */
val Position.breakEven: Double
    get() {
        val s = direction.sign
        return (entry * (1 + s * feeRate) + s * funding / (quantity * money)) / (1 - s * feeRate)
    }

/** Geplanter Verlust am ersten Stop-Loss, ohne Gebühren. Das ist 1 R. null ohne Stop-Loss. */
val Position.risk: Double? get() = plannedStop?.let { quantity * abs(entry - it) * money }?.takeIf { it > 0 }

/** Ergebnis, wenn die Position an ihrem besten oder schlechtesten Kurs geendet hätte. */
val Position.best: Double? get() = (if (direction == Direction.LONG) highest else lowest)?.let(::resultAt)
val Position.worst: Double? get() = (if (direction == Direction.LONG) lowest else highest)?.let(::resultAt)

/** Auftrag, wie er im Auftragsblatt steht. [trigger] ist null beim Kauf zum Marktpreis. */
data class OrderRequest(
    val type: OrderType,
    val direction: Direction,
    val quantity: Double,
    val leverage: Int = 1,
    val trigger: Double? = null,
    val stopLoss: Double? = null,
    val takeProfit: Double? = null,
) {
    fun marksAt(entry: Double) = Marks(direction, stopLoss, takeProfit, liquidationPrice(direction, entry, leverage))
}

/** Neue oder veränderte Zeilen, die zusammen gespeichert werden. */
data class LedgerChange(val orders: List<TradeOrder> = emptyList(), val positions: List<Position> = emptyList()) {
    val filled: List<TradeOrder> get() = orders.filter { it.status == OrderStatus.FILLED }
    val rejected: List<TradeOrder> get() = orders.filter { it.status == OrderStatus.REJECTED }
    val closed: List<Position> get() = positions.filter { !it.isOpen }

    /** Etwas, das man sehen will, nicht nur ein neuer Zeitpunkt der Prüfung. */
    val isEvent: Boolean get() = closed.isNotEmpty() || orders.any { it.status != OrderStatus.PENDING }
}

/** Ergebnis aller geschlossenen Teile eines Trades. */
val List<Position>.sum: Double get() = sumOf { it.result ?: 0.0 }

/** Ergebnis eines Trades in R. null, wenn ein Teil ohne Stop-Loss begann. */
val List<Position>.riskMultiple: Double? get() = sum / sumOf { it.risk ?: return null }

/** Trades, die etwas gemeinsam haben: eine Angabe im Journal oder das Replay. */
@Serializable
sealed interface TradeGroup {
    @Serializable
    data class ByMistake(val mistake: Mistake) : TradeGroup

    @Serializable
    data class BySetup(val setup: Setup) : TradeGroup

    @Serializable
    data class InReplay(val replayId: String) : TradeGroup
}

/** Wann der Trade wirklich endete. Im Replay liegt [Position.closedAt] in der Kursgeschichte. */
private val Position.handledAt: Long get() = if (replayId == null) closedAt ?: updatedAt else updatedAt

/** Stand des aktuellen Kontos einer Art. */
data class Ledger(
    val account: Account,
    val deposits: List<AccountDeposit> = emptyList(),
    val orders: List<TradeOrder> = emptyList(),
    val positions: List<Position> = emptyList(),
    /** Einträge im Journal nach der ID ihrer Position, auch aus anderen Konten. Leere fehlen. */
    val journal: Map<String, JournalEntry> = emptyMap(),
) {
    val currency: Currency get() = account.currency

    /** Startbetrag und Einzahlungen. */
    val capital: Double = account.startBalance + deposits.sumOf { it.amount }

    /**
     * Abgeschlossene Positionen, die älteste zuerst. Sortiert nach dem Handeln, denn im Replay liegt [Position.closedAt]
     * in der Kursgeschichte.
     */
    val closed: List<Position> =
        positions.filter { !it.isOpen }.sortedWith(compareBy({ it.updatedAt }, { it.closedAt }))

    val open: List<Position> = positions.filter { it.isOpen && !it.isExercise }
    val pending: List<TradeOrder> = orders.filter { it.status == OrderStatus.PENDING }

    val balance: Double = capital + closed.sumOf { it.result ?: 0.0 }
    val usedMargin: Double = open.sumOf { it.margin }
    val reserved: Double = pending.sumOf { it.reserved }

    /** Funding offener Positionen ist schon bezahlt oder eingegangen. */
    private val paidFunding: Double = open.sumOf { it.funding }

    /** Geld für neue Aufträge. */
    val available: Double = (balance - usedMargin - reserved - paidFunding).coerceAtLeast(0.0)

    /** Abgeschlossene Trades. Teile desselben Trades zählen zusammen als einer. */
    private val trades: List<List<Position>> = closed.groupBy { it.groupId }.values.toList()

    /** Einzahlungen zählen nicht mit, sonst sähen sie wie Gewinne aus. */
    val stats: TradeStats? = tradeStats(account.startBalance, trades.map { it.sum })

    /** null, solange noch kein Trade mit Stop-Loss abgeschlossen ist. */
    val riskStats: RiskStats? = riskStats(
        trades.mapNotNull { parts ->
            val risk = parts.sumOf { it.risk ?: return@mapNotNull null }
            RiskResult(parts.sum / risk, parts.sumOf { it.best ?: 0.0 } / risk, parts.sumOf { it.worst ?: 0.0 } / risk)
        },
    )

    private val noted: List<Pair<JournalEntry, Double>> =
        trades.mapNotNull { parts -> noteOf(parts.first())?.let { it to parts.sum } }

    val setups: List<ResultGroup<Setup>> =
        resultsBy(noted.mapNotNull { (entry, result) -> entry.setup?.let { it to result } })

    /** Ein Trade mit mehreren Fehlern zählt bei jedem davon. */
    val mistakes: List<ResultGroup<Mistake>> =
        resultsBy(noted.flatMap { (entry, result) -> entry.mistakes.map { it to result } })

    /** Abgeschlossene Trades dieser Gruppe, der neueste zuerst. */
    fun tradesIn(group: TradeGroup): List<List<Position>> =
        trades.filter { parts ->
            val entry = noteOf(parts.first())
            when (group) {
                is TradeGroup.ByMistake -> entry != null && group.mistake in entry.mistakes
                is TradeGroup.BySetup -> entry?.setup == group.setup
                is TradeGroup.InReplay -> parts.first().replayId == group.replayId
            }
        }.asReversed()

    /** Trades, die am Tag [day] mit Verlust endeten. Übungen zählen nicht. */
    fun lossesOn(day: LocalDate, zone: ZoneId): Int = trades.count { parts ->
        parts.none { it.isExercise } && parts.sum < 0 &&
            Instant.ofEpochMilli(parts.maxOf { it.handledAt }).atZone(zone).toLocalDate() == day
    }

    /** Schliesst den Anteil [share] der Position beim Kurs [price]. Er wird ein eigener Eintrag, der Rest läuft weiter. */
    fun closePart(position: Position, share: Double, price: Double, at: Long): LedgerChange {
        require(share > 0 && share < 1) { "Anteil muss zwischen 0 und 1 liegen" }
        val number = positions.count { it.isPart && it.tradeId == position.tradeId } + 1
        val current = position.funded(price, at).copy(checkedUntil = at)
        val part = current.portion(share).copy(id = "${position.id}$PART$number").closed(price, ExitReason.MANUAL, at)
        return LedgerChange(positions = listOf(part, current.portion(1 - share).seen(price, price)))
    }

    /** Unter dieser ID steht der Eintrag im Journal. Eine Scaled Order hat nur einen, auch wenn sie mehrere Positionen hat. */
    fun noteId(position: Position): String =
        positions.asSequence().filter { it.groupId == position.groupId }.map { it.tradeId }.firstOrNull { it in journal }
            ?: position.tradeId

    fun noteOf(position: Position): JournalEntry? = journal[noteId(position)]

    /**
     * Offene Positionen, wie sie zu sehen sind. Teile einer Scaled Order mit denselben Marken stehen als eine da, mit dem
     * durchschnittlichen Einstieg und der ID des ersten Teils.
     */
    val running: List<Position> = open.groupBy { it.samePosition }.values.map { it.merged() }

    /** Alle offenen Teile der gezeigten Position [id]. */
    fun partsOf(id: String): List<Position> {
        val position = open.find { it.id == id } ?: return emptyList()
        return open.filter { it.samePosition == position.samePosition }
    }

    fun position(id: String): Position? = positions.find { it.id == id }

    /** Kontostand samt dem jetzigen Wert der offenen Positionen. */
    fun equity(price: Double?): Double = balance + open.sumOf { it.resultAt(price ?: it.entry) }

    fun with(change: LedgerChange): Ledger {
        val orderIds = change.orders.map { it.id }.toSet()
        val positionIds = change.positions.map { it.id }.toSet()
        return copy(
            orders = orders.filterNot { it.id in orderIds } + change.orders,
            positions = positions.filterNot { it.id in positionIds } + change.positions,
        )
    }

    /**
     * Position oder wartender Auftrag beim Kurs [price]. null, wenn der Auftrag nicht gültig ist oder das Geld fehlt.
     * [rate] ist der Wert eines Dollars in der Währung des Kontos.
     */
    fun place(
        request: OrderRequest,
        price: Double,
        at: Long,
        id: String,
        replayId: String? = null,
        rate: Double? = null,
    ): LedgerChange? {
        val entry = request.trigger ?: price
        val cost = costOf(request.quantity, entry, request.leverage) * (rate ?: 1.0)
        val isValid = request.quantity > 0 && cost <= available + ROUNDING &&
            isTriggerValid(request.type, request.direction, entry, price) && request.marksAt(entry).isValidAt(entry)
        if (!isValid) return null
        val order = TradeOrder(
            id = id,
            accountId = account.id,
            replayId = replayId,
            market = BITCOIN,
            type = request.type,
            direction = request.direction,
            quantity = request.quantity,
            leverage = request.leverage,
            reserved = cost,
            triggerPrice = request.trigger,
            stopLoss = request.stopLoss,
            takeProfit = request.takeProfit,
            status = OrderStatus.PENDING,
            placedAt = at,
            checkedUntil = at,
            doneAt = null,
            updatedAt = at,
            rate = rate,
        )
        // Zum Marktpreis entsteht die Position sofort, ein Auftrag wäre nur eine Kopie davon.
        return if (request.type == OrderType.MARKET) {
            LedgerChange(positions = listOf(order.toPosition(price, at)))
        } else {
            LedgerChange(orders = listOf(order))
        }
    }

    /** Gibt alle Aufträge einer Scaled Order zusammen auf. null, wenn auch nur einer davon nicht geht. */
    fun placeScaled(
        requests: List<OrderRequest>,
        price: Double,
        at: Long,
        id: String,
        replayId: String? = null,
        rate: Double? = null,
    ): LedgerChange? {
        val after = requests.foldIndexed(this) { index, ledger, request ->
            ledger.with(ledger.place(request, price, at, "$id$SCALED${index + 1}", replayId, rate) ?: return null)
        }
        return LedgerChange(orders = after.orders - orders.toSet())
    }

    /** Ändert einen wartenden Auftrag ab [at]. null, wenn die neuen Werte nicht gehen oder das Geld fehlt. */
    fun changeOrder(order: TradeOrder, request: OrderRequest, price: Double, at: Long, rate: Double?): LedgerChange? =
        copy(orders = orders - order).place(request, price, at, order.id, order.replayId, rate)
            ?.let { change -> LedgerChange(orders = change.orders.map { it.copy(placedAt = order.placedAt) }) }

    /**
     * Führt Aufträge und Positionen eines Replays oder des Live-Markts um ein Stück Kursverlauf weiter, das bei
     * [from] beginnt und bei [until] endet. Frei werdendes Geld zählt erst danach. Mit [hasGaps] gilt bei einem Sprung
     * über eine Marke der Eröffnungskurs, sonst die Marke selbst.
     */
    fun advance(
        candle: Candle,
        from: Long,
        until: Long,
        hasGaps: Boolean,
        replayId: String? = null,
    ): LedgerChange {
        var free = available
        val doneOrders = mutableListOf<TradeOrder>()
        val changed = open.filter { it.replayId == replayId && it.checkedUntil <= from }
            .map { it.checked(candle, until, hasGaps, filledBy = null) }
            .toMutableList()
        pending.filter { it.replayId == replayId && it.checkedUntil <= from }.forEach { order ->
            val trigger = order.triggerPrice ?: candle.open
            val price = fillPrice(order.type, order.direction, trigger, candle, hasGaps)
            if (price == null) {
                doneOrders += order.copy(checkedUntil = until)
                return@forEach
            }
            val extra = costOf(order.quantity, price, order.leverage) * (order.rate ?: 1.0) - order.reserved
            val position = order.toPosition(price, until)
            if (extra > free + ROUNDING || !position.marks.isValidAt(price)) {
                doneOrders += order.copy(status = OrderStatus.REJECTED, checkedUntil = until, doneAt = until)
                return@forEach
            }
            free -= maxOf(extra, 0.0)
            doneOrders += order.copy(status = OrderStatus.FILLED, checkedUntil = until, doneAt = until)
            val atOpen = hasGaps && price == candle.open
            changed += position.checked(candle, until, hasGaps, filledBy = if (atOpen) null else order.type)
        }
        return LedgerChange(doneOrders, changed)
    }
}

private fun Position.checked(candle: Candle, until: Long, hasGaps: Boolean, filledBy: OrderType?): Position {
    val exit = marks.exitIn(candle, filledBy, hasGaps)
    if (exit == null) {
        // Löst ein Auftrag mitten in der Kerze aus, zählt von ihr nur der Schluss. Der Rest kann davor gewesen sein.
        val after = if (filledBy == null) seen(candle.high, candle.low) else seen(candle.close, candle.close)
        return after.funded(candle.close, until).copy(checkedUntil = until)
    }
    return closed(exit.price, exit.reason, until, exit.ambiguous)
}

private fun TradeOrder.toPosition(entry: Double, at: Long) = Position(
    // Dieselbe ID, damit ein Auftrag auch nach einem Import nie zweimal ausgeführt wird.
    id = id,
    accountId = accountId,
    replayId = replayId,
    market = market,
    direction = direction,
    quantity = quantity,
    entry = entry,
    leverage = leverage,
    margin = margin(quantity, entry, leverage) * (rate ?: 1.0),
    feeRate = FEE_RATE,
    liquidationPrice = liquidationPrice(direction, entry, leverage),
    stopLoss = stopLoss,
    takeProfit = takeProfit,
    openedAt = at,
    checkedUntil = at,
    exit = null,
    exitReason = null,
    ambiguous = false,
    closedAt = null,
    updatedAt = at,
    plannedStop = stopLoss,
    highest = entry,
    lowest = entry,
    rate = rate,
)

/**
 * Holt am Live-Markt den Verlauf seit der letzten Prüfung nach. Bitcoin handelt rund um die Uhr, darum gelten die
 * Marken selbst als Ausführungskurs.
 */
fun Ledger.follow(spans: List<PriceSpan>): LedgerChange {
    val after = spans.sortedBy { it.time }.fold(this) { ledger, span ->
        ledger.with(ledger.advance(span.toCandle(), from = span.time, until = span.time, hasGaps = false))
    }
    return LedgerChange(after.orders - orders.toSet(), after.positions - positions.toSet())
}

/**
 * Stellt offene Live-Positionen und wartende Aufträge von Franken auf Dollar um. Stückzahl, Margin und Ergebnis in
 * Franken bleiben gleich. Abgeschlossene Trades behalten ihre Kurse, denn der damalige Wechselkurs ist nicht bekannt.
 */
fun Ledger.inDollars(rate: Double): LedgerChange = LedgerChange(
    orders = pending.filter { it.rate == null }.map {
        it.copy(
            triggerPrice = it.triggerPrice?.div(rate),
            stopLoss = it.stopLoss?.div(rate),
            takeProfit = it.takeProfit?.div(rate),
            rate = rate,
        )
    },
    positions = open.filter { it.rate == null }.map {
        it.copy(
            entry = it.entry / rate,
            liquidationPrice = it.liquidationPrice?.div(rate),
            stopLoss = it.stopLoss?.div(rate),
            takeProfit = it.takeProfit?.div(rate),
            plannedStop = it.plannedStop?.div(rate),
            highest = it.highest?.div(rate),
            lowest = it.lowest?.div(rate),
            rate = rate,
        )
    },
)
