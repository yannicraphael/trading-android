package ch.privat.chartcraft.feature.trade

import androidx.annotation.StringRes
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.data.user.OrderRequest
import ch.privat.chartcraft.data.user.TradeOrder
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.FEE_RATE
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.OrderType
import ch.privat.chartcraft.domain.costOf
import ch.privat.chartcraft.domain.isTriggerValid
import ch.privat.chartcraft.domain.liquidationPrice
import ch.privat.chartcraft.domain.margin
import ch.privat.chartcraft.domain.profit
import kotlin.math.abs

/** Rundungsreste beim Umrechnen dürfen einen unveränderten Auftrag nicht verhindern. */
private const val TOLERANCE = 1.000_001

/** Neue Werte für einen wartenden Auftrag, wie sie in den Feldern stehen. */
data class OrderEdit(
    val orderId: String,
    val trigger: String,
    /** In Bitcoin. */
    val quantity: String,
    val stopLoss: String,
    val takeProfit: String,
)

internal fun TradeOrder.toEdit() = OrderEdit(
    orderId = id,
    trigger = NumberFormat.price(triggerPrice),
    quantity = NumberFormat.quantity(quantity),
    stopLoss = stopLoss?.let(NumberFormat::price).orEmpty(),
    takeProfit = takeProfit?.let(NumberFormat::price).orEmpty(),
)

/** [request] ist null, solange etwas fehlt oder nicht stimmt. */
data class OrderEditCheck(
    @StringRes val entryError: Int?,
    @StringRes val quantityError: Int?,
    @StringRes val stopError: Int?,
    @StringRes val targetError: Int?,
    /** In der Währung des Kontos. */
    val margin: Double?,
    val loss: Double?,
    val riskReward: Double?,
    val request: OrderRequest?,
)

/** Der Fehler zu einem Auslöser, der den Auftrag sofort ausführen würde. */
@StringRes
internal fun triggerError(type: OrderType, direction: Direction, entry: Double?, price: Double): Int? = when {
    entry == null -> R.string.price_error
    isTriggerValid(type, direction, entry, price) -> null
    type == OrderType.LIMIT && direction == Direction.LONG -> R.string.limit_error_long
    type == OrderType.LIMIT -> R.string.limit_error_short
    direction == Direction.LONG -> R.string.stop_order_error_long
    else -> R.string.stop_order_error_short
}

/** Rechnet die neuen Werte für [order] beim Kurs [price] durch. Dessen eigenes Geld ist dabei wieder frei. */
internal fun OrderEdit.check(order: TradeOrder, ledger: Ledger, price: Double, rate: Double): OrderEditCheck {
    val entry = NumberFormat.parsePrice(trigger)?.takeIf { it > 0 }
    // Unverändert gilt die genaue Grösse, im Feld steht sie gerundet.
    val size = if (quantity == NumberFormat.quantity(order.quantity)) order.quantity else NumberFormat.parsePrice(quantity)
    val stop = NumberFormat.parsePrice(stopLoss)
    val target = NumberFormat.parsePrice(takeProfit)
    fun error(text: String, value: Double?, isStop: Boolean): Int? = when {
        text.isBlank() -> null
        value == null -> R.string.price_error
        else -> {
            val liquidation = entry?.let { liquidationPrice(order.direction, it, order.leverage) }
            markError(order.direction, value, entry, liquidation, isStop)
        }
    }
    val entryError = triggerError(order.type, order.direction, entry, price)
    val stopError = error(stopLoss, stop, isStop = true)
    val targetError = error(takeProfit, target, isStop = false)
    val cost = if (entry == null || size == null) 0.0 else costOf(size, entry, order.leverage) * rate
    val free = ledger.available + order.reserved
    val quantityError = when {
        size == null || size <= 0 -> R.string.quantity_error
        cost > free * TOLERANCE -> R.string.quantity_too_large
        else -> null
    }
    val isValid = listOfNotNull(entryError, quantityError, stopError, targetError).isEmpty()
    val isPriced = entry != null && size != null && size > 0
    return OrderEditCheck(
        entryError = entryError,
        quantityError = quantityError,
        stopError = stopError,
        targetError = targetError,
        margin = if (isPriced) margin(size, entry, order.leverage) * rate else null,
        loss = when {
            !isPriced || stopError != null -> null
            stop == null -> -cost
            else -> (profit(order.direction, size, entry, stop) - size * (entry + stop) * FEE_RATE) * rate
        },
        riskReward = if (entry != null && stop != null && target != null && stopError == null && targetError == null) {
            abs(target - entry) / abs(entry - stop)
        } else {
            null
        },
        request = if (isValid && isPriced) {
            OrderRequest(order.type, order.direction, size, order.leverage, entry, stop, target)
        } else {
            null
        },
    )
}
