package ch.privat.chartcraft.domain

import kotlin.math.abs

/** Angenommene Gebühr pro Kauf und pro Verkauf, als Anteil am Betrag. Ein runder Beispielwert. */
const val FEE_RATE = 0.001

/** So viel der Position muss als Sicherheit übrig bleiben. Vorher wird liquidiert. Ein üblicher Beispielwert. */
const val MAINTENANCE_RATE = 0.005

/** Wählbares Risiko pro Trade als Anteil am Kontostand. */
val RISK_SHARES = listOf(0.005, 0.01, 0.02)

/** Wählbarer Einsatz als Anteil am freien Geld, für Aufträge ohne Stop-Loss. */
val MARGIN_SHARES = listOf(0.05, 0.1, 0.25, 0.5)

val LEVERAGES = listOf(1, 2, 5, 10, 25, 50, 100)

/** Ab hier löst schon die Schwankung innerhalb einer einzigen 4-Stunden-Kerze oft die Liquidation aus. */
const val HIGH_LEVERAGE = 25

fun margin(quantity: Double, entry: Double, leverage: Int): Double = quantity * entry / leverage

/** Gewinn oder Verlust ohne Gebühren. */
fun profit(direction: Direction, quantity: Double, entry: Double, exit: Double): Double =
    (exit - entry) * direction.sign * quantity

fun liquidationPrice(direction: Direction, entry: Double, leverage: Int): Double =
    entry * (1 - direction.sign * (1.0 / leverage - MAINTENANCE_RATE))

/** Geld, das ein Kauf bindet oder kostet: Margin und Gebühr. */
fun costOf(quantity: Double, entry: Double, leverage: Int): Double =
    margin(quantity, entry, leverage) + quantity * entry * FEE_RATE

/** Grösste Stückzahl, die sich mit [money] eröffnen lässt. */
fun affordable(money: Double, entry: Double, leverage: Int): Double =
    if (entry <= 0.0) 0.0 else (money / (entry * (1.0 / leverage + FEE_RATE))).coerceAtLeast(0.0)

/** Stückzahl, bei welcher der Stop-Loss höchstens [risk] kostet, ohne Gebühren und nie über [available] hinaus. */
fun sizeForRisk(risk: Double, entry: Double, stopLoss: Double, available: Double, leverage: Int = 1): Double {
    val distance = abs(entry - stopLoss)
    if (distance == 0.0) return 0.0
    return minOf(risk / distance, affordable(available, entry, leverage)).coerceAtLeast(0.0)
}
