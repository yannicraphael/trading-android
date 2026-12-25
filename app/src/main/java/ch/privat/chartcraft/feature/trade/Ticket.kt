package ch.privat.chartcraft.feature.trade

import androidx.annotation.StringRes
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.data.user.OrderRequest
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.FEE_RATE
import ch.privat.chartcraft.domain.LEVERAGES
import ch.privat.chartcraft.domain.Marks
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.OrderType
import ch.privat.chartcraft.domain.affordable
import ch.privat.chartcraft.domain.costOf
import ch.privat.chartcraft.domain.fundingPerDay
import ch.privat.chartcraft.domain.isTriggerValid
import ch.privat.chartcraft.domain.liquidationPrice
import ch.privat.chartcraft.domain.margin
import ch.privat.chartcraft.domain.profit
import ch.privat.chartcraft.domain.sizeForRisk
import kotlin.math.abs

/** Kleiner Unterschied, ab dem der Einsatz als begrenzt gilt. */
private const val NOTICEABLE = 0.999

/** Abstand des vorgeschlagenen Auslösers vom Kurs. */
private const val TRIGGER_DISTANCE = 0.01

/** Näher am Kurs lohnt sich kein wartender Auftrag. */
private const val AT_PRICE = 0.001

/** Offenes Auftragsblatt mit den Texten, wie sie in den Feldern stehen. Leere Marken sind erlaubt. */
data class Ticket(
    val direction: Direction,
    val type: OrderType = OrderType.MARKET,
    val trigger: String = "",
    val stopLoss: String = "",
    val takeProfit: String = "",
    val leverage: Int = 1,
    /** Verlust am Stop-Loss als Anteil am Kontostand. Gilt mit Stop-Loss. */
    val riskShare: Double,
    /** Margin als Anteil am freien Geld. Gilt ohne Stop-Loss. */
    val marginShare: Double,
    /** Mehrere Limits statt eines. [trigger] ist dann leer. */
    val scaled: ScaledOrder? = null,
)

/** Grösster Hebel bis [limit], bei dem der Stop-Loss noch vor der Liquidation liegt. */
internal fun leverageFor(direction: Direction, entry: Double, stopLoss: Double, limit: Int): Int = LEVERAGES.lastOrNull {
    it <= limit && markError(direction, stopLoss, entry, liquidationPrice(direction, entry, it), isStop = true) == null
} ?: 1

/** Auftrag zum Plan beim Kurs [price]. Liegt der Einstieg praktisch beim Kurs, wird sofort gehandelt. */
internal fun Drawing.Plan.ticket(price: Double, leverage: Int, riskShare: Double, marginShare: Double): Ticket {
    val type = when {
        abs(entry.price / price - 1) < AT_PRICE -> OrderType.MARKET
        (entry.price < price) == (direction == Direction.LONG) -> OrderType.LIMIT
        else -> OrderType.STOP
    }
    return Ticket(
        direction = direction,
        type = type,
        trigger = if (type == OrderType.MARKET) "" else NumberFormat.price(entry.price),
        stopLoss = NumberFormat.price(stop.price),
        takeProfit = NumberFormat.price(target.price),
        leverage = leverageFor(direction, entry.price, stop.price, leverage),
        riskShare = riskShare,
        marginShare = marginShare,
    )
}

/** Vorschlag, der zu [type] passt: Ein Limit wartet auf einen besseren Kurs, ein Stop auf einen schlechteren. */
internal fun suggestTrigger(type: OrderType, direction: Direction, price: Double): Double {
    val better = 1 - direction.sign * TRIGGER_DISTANCE
    return price * if (type == OrderType.LIMIT) better else 2 - better
}

/** Wechselt die Auftragsart. Stop-Loss und Take-Profit wandern mit dem Einstieg mit, ihr Abstand bleibt gleich. */
internal fun Ticket.withType(type: OrderType, price: Double): Ticket {
    scaled?.let { return withoutScaled(it, price).withType(type, price) }
    val before = NumberFormat.parsePrice(trigger)?.takeIf { this.type != OrderType.MARKET && it > 0 } ?: price
    val entry = if (type == OrderType.MARKET) price else suggestTrigger(type, direction, price)
    fun shifted(mark: String) = NumberFormat.parsePrice(mark)?.let { NumberFormat.price(it * entry / before) } ?: mark
    return copy(
        type = type,
        trigger = if (type == OrderType.MARKET) "" else NumberFormat.price(entry),
        stopLoss = shifted(stopLoss),
        takeProfit = shifted(takeProfit),
    )
}

/** Der Stop-Loss lag hinter dem letzten Auftrag. Bei einem einzelnen gilt derselbe Abstand ab dem Kurs. */
private fun Ticket.withoutScaled(scaled: ScaledOrder, price: Double): Ticket {
    val last = NumberFormat.parsePrice(scaled.to)
    val distance = NumberFormat.parsePrice(stopLoss)?.let { stop -> last?.let { abs(it - stop) } }
    return copy(
        scaled = null,
        stopLoss = if (distance == null) stopLoss else NumberFormat.price(price - direction.sign * distance),
    )
}

/** Geprüftes Auftragsblatt. */
data class TicketCheck(
    val entry: Double?,
    val stopLoss: Double?,
    val takeProfit: Double?,
    val hasStop: Boolean,
    val quantity: Double,
    val margin: Double,
    val liquidation: Double?,
    val loss: Double?,
    val gain: Double?,
    val riskReward: Double?,
    /** Abstand zwischen Einstieg und gültigem Stop-Loss. */
    val stopDistance: Double?,
    /** Das Geld reicht nicht für das ganze gewählte Risiko. */
    val isCapped: Boolean,
    @StringRes val entryError: Int?,
    @StringRes val stopError: Int?,
    @StringRes val targetError: Int?,
    /** Höchster Hebel, mit dem der Stop-Loss vor der Liquidation liegt. Nur gesetzt, wenn der gewählte zu hoch ist. */
    val fittingLeverage: Int?,
    /** Höchster Hebel für diesen Stop-Loss, null ohne gültigen Stop-Loss. */
    val maxLeverage: Int?,
    /** Gebühr für Kauf und Verkauf zum Einstiegskurs. */
    val fee: Double,
    /** Funding pro Tag, negativ wenn es Geld einbringt. */
    val funding: Double,
    /** Leer, solange etwas fehlt oder nicht stimmt. Mehrere sind es nur bei einer Scaled Order. */
    val requests: List<OrderRequest>,
    val legs: List<ScaledLeg> = emptyList(),
) {
    val request: OrderRequest? get() = requests.singleOrNull()
}

/** Rechnet das Blatt beim Kurs [price] durch. [rate] ist der Wert eines Dollars in der Währung des Kontos. */
fun Ticket.check(ledger: Ledger, price: Double, rate: Double = 1.0): TicketCheck {
    scaled?.let { return checkScaled(it, ledger, price, rate) }
    val triggerPrice = NumberFormat.parsePrice(trigger)?.takeIf { it > 0 }
    val entry = if (type == OrderType.MARKET) price else triggerPrice
    val stop = NumberFormat.parsePrice(stopLoss)
    val target = NumberFormat.parsePrice(takeProfit)
    val liquidation = entry?.let { liquidationPrice(direction, it, leverage) }

    val entryError = triggerError(type, direction, entry, price)
    val stopError = if (stopLoss.isBlank()) null else markError(stop, entry, liquidation, isStop = true)
    val targetError = if (takeProfit.isBlank()) null else markError(target, entry, liquidation, isStop = false)

    val risk = ledger.balance / rate * riskShare
    val available = ledger.available / rate
    val quantity = when {
        entry == null || stopError != null -> 0.0
        stop != null -> sizeForRisk(risk, entry, stop, available, leverage)
        else -> affordable(available * marginShare, entry, leverage)
    }
    fun resultAt(exit: Double?): Double? =
        if (entry == null || exit == null || quantity <= 0) {
            null
        } else {
            (profit(direction, quantity, entry, exit) - quantity * (entry + exit) * FEE_RATE) * rate
        }
    val waitingPrice = triggerPrice.takeIf { type != OrderType.MARKET }
    val request = OrderRequest(type, direction, quantity, leverage, waitingPrice, stop, target)
    val isComplete = entryError == null && stopError == null && targetError == null && quantity > 0
    return TicketCheck(
        entry = entry,
        stopLoss = stop,
        takeProfit = target,
        hasStop = stopLoss.isNotBlank(),
        quantity = quantity,
        margin = if (entry == null) 0.0 else margin(quantity, entry, leverage) * rate,
        liquidation = liquidation,
        // Ohne Stop-Loss ist bei der Liquidation die ganze Margin samt Kaufgebühr weg.
        loss = if (stop != null) resultAt(stop) else entry?.let { -costOf(quantity, it, leverage) * rate },
        gain = resultAt(target).takeIf { targetError == null },
        riskReward = if (entry != null && stop != null && target != null && stopError == null && targetError == null) {
            abs(target - entry) / abs(entry - stop)
        } else {
            null
        },
        stopDistance = if (entry != null && stop != null && stopError == null) abs(entry - stop) else null,
        isCapped = entry != null && stop != null && stopError == null &&
            quantity * abs(entry - stop) < risk * NOTICEABLE,
        entryError = entryError,
        stopError = stopError,
        targetError = targetError,
        fittingLeverage = if (stopError == R.string.stop_error_liquidation && entry != null && stop != null) {
            leverageFor(direction, entry, stop, leverage)
        } else {
            null
        },
        maxLeverage = if (entry != null && stop != null && isStopOnRightSide(entry, stop)) {
            leverageFor(direction, entry, stop, LEVERAGES.last())
        } else {
            null
        },
        fee = 2 * quantity * (entry ?: 0.0) * FEE_RATE * rate,
        funding = fundingPerDay(direction, leverage, quantity, entry ?: 0.0) * rate,
        requests = if (isComplete) listOf(request) else emptyList(),
    )
}

private fun Ticket.isStopOnRightSide(entry: Double, stop: Double) = (stop < entry) == (direction == Direction.LONG)

private fun Ticket.markError(value: Double?, entry: Double?, liquidation: Double?, isStop: Boolean): Int? =
    if (value == null) R.string.price_error else markError(direction, value, entry, liquidation, isStop)

/** null, wenn die Marke passt oder sich noch nicht beurteilen lässt. */
@StringRes
internal fun markError(direction: Direction, value: Double, entry: Double?, liquidation: Double?, isStop: Boolean): Int? {
    if (entry == null) return null
    val marks = Marks(
        direction = direction,
        stopLoss = value.takeIf { isStop },
        takeProfit = value.takeIf { !isStop },
        liquidation = liquidation,
    )
    val isLong = direction == Direction.LONG
    return when {
        marks.isValidAt(entry) -> null
        isStop && marks.copy(liquidation = null).isValidAt(entry) -> R.string.stop_error_liquidation
        isStop -> if (isLong) R.string.stop_error_long else R.string.stop_error_short
        else -> if (isLong) R.string.target_error_long else R.string.target_error_short
    }
}

/** Neue Marken für eine offene Position. */
data class PositionEdit(val positionId: String, val stopLoss: String, val takeProfit: String)
