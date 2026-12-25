package ch.privat.chartcraft.feature.trade

import androidx.annotation.StringRes
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.data.user.OrderRequest
import ch.privat.chartcraft.data.user.SavedDrawing
import ch.privat.chartcraft.data.user.look
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.FEE_RATE
import ch.privat.chartcraft.domain.LEVERAGES
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.OrderType
import ch.privat.chartcraft.domain.costOf
import ch.privat.chartcraft.domain.fibLevels
import ch.privat.chartcraft.domain.fundingPerDay
import ch.privat.chartcraft.domain.isTriggerValid
import ch.privat.chartcraft.domain.liquidationPrice
import ch.privat.chartcraft.domain.margin
import ch.privat.chartcraft.domain.profit
import ch.privat.chartcraft.domain.ratiosOf
import kotlin.math.abs

/** So viele Aufträge kann eine Scaled Order haben. */
internal val SCALED_COUNTS = 2..10
private const val START_COUNT = 5

/** Abstand des ersten und des letzten Auftrags vom Kurs, solange nichts anderes gewählt ist. */
private const val FIRST_DISTANCE = 0.01
private const val LAST_DISTANCE = 0.03

/** Ab hier gilt eine Korrektur als brauchbarer Einstieg. Flachere Niveaus sind anfangs abgewählt. */
private const val FIRST_RATIO = 0.382

/** So weit liegt der Stop-Loss hinter dem Beginn der Bewegung, als Anteil an ihr. */
private const val STOP_MARGIN = 0.02

/** Kleiner Unterschied, ab dem der Einsatz als begrenzt gilt. */
private const val NOTICEABLE = 0.999

/** Wie sich die Grösse vom ersten Auftrag, den der Kurs erreicht, bis zum letzten verändert. */
enum class ScaledShape {
    FLAT,
    GROWING,
    SHRINKING,
    ;

    /** Gewicht des Auftrags [index] von [count]. */
    internal fun weight(index: Int, count: Int): Int = when (this) {
        FLAT -> 1
        GROWING -> index + 1
        SHRINKING -> count - index
    }
}

/** Niveau einer Fibonacci-Zeichnung, auf das sich ein Auftrag legen lässt. */
data class ScaledLevel(val ratio: Double, val price: Double, val isChosen: Boolean)

/** Mehrere Limits statt eines einzigen, bei Phemex «Scaled Order». */
data class ScaledOrder(
    val from: String,
    val to: String,
    val count: Int = START_COUNT,
    val shape: ScaledShape = ScaledShape.FLAT,
    /** Aus der Zeichnung, leer ohne Fibonacci im Chart. */
    val levels: List<ScaledLevel> = emptyList(),
    /** Aufträge auf den gewählten [levels] statt gleichmässig verteilt. */
    val usesLevels: Boolean = false,
)

/** Ein Auftrag der Scaled Order. [ratio] ist null, wenn die Kurse gleichmässig verteilt sind. */
data class ScaledLeg(val price: Double, val quantity: Double, val ratio: Double? = null)

/** Scaled Order rund um den Kurs [price], samt Stop-Loss dahinter im bisherigen Abstand. */
internal fun Ticket.withScaled(price: Double, levels: List<ScaledLevel>): Ticket {
    val sign = direction.sign
    val last = price * (1 - sign * LAST_DISTANCE)
    val entry = NumberFormat.parsePrice(trigger)?.takeIf { type != OrderType.MARKET && it > 0 } ?: price
    val distance = NumberFormat.parsePrice(stopLoss)?.let { abs(entry - it) }
    return copy(
        type = OrderType.LIMIT,
        trigger = "",
        stopLoss = if (distance == null) stopLoss else NumberFormat.price(last - sign * distance),
        scaled = ScaledOrder(
            from = NumberFormat.price(price * (1 - sign * FIRST_DISTANCE)),
            to = NumberFormat.price(last),
            levels = levels,
        ),
    )
}

/** Alle Niveaus innerhalb der Bewegung. Gewählt sind jene, auf die der Kurs erst noch zurückkommen muss. */
internal fun Drawing.FibRetracement.scaledLevels(ratios: List<Double>, price: Double): List<ScaledLevel> =
    fibLevels(ratios.filter { it > 0 && it < 1 }).map {
        ScaledLevel(it.ratio, it.price, isChosen = it.ratio >= FIRST_RATIO && isTriggerValid(OrderType.LIMIT, direction, it.price, price))
    }

/** Eingeblendete Niveaus der gespeicherten Zeichnung, auch die eigenen. */
internal val SavedDrawing.shownRatios: List<Double>
    get() = look().style.let { it.ratiosOf(DrawingTool.FIB_RETRACEMENT) - it.hiddenRatios }

/** Nach einer Bewegung nach oben kauft man den Rücksetzer. */
internal val Drawing.FibRetracement.direction: Direction
    get() = if (end.price >= start.price) Direction.LONG else Direction.SHORT

/** Scaled Order auf den Niveaus der Zeichnung. Der Stop-Loss liegt hinter dem Beginn der Bewegung, das Ziel an ihrem Ende. */
internal fun Drawing.FibRetracement.ticket(
    ratios: List<Double>,
    price: Double,
    leverage: Int,
    riskShare: Double,
    marginShare: Double,
): Ticket {
    val levels = scaledLevels(ratios, price)
    val chosen = levels.filter { it.isChosen }.map { it.price }
    val stop = start.price - (end.price - start.price) * STOP_MARGIN
    return Ticket(
        direction = direction,
        type = OrderType.LIMIT,
        stopLoss = NumberFormat.price(stop),
        takeProfit = NumberFormat.price(end.price),
        leverage = (chosen.ifEmpty { listOf(price) }).minOf { leverageFor(direction, it, stop, leverage) },
        riskShare = riskShare,
        marginShare = marginShare,
    ).withScaled(price, levels).let {
        val scaled = checkNotNull(it.scaled)
        it.copy(
            stopLoss = NumberFormat.price(stop),
            scaled = if (chosen.isEmpty()) scaled else scaled.copy(
                usesLevels = true,
                from = NumberFormat.price(if (direction == Direction.LONG) chosen.max() else chosen.min()),
                to = NumberFormat.price(if (direction == Direction.LONG) chosen.min() else chosen.max()),
            ),
        )
    }
}

/** Kurse der Aufträge, der nächste zuerst. null, wenn eine Eingabe fehlt. */
private fun ScaledOrder.prices(direction: Direction): List<Pair<Double, Double?>>? {
    val prices = if (usesLevels) {
        levels.filter { it.isChosen }.map { it.price to it.ratio }
    } else {
        val first = NumberFormat.parsePrice(from)?.takeIf { it > 0 } ?: return null
        val last = NumberFormat.parsePrice(to)?.takeIf { it > 0 } ?: return null
        List(count) { first + (last - first) * it / (count - 1) to null }
    }
    return prices.sortedBy { (price, _) -> -direction.sign * price }
}

/** Rechnet alle Aufträge zusammen durch. Risiko und Einsatz gelten für alle zusammen. */
internal fun Ticket.checkScaled(scaled: ScaledOrder, ledger: Ledger, price: Double, rate: Double): TicketCheck {
    val prices = scaled.prices(direction)
    val stop = NumberFormat.parsePrice(stopLoss)
    val target = NumberFormat.parsePrice(takeProfit)
    val entries = prices.orEmpty().map { it.first }

    @StringRes
    val entryError = when {
        prices == null -> R.string.price_error
        entries.any { !isTriggerValid(OrderType.LIMIT, direction, it, price) } ->
            if (direction == Direction.LONG) R.string.scaled_error_long else R.string.scaled_error_short
        entries.size < SCALED_COUNTS.first -> R.string.scaled_error_count
        entries.distinct().size < entries.size -> R.string.scaled_error_same
        else -> null
    }

    /** Jeder Auftrag muss für sich gelten, sonst verfiele er später beim Ausführen. */
    fun error(text: String, value: Double?, isStop: Boolean): Int? = when {
        text.isBlank() -> null
        value == null -> R.string.price_error
        else -> entries.firstNotNullOfOrNull {
            markError(direction, value, it, liquidationPrice(direction, it, leverage), isStop)
        }
    }
    val stopError = error(stopLoss, stop, isStop = true)
    val targetError = error(takeProfit, target, isStop = false)

    val weights = entries.indices.map { scaled.shape.weight(it, entries.size) }
    fun total(value: (Double) -> Double) = entries.zip(weights) { entry, weight -> weight * value(entry) }.sum()
    val cost = total { costOf(1.0, it, leverage) }
    val available = ledger.available / rate
    val risk = ledger.balance / rate * riskShare
    val unit = when {
        entryError != null || stopError != null || cost <= 0 -> 0.0
        stop != null -> minOf(risk / total { abs(it - stop) }, available / cost)
        else -> available * marginShare / cost
    }
    val legs = prices.orEmpty().zip(weights) { (entry, ratio), weight -> ScaledLeg(entry, weight * unit, ratio) }
    val quantity = legs.sumOf { it.quantity }
    val average = if (quantity > 0) legs.sumOf { it.price * it.quantity } / quantity else null
    fun resultAt(exit: Double?): Double? = if (exit == null || quantity <= 0) {
        null
    } else {
        legs.sumOf {
            profit(direction, it.quantity, it.price, exit) - it.quantity * (it.price + exit) * FEE_RATE
        } * rate
    }
    val isComplete = entryError == null && stopError == null && targetError == null && quantity > 0
    return TicketCheck(
        entry = average,
        stopLoss = stop,
        takeProfit = target,
        hasStop = stopLoss.isNotBlank(),
        quantity = quantity,
        margin = legs.sumOf { margin(it.quantity, it.price, leverage) } * rate,
        liquidation = null,
        loss = if (stop != null) resultAt(stop) else (-unit * cost * rate).takeIf { quantity > 0 },
        gain = resultAt(target).takeIf { targetError == null },
        riskReward = if (average != null && stop != null && target != null && targetError == null) {
            abs(target - average) / abs(average - stop)
        } else {
            null
        },
        stopDistance = if (average != null && stop != null) abs(average - stop) else null,
        isCapped = quantity > 0 && stop != null && unit * total { abs(it - stop) } < risk * NOTICEABLE,
        entryError = entryError,
        stopError = stopError,
        targetError = targetError,
        fittingLeverage = if (stopError == R.string.stop_error_liquidation && stop != null) {
            entries.minOf { leverageFor(direction, it, stop, leverage) }
        } else {
            null
        },
        maxLeverage = if (entries.isNotEmpty() && stop != null && entries.all { (it - stop) * direction.sign > 0 }) {
            entries.minOf { leverageFor(direction, it, stop, LEVERAGES.last()) }
        } else {
            null
        },
        fee = 2 * legs.sumOf { it.quantity * it.price } * FEE_RATE * rate,
        funding = legs.sumOf { fundingPerDay(direction, leverage, it.quantity, it.price) } * rate,
        requests = if (isComplete) {
            legs.map { OrderRequest(OrderType.LIMIT, direction, it.quantity, leverage, it.price, stop, target) }
        } else {
            emptyList()
        },
        legs = legs,
    )
}
