package ch.privat.chartcraft.feature.simulator

import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.TradePlan
import ch.privat.chartcraft.domain.isStopValidAt
import ch.privat.chartcraft.domain.isTargetValidAt
import ch.privat.chartcraft.domain.isValidAt
import ch.privat.chartcraft.domain.riskReward
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** Ein Tipp auf + oder − verändert den Kurs um so viel. Ab 1000 wächst der Schritt mit der Grösse des Kurses. */
private const val PRICE_STEP = 0.1
private const val LARGE_PRICE = 1000.0

/** Eingabe zu einem Trade, geprüft gegen den letzten Schluss [close]. Kurse sind null, wenn sie nicht lesbar sind. */
internal data class TradeDraft(
    val direction: Direction,
    val close: Double,
    val stopText: String,
    val targetText: String,
) {
    private val stop: Double? = NumberFormat.parsePrice(stopText)
    private val target: Double? = NumberFormat.parsePrice(targetText)

    val stopError: Int?
        get() = when {
            stop == null -> R.string.price_error
            TradePlan(direction, stop, close).isStopValidAt(close) -> null
            direction == Direction.LONG -> R.string.stop_error_long
            else -> R.string.stop_error_short
        }

    val targetError: Int?
        get() = when {
            target == null -> R.string.price_error
            TradePlan(direction, close, target).isTargetValidAt(close) -> null
            direction == Direction.LONG -> R.string.target_error_long
            else -> R.string.target_error_short
        }

    /** null, solange ein Feld einen Fehler hat. */
    val plan: TradePlan?
        get() = if (stop != null && target != null) {
            TradePlan(direction, stop, target).takeIf { it.isValidAt(close) }
        } else {
            null
        }

    /** Abstand zum SL als Anteil am Kurs, immer negativ. */
    val risk: Double? get() = plan?.let { -abs(close - it.stopLoss) / close }

    val chance: Double? get() = plan?.let { abs(it.takeProfit - close) / close }

    val riskReward: Double? get() = plan?.riskReward(close)
}

private fun stepAt(price: Double): Double =
    if (price < LARGE_PRICE) PRICE_STEP else 10.0.pow(floor(log10(price)) - 3)

/** Ist der Text kein Kurs, bleibt er stehen. */
internal fun stepPrice(text: String, steps: Int): String {
    val price = NumberFormat.parsePrice(text) ?: return text
    return NumberFormat.price((price + steps * stepAt(price)).coerceAtLeast(0.0))
}
