package ch.privat.chartcraft.domain

import kotlin.math.abs
import kotlin.math.roundToLong

private const val SUGGESTION_CANDLES = 10
private const val SUGGESTED_RISK_REWARD = 2.0

/** Etwas mehr als eine übliche Kerze, damit eine kleine Kursbewegung nicht gleich die Warnung im Auftragsblatt auslöst. */
private const val SUGGESTED_RANGES = 1.1

/** Kleinste sinnvolle Chance im Verhältnis zum Risiko, in Zehnteln wie in der Anzeige. */
private const val MIN_RISK_REWARD_TENTHS = 15

data class TradePlan(val direction: Direction, val stopLoss: Double, val takeProfit: Double)

fun TradePlan.isStopValidAt(price: Double): Boolean = (price - stopLoss) * direction.sign > 0

fun TradePlan.isTargetValidAt(price: Double): Boolean = (takeProfit - price) * direction.sign > 0

/** Long: SL < Kurs < TP. Short: TP < Kurs < SL. */
fun TradePlan.isValidAt(price: Double): Boolean = isStopValidAt(price) && isTargetValidAt(price)

/** Chance geteilt durch Risiko; null, wenn der Plan bei diesem Einstieg ungültig ist. */
fun TradePlan.riskReward(entry: Double): Double? =
    if (isValidAt(entry)) abs(takeProfit - entry) / abs(entry - stopLoss) else null

/** Mindestens 1:1.5. Gerundet wie in der Anzeige, damit Zahl und Urteil zusammenpassen. */
fun isRiskRewardSufficient(riskReward: Double?): Boolean =
    riskReward != null && (riskReward * 10).roundToLong() >= MIN_RISK_REWARD_TENTHS

/** Ergebnis in R: 1 R = geplantes Risiko (Abstand Einstieg zu SL). */
fun TradePlan.resultInR(entry: Double, exit: Double): Double =
    (exit - entry) * direction.sign / abs(entry - stopLoss)

data class Exit(val price: Double, val reason: ExitReason, val ambiguous: Boolean = false)

/** Prüft genau eine neu aufgedeckte Kerze. null = Trade bleibt offen. */
fun TradePlan.checkExit(candle: Candle): Exit? {
    val s = direction.sign
    val worst = if (direction == Direction.LONG) candle.low else candle.high
    val best = if (direction == Direction.LONG) candle.high else candle.low
    val hitsStop = (worst - stopLoss) * s <= 0
    val hitsTarget = (best - takeProfit) * s >= 0
    return when {
        // Eröffnungslücke: ausgeführt wird zum Eröffnungskurs, nicht zum gewünschten Kurs.
        (candle.open - stopLoss) * s <= 0 -> Exit(candle.open, ExitReason.STOP_LOSS)
        (candle.open - takeProfit) * s >= 0 -> Exit(candle.open, ExitReason.TAKE_PROFIT)
        // Beide Marken in einer Kerze: Reihenfolge unbekannt, darum gilt der SL.
        hitsStop -> Exit(stopLoss, ExitReason.STOP_LOSS, ambiguous = hitsTarget)
        hitsTarget -> Exit(takeProfit, ExitReason.TAKE_PROFIT)
        else -> null
    }
}

/** Stand eines Trades nach einer Kerze. [exit] ist null, solange er offen ist. */
data class Fill(val entry: Double, val exit: Exit?)

/**
 * Führt den Trade um eine neu aufgedeckte Kerze weiter. [entry] ist null, solange der Auftrag wartet.
 * [close] schliesst zur Eröffnung dieser Kerze, [isLast] schliesst zu ihrem Schlusskurs.
 * Das Ergebnis ist null, wenn der Auftrag verfällt, weil die Eröffnung schon jenseits von SL oder TP liegt.
 */
fun TradePlan.advance(entry: Double?, candle: Candle, close: Boolean, isLast: Boolean): Fill? {
    if (entry == null && !isValidAt(candle.open)) return null
    val filled = entry ?: candle.open
    val exit = when {
        close && entry != null -> Exit(candle.open, ExitReason.MANUAL)
        else -> checkExit(candle) ?: if (isLast) Exit(candle.close, ExitReason.END_OF_DATA) else null
    }
    return Fill(filled, exit)
}

/**
 * Vorschlag: SL am letzten Tief oder Hoch, TP doppelt so weit entfernt. Der SL liegt etwas mehr als eine übliche
 * Kerze entfernt, sonst würde ihn schon die normale Schwankung auslösen.
 */
fun suggestPlan(direction: Direction, visible: List<Candle>): TradePlan {
    val close = visible.last().close
    val recent = visible.takeLast(SUGGESTION_CANDLES)
    val swing = if (direction == Direction.LONG) recent.minOf { it.low } else recent.maxOf { it.high }
    val range = usualRange(visible) ?: averageTrueRange(visible)
    val distance = maxOf(abs(close - swing), range * SUGGESTED_RANGES)
    return TradePlan(
        direction = direction,
        stopLoss = (close - direction.sign * distance).toCents(),
        takeProfit = (close + direction.sign * distance * SUGGESTED_RISK_REWARD).toCents(),
    )
}

private fun Double.toCents(): Double = (this * 100).roundToLong() / 100.0
