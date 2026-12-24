package ch.privat.chartcraft.domain

import kotlin.math.abs

/** Angenommene Gebühr pro Kauf und pro Verkauf, als Anteil am Betrag. Ein runder Beispielwert. */
const val FEE_RATE = 0.001

/** Wählbares Risiko pro Trade als Anteil am Kontostand. */
val RISK_SHARES = listOf(0.005, 0.01, 0.02)

/**
 * Stückzahl, bei welcher der Stop-Loss höchstens [riskShare] vom Kontostand [balance] kostet, ohne Gebühren.
 * Gekauft wird nie mehr, als [available] erlaubt, das Demokonto kennt keinen Kredit.
 */
fun positionSize(plan: TradePlan, entry: Double, balance: Double, riskShare: Double, available: Double): Double {
    val distance = abs(entry - plan.stopLoss)
    if (distance == 0.0 || entry <= 0.0) return 0.0
    val affordable = available / (entry * (1 + FEE_RATE))
    return minOf(balance * riskShare / distance, affordable).coerceAtLeast(0.0)
}

/** Gewinn oder Verlust in Franken, ohne Gebühren. */
fun profit(direction: Direction, quantity: Double, entry: Double, exit: Double): Double =
    (exit - entry) * direction.sign * quantity

fun fee(quantity: Double, price: Double): Double = quantity * price * FEE_RATE

/** Tiefster und höchster Kurs eines Zeitabschnitts, der bei [time] beginnt. */
data class PriceSpan(val time: Long, val low: Double, val high: Double)

data class TimedExit(val price: Double, val reason: ExitReason, val time: Long)

/**
 * Erster Abschnitt, in dem SL oder TP erreicht wurde. Bitcoin handelt rund um die Uhr, darum gilt der gewünschte
 * Kurs. Wurden beide erreicht, ist die Reihenfolge unbekannt und der SL zählt.
 */
fun TradePlan.firstExit(spans: List<PriceSpan>): TimedExit? = spans.sortedBy { it.time }.firstNotNullOfOrNull { span ->
    val worst = if (direction == Direction.LONG) span.low else span.high
    val best = if (direction == Direction.LONG) span.high else span.low
    when {
        !isStopValidAt(worst) -> TimedExit(stopLoss, ExitReason.STOP_LOSS, span.time)
        !isTargetValidAt(best) -> TimedExit(takeProfit, ExitReason.TAKE_PROFIT, span.time)
        else -> null
    }
}
