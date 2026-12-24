package ch.privat.chartcraft.domain

/** Unter dieser Anzahl Trades überwiegt der Zufall. */
const val MIN_TRADES_FOR_STATS = 20

/** Alle Beträge in Franken und nach Gebühren. */
data class TradeStats(
    /** Anteil der Trades mit Gewinn. */
    val hitRate: Double,
    val average: Double,
    /** Summe der Gewinne geteilt durch Summe der Verluste. null ohne Verlust. */
    val profitFactor: Double?,
    /** Grösster Rückgang vom bisherigen Höchststand, nie negativ. */
    val maxDrawdown: Double,
    /** Kontostand vor dem ersten und nach jedem Trade. */
    val curve: List<Double>,
) {
    val count: Int get() = curve.size - 1
}

/** [results] in zeitlicher Reihenfolge. null, wenn es noch keinen gibt. */
fun tradeStats(start: Double, results: List<Double>): TradeStats? {
    if (results.isEmpty()) return null
    val losses = -results.filter { it < 0 }.sum()
    val curve = results.runningFold(start, Double::plus)
    val peaks = curve.runningReduce(::maxOf)
    return TradeStats(
        hitRate = results.count { it > 0 }.toDouble() / results.size,
        average = results.average(),
        profitFactor = if (losses > 0) results.filter { it > 0 }.sum() / losses else null,
        maxDrawdown = peaks.zip(curve) { peak, value -> peak - value }.max(),
        curve = curve,
    )
}
