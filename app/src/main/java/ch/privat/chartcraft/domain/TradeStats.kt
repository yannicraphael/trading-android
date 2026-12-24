package ch.privat.chartcraft.domain

import kotlin.math.abs

/** Angenommene Gebühr pro Kauf und pro Verkauf, als Anteil am Kurs. Ein runder Beispielwert. */
const val FEE_RATE = 0.001

/** Unter dieser Anzahl Trades überwiegt der Zufall. */
const val MIN_TRADES_FOR_STATS = 20

/** Gebühren für Ein- und Ausstieg, gemessen am geplanten Risiko. */
fun TradePlan.feesInR(entry: Double, exit: Double): Double = (entry + exit) * FEE_RATE / abs(entry - stopLoss)

/** [result] und [fees] in R. [isClean] heisst: Der Plan war vollständig, unabhängig vom Ergebnis. */
data class ClosedTrade(val result: Double, val fees: Double, val isClean: Boolean)

/** Alle Werte in R. Ausser [sumAfterFees] ist alles ohne Gebühren gerechnet. */
data class TradeStats(
    val sum: Double,
    val sumAfterFees: Double,
    /** Anteil der Trades mit Gewinn. */
    val hitRate: Double,
    /** Summe der Gewinne geteilt durch Summe der Verluste. null ohne Verlust. */
    val profitFactor: Double?,
    /** Grösster Rückgang vom bisherigen Höchststand, nie negativ. */
    val maxDrawdown: Double,
    /** Zwischenstand nach jedem Trade, beginnt bei 0. */
    val curve: List<Double>,
    val clean: TradeGroup?,
    val withGaps: TradeGroup?,
) {
    val count: Int get() = curve.size - 1
    val average: Double get() = sum / count
}

data class TradeGroup(val count: Int, val average: Double)

/** [trades] in zeitlicher Reihenfolge. null, wenn es noch keinen gibt. */
fun tradeStats(trades: List<ClosedTrade>): TradeStats? {
    if (trades.isEmpty()) return null
    val results = trades.map { it.result }
    val losses = -results.filter { it < 0 }.sum()
    val curve = results.runningFold(0.0, Double::plus)
    val peaks = curve.runningReduce(::maxOf)
    return TradeStats(
        sum = curve.last(),
        sumAfterFees = curve.last() - trades.sumOf { it.fees },
        hitRate = results.count { it > 0 }.toDouble() / results.size,
        profitFactor = if (losses > 0) results.filter { it > 0 }.sum() / losses else null,
        maxDrawdown = peaks.zip(curve) { peak, value -> peak - value }.max(),
        curve = curve,
        clean = trades.filter { it.isClean }.toGroup(),
        withGaps = trades.filterNot { it.isClean }.toGroup(),
    )
}

private fun List<ClosedTrade>.toGroup(): TradeGroup? =
    if (isEmpty()) null else TradeGroup(size, sumOf { it.result } / size)
