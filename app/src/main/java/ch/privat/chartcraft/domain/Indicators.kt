package ch.privat.chartcraft.domain

import kotlin.math.sqrt

/** Indikatoren, die ein Chart zeigen kann. [ownPane] braucht ein eigenes Feld unter dem Kurs. */
enum class Indicator(val ownPane: Boolean) {
    SMA_10(false),
    SMA_20(false),
    EMA_50(false),
    EMA_200(false),
    SMA_50(false),
    SMA_200(false),
    BOLLINGER(false),
    RSI(true),
    STOCHASTIC(true),
    MACD(true),
}

/** Mehr Felder unter dem Kurs machten alle zu niedrig. */
private const val MAX_PANES = 2

/** Schaltet [indicator] ein oder aus. Kommt ein Feld zu viel dazu, weicht das oberste. */
fun List<Indicator>.toggled(indicator: Indicator): List<Indicator> {
    if (indicator in this) return this - indicator
    val tooMany = if (indicator.ownPane) filter { it.ownPane }.dropLast(MAX_PANES - 1) else emptyList()
    return (this - tooMany.toSet() + indicator).sorted()
}

/** [lines] mit der wichtigsten Linie zuerst. Ein fehlender Wert heisst: Es gibt noch zu wenige Kerzen. */
data class IndicatorValues(val lines: List<List<Double?>>, val histogram: List<Double?> = emptyList())

private const val OSCILLATOR_PERIOD = 14
private const val SMOOTHING = 3
private const val BAND_PERIOD = 20
private const val BAND_WIDTH = 2.0
private const val MACD_FAST = 12
private const val MACD_SLOW = 26
private const val MACD_SIGNAL = 9

fun Indicator.valuesFor(candles: List<Candle>): IndicatorValues {
    val closes = candles.map { it.close }
    return when (this) {
        Indicator.SMA_10 -> IndicatorValues(listOf(movingAverage(closes, 10)))
        Indicator.SMA_20 -> IndicatorValues(listOf(movingAverage(closes, 20)))
        Indicator.EMA_50 -> IndicatorValues(listOf(exponentialAverage(closes, 50)))
        Indicator.EMA_200 -> IndicatorValues(listOf(exponentialAverage(closes, 200)))
        Indicator.SMA_50 -> IndicatorValues(listOf(movingAverage(closes, 50)))
        Indicator.SMA_200 -> IndicatorValues(listOf(movingAverage(closes, 200)))
        Indicator.BOLLINGER -> bollingerBands(closes)
        Indicator.RSI -> IndicatorValues(listOf(relativeStrength(closes)))
        Indicator.STOCHASTIC -> stochastic(candles)
        Indicator.MACD -> macd(closes)
    }
}

/** Einfacher Durchschnitt. Fehlt im Fenster ein Wert, fehlt auch der Durchschnitt. */
internal fun movingAverage(values: List<Double?>, period: Int): List<Double?> {
    var missing = 0
    var sum = 0.0
    return values.mapIndexed { index, value ->
        if (value == null) missing++ else sum += value
        if (index >= period) values[index - period].let { if (it == null) missing-- else sum -= it }
        if (index >= period - 1 && missing == 0) sum / period else null
    }
}

/** Beginnt mit dem einfachen Durchschnitt der ersten [period] Werte. */
internal fun exponentialAverage(values: List<Double?>, period: Int): List<Double?> {
    val weight = 2.0 / (period + 1)
    val start = movingAverage(values, period)
    var previous: Double? = null
    return values.mapIndexed { index, value ->
        val before = previous
        previous = if (before == null || value == null) start[index] else before + weight * (value - before)
        previous
    }
}

/** RSI nach Wilder: Der erste Wert ist ein einfacher Durchschnitt, danach wird geglättet. */
internal fun relativeStrength(closes: List<Double>, period: Int = OSCILLATOR_PERIOD): List<Double?> {
    val changes = closes.zipWithNext { a, b -> b - a }
    if (changes.size < period) return closes.map { null }
    var gain = changes.take(period).sumOf { maxOf(it, 0.0) } / period
    var loss = changes.take(period).sumOf { maxOf(-it, 0.0) } / period
    val result = MutableList<Double?>(period) { null }
    result += strength(gain, loss)
    changes.drop(period).forEach { change ->
        gain = (gain * (period - 1) + maxOf(change, 0.0)) / period
        loss = (loss * (period - 1) + maxOf(-change, 0.0)) / period
        result += strength(gain, loss)
    }
    return result
}

/** Ohne jede Bewegung gilt der Markt als ausgeglichen. */
private fun strength(gain: Double, loss: Double) = if (gain + loss == 0.0) 50.0 else 100 * gain / (gain + loss)

/** Langsamer Stochastik: zuerst %K, dann %D. */
private fun stochastic(candles: List<Candle>): IndicatorValues {
    val fast = candles.mapIndexed { index, candle ->
        if (index < OSCILLATOR_PERIOD - 1) return@mapIndexed null
        val window = candles.subList(index - OSCILLATOR_PERIOD + 1, index + 1)
        val low = window.minOf { it.low }
        val range = window.maxOf { it.high } - low
        if (range == 0.0) 50.0 else 100 * (candle.close - low) / range
    }
    val slow = movingAverage(fast, SMOOTHING)
    return IndicatorValues(listOf(slow, movingAverage(slow, SMOOTHING)))
}

/** Mitte, oberes und unteres Band. */
private fun bollingerBands(closes: List<Double>): IndicatorValues {
    val middle = movingAverage(closes, BAND_PERIOD)
    val width = middle.mapIndexed { index, average ->
        if (average == null) return@mapIndexed null
        val window = closes.subList(index - BAND_PERIOD + 1, index + 1)
        BAND_WIDTH * sqrt(window.sumOf { (it - average) * (it - average) } / BAND_PERIOD)
    }
    val upper = middle.combine(width) { a, b -> a + b }
    val lower = middle.combine(width) { a, b -> a - b }
    return IndicatorValues(listOf(middle, upper, lower))
}

private fun macd(closes: List<Double>): IndicatorValues {
    val fast = exponentialAverage(closes, MACD_FAST)
    val line = fast.combine(exponentialAverage(closes, MACD_SLOW)) { a, b -> a - b }
    val signal = exponentialAverage(line, MACD_SIGNAL)
    return IndicatorValues(listOf(line, signal), histogram = line.combine(signal) { a, b -> a - b })
}

private fun List<Double?>.combine(other: List<Double?>, operation: (Double, Double) -> Double): List<Double?> =
    zip(other) { a, b -> if (a == null || b == null) null else operation(a, b) }
