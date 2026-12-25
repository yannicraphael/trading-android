package ch.privat.chartcraft.domain

import ch.privat.chartcraft.domain.IndicatorField.DEVIATION
import ch.privat.chartcraft.domain.IndicatorField.FAST
import ch.privat.chartcraft.domain.IndicatorField.LENGTH
import ch.privat.chartcraft.domain.IndicatorField.MAX_STEP
import ch.privat.chartcraft.domain.IndicatorField.MULTIPLIER
import ch.privat.chartcraft.domain.IndicatorField.RANGE_LENGTH
import ch.privat.chartcraft.domain.IndicatorField.SIGNAL
import ch.privat.chartcraft.domain.IndicatorField.SLOW
import ch.privat.chartcraft.domain.IndicatorField.SMOOTHING
import ch.privat.chartcraft.domain.IndicatorField.START_STEP
import kotlin.math.abs
import kotlin.math.roundToInt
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
    DONCHIAN(false),
    PARABOLIC_SAR(false),
    KELTNER(false),
    SUPERTREND(false),

    /** Hoch und Tief von Vortag und Vorwoche. Sie kommen nicht aus den Kerzen des Charts, siehe [KeyLevels]. */
    KEY_LEVELS(false),

    /** Gilt für den sichtbaren Ausschnitt und entsteht darum erst beim Zeichnen, siehe [volumeProfile]. */
    VOLUME_PROFILE(false),

    /** Färbt die Kerzen nach ihrem Volumen, siehe [volumeStrengths]. */
    VECTOR_CANDLES(false),
    ATR(true),
    RSI(true),
    STOCHASTIC(true),
    MACD(true),
    ADX(true),
    CCI(true),
    MOMENTUM(true),
    ON_BALANCE_VOLUME(true),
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
private const val CCI_FACTOR = 0.015

fun Indicator.valuesFor(candles: List<Candle>, settings: IndicatorSettings = IndicatorSettings()): IndicatorValues {
    val prices = candles.map { settings.source.of(it) }
    fun number(field: IndicatorField) = value(field, settings)
    fun count(field: IndicatorField) = value(field, settings).roundToInt()
    return when (this) {
        Indicator.SMA_10, Indicator.SMA_20, Indicator.SMA_50, Indicator.SMA_200 ->
            IndicatorValues(listOf(movingAverage(prices, count(LENGTH))))
        Indicator.EMA_50, Indicator.EMA_200 -> IndicatorValues(listOf(exponentialAverage(prices, count(LENGTH))))
        Indicator.BOLLINGER -> bollingerBands(prices, count(LENGTH), number(DEVIATION))
        Indicator.RSI -> IndicatorValues(listOf(relativeStrength(prices, count(LENGTH))))
        Indicator.STOCHASTIC -> stochastic(candles, count(LENGTH), count(SMOOTHING), count(SIGNAL))
        Indicator.MACD -> macd(prices, count(FAST), count(SLOW), count(SIGNAL))
        Indicator.DONCHIAN -> donchianChannel(candles, count(LENGTH))
        Indicator.PARABOLIC_SAR -> IndicatorValues(listOf(parabolicSar(candles, number(START_STEP), number(MAX_STEP))))
        Indicator.ADX -> directionalMovement(candles, count(LENGTH))
        Indicator.CCI -> IndicatorValues(listOf(commodityChannel(candles, count(LENGTH))))
        Indicator.MOMENTUM -> IndicatorValues(listOf(rateOfChange(prices, count(LENGTH))))
        Indicator.ON_BALANCE_VOLUME -> IndicatorValues(listOf(onBalanceVolume(candles)))
        Indicator.ATR -> IndicatorValues(listOf(averageTrueRange(candles, count(LENGTH))))
        Indicator.KELTNER ->
            keltnerChannel(candles, prices, count(LENGTH), count(RANGE_LENGTH), number(MULTIPLIER))
        Indicator.SUPERTREND -> superTrend(candles, count(LENGTH), number(MULTIPLIER))
        Indicator.KEY_LEVELS, Indicator.VOLUME_PROFILE, Indicator.VECTOR_CANDLES -> IndicatorValues(emptyList())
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
private fun stochastic(candles: List<Candle>, period: Int, smoothing: Int, signal: Int): IndicatorValues {
    val fast = candles.mapIndexed { index, candle ->
        if (index < period - 1) return@mapIndexed null
        val window = candles.subList(index - period + 1, index + 1)
        val low = window.minOf { it.low }
        val range = window.maxOf { it.high } - low
        if (range == 0.0) 50.0 else 100 * (candle.close - low) / range
    }
    val slow = movingAverage(fast, smoothing)
    return IndicatorValues(listOf(slow, movingAverage(slow, signal)))
}

/** Mitte, oberes und unteres Band. */
private fun bollingerBands(prices: List<Double>, period: Int, deviation: Double): IndicatorValues {
    val middle = movingAverage(prices, period)
    val width = middle.mapIndexed { index, average ->
        if (average == null) return@mapIndexed null
        val window = prices.subList(index - period + 1, index + 1)
        deviation * sqrt(window.sumOf { (it - average) * (it - average) } / period)
    }
    val upper = middle.combine(width) { a, b -> a + b }
    val lower = middle.combine(width) { a, b -> a - b }
    return IndicatorValues(listOf(middle, upper, lower))
}

private fun macd(prices: List<Double>, fastPeriod: Int, slowPeriod: Int, signalPeriod: Int): IndicatorValues {
    val fast = exponentialAverage(prices, fastPeriod)
    val line = fast.combine(exponentialAverage(prices, slowPeriod)) { a, b -> a - b }
    val signal = exponentialAverage(line, signalPeriod)
    return IndicatorValues(listOf(line, signal), histogram = line.combine(signal) { a, b -> a - b })
}

internal fun List<Double?>.combine(other: List<Double?>, operation: (Double, Double) -> Double): List<Double?> =
    zip(other) { a, b -> if (a == null || b == null) null else operation(a, b) }

/** Höchstes Hoch und tiefstes Tief der [period] Kerzen davor. So ist ein Ausbruch über das Band hinaus sichtbar. */
private fun donchianChannel(candles: List<Candle>, period: Int): IndicatorValues {
    fun band(extreme: (List<Candle>) -> Double) = candles.indices.map { index ->
        if (index < period) null else extreme(candles.subList(index - period, index))
    }
    return IndicatorValues(listOf(band { all -> all.maxOf { it.high } }, band { all -> all.minOf { it.low } }))
}

/** Stop-and-Reverse nach Wilder: Der Punkt rückt mit jedem neuen Extrem schneller nach. */
internal fun parabolicSar(candles: List<Candle>, step: Double, maximum: Double): List<Double?> {
    if (candles.size < 2) return candles.map { null }
    var isRising = candles[1].close >= candles[0].close
    var extreme = if (isRising) candles[0].high else candles[0].low
    var sar = if (isRising) candles[0].low else candles[0].high
    var speed = step
    val result = mutableListOf<Double?>(null)
    for (index in 1 until candles.size) {
        val candle = candles[index]
        val recent = candles.subList(maxOf(0, index - 2), index)
        sar += speed * (extreme - sar)
        // Der Punkt darf nie in die beiden Kerzen davor hineinlaufen.
        sar = if (isRising) minOf(sar, recent.minOf { it.low }) else maxOf(sar, recent.maxOf { it.high })
        if (if (isRising) candle.low < sar else candle.high > sar) {
            sar = extreme
            isRising = !isRising
            extreme = if (isRising) candle.high else candle.low
            speed = step
        } else if (if (isRising) candle.high > extreme else candle.low < extreme) {
            extreme = if (isRising) candle.high else candle.low
            speed = minOf(speed + step, maximum)
        }
        result += sar
    }
    return result
}

/** ADX, +DI und -DI nach Wilder. */
private fun directionalMovement(candles: List<Candle>, period: Int): IndicatorValues {
    val moves = candles.zipWithNext { before, now ->
        val up = now.high - before.high
        val down = before.low - now.low
        Triple(
            if (up > down && up > 0) up else 0.0,
            if (down > up && down > 0) down else 0.0,
            maxOf(now.high - now.low, abs(now.high - before.close), abs(now.low - before.close)),
        )
    }
    val range = smoothed(moves.map { it.third }, period)
    fun share(values: List<Double>) =
        smoothed(values, period).combine(range) { move, all -> if (all == 0.0) 0.0 else 100 * move / all }
    val plus = share(moves.map { it.first })
    val minus = share(moves.map { it.second })
    val distance = plus.combine(minus) { a, b -> if (a + b == 0.0) 0.0 else 100 * abs(a - b) / (a + b) }
    val known = distance.filterNotNull()
    val average = List(distance.size - known.size) { null } + smoothed(known, period)
    // Die erste Kerze hat keine Vorgängerin.
    return IndicatorValues(listOf(average, plus, minus).map { listOf<Double?>(null).take(candles.size) + it })
}

/** Wilders Glättung: zuerst der einfache Durchschnitt, danach zählt jeder neue Wert einen Teil von [period]. */
internal fun smoothed(values: List<Double>, period: Int): List<Double?> {
    if (values.size < period) return values.map { null }
    var current = values.take(period).average()
    return List(period - 1) { null } + current + values.drop(period).map {
        current = (current * (period - 1) + it) / period
        current
    }
}

/** Abstand des mittleren Kurses vom Durchschnitt, geteilt durch die übliche Abweichung. */
private fun commodityChannel(candles: List<Candle>, period: Int): List<Double?> {
    val typical = candles.map { (it.high + it.low + it.close) / 3 }
    return movingAverage(typical, period).mapIndexed { index, average ->
        if (average == null) return@mapIndexed null
        val deviation = typical.subList(index - period + 1, index + 1).sumOf { abs(it - average) } / period
        if (deviation == 0.0) 0.0 else (typical[index] - average) / (CCI_FACTOR * deviation)
    }
}

/** Veränderung gegenüber dem Kurs vor [period] Kerzen in Prozent. */
private fun rateOfChange(prices: List<Double>, period: Int): List<Double?> = prices.mapIndexed { index, price ->
    if (index < period) null else 100 * (price / prices[index - period] - 1)
}

/** Volumen steigender Kerzen zählt dazu, das fallender Kerzen weg. */
private fun onBalanceVolume(candles: List<Candle>): List<Double?> {
    var sum = 0.0
    return candles.mapIndexed { index, candle ->
        val before = candles.getOrNull(index - 1)?.close ?: candle.close
        if (candle.close > before) sum += candle.volume else if (candle.close < before) sum -= candle.volume
        sum
    }
}
