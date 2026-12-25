package ch.privat.chartcraft.domain

import kotlin.math.abs

/** Länge der ATR, mit der die App den Abstand des Stop-Loss vergleicht. */
const val USUAL_RANGE_LENGTH = 14

/** So viele Kerzen genügen. Ältere ändern die geglättete Spanne nicht mehr spürbar. */
private const val RANGE_HISTORY = 200

/** Spanne einer Kerze samt der Lücke zur Kerze davor. */
private fun trueRanges(candles: List<Candle>): List<Double> = candles.mapIndexed { index, candle ->
    val before = candles.getOrNull(index - 1)?.close ?: candle.close
    maxOf(candle.high - candle.low, abs(candle.high - before), abs(candle.low - before))
}

/** ATR nach Wilder: durchschnittliche Spanne einer Kerze. */
internal fun averageTrueRange(candles: List<Candle>, period: Int): List<Double?> = smoothed(trueRanges(candles), period)

/** Übliche Spanne der letzten Kerzen oder null, wenn es noch zu wenige gibt. */
fun usualRange(candles: List<Candle>): Double? =
    averageTrueRange(candles.takeLast(RANGE_HISTORY), USUAL_RANGE_LENGTH).lastOrNull()?.takeIf { it > 0 }

/** Mitte, oberer und unterer Kanal. */
internal fun keltnerChannel(
    candles: List<Candle>,
    prices: List<Double>,
    period: Int,
    rangePeriod: Int,
    multiplier: Double,
): IndicatorValues {
    val middle = exponentialAverage(prices, period)
    val range = averageTrueRange(candles, rangePeriod)
    val upper = middle.combine(range) { a, b -> a + multiplier * b }
    val lower = middle.combine(range) { a, b -> a - multiplier * b }
    return IndicatorValues(listOf(middle, upper, lower))
}

/**
 * Erste Linie: Aufwärtstrend, sie liegt unter dem Kurs. Zweite Linie: Abwärtstrend, sie liegt darüber.
 * Eine Linie rückt nur in Trendrichtung nach. Schliesst der Kurs auf ihrer anderen Seite, wechselt der Trend.
 */
internal fun superTrend(candles: List<Candle>, period: Int, multiplier: Double): IndicatorValues {
    val ranges = averageTrueRange(candles, period)
    val up = MutableList<Double?>(candles.size) { null }
    val down = MutableList<Double?>(candles.size) { null }
    var support = Double.NEGATIVE_INFINITY
    var resistance = Double.POSITIVE_INFINITY
    var isRising = true
    candles.forEachIndexed { index, candle ->
        val range = ranges[index] ?: return@forEachIndexed
        val middle = (candle.high + candle.low) / 2
        val before = candles.getOrNull(index - 1)?.close ?: candle.close
        val isFirst = support == Double.NEGATIVE_INFINITY
        val nextSupport = (middle - multiplier * range).let { if (before >= support) maxOf(it, support) else it }
        val nextResistance = (middle + multiplier * range).let { if (before <= resistance) minOf(it, resistance) else it }
        isRising = when {
            isFirst -> candle.close >= candles.first().close
            isRising -> candle.close >= nextSupport
            else -> candle.close > nextResistance
        }
        support = nextSupport
        resistance = nextResistance
        if (isRising) up[index] = support else down[index] = resistance
    }
    return IndicatorValues(listOf(up, down))
}
