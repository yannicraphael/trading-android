package ch.privat.chartcraft.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlinx.serialization.Serializable

private const val BASE_VOLUME = 1_000.0

/** Abstand zu den Wendepunkten, damit nur die Wendekerze selbst das Hoch oder Tief erreicht. */
private const val EDGE_MARGIN = 0.02

/**
 * Bauplan eines künstlichen Charts. Der Kurs läuft von Punkt zu Punkt, Wendepunkte werden exakt erreicht.
 * Derselbe Bauplan ergibt immer dieselben Kerzen.
 */
@Serializable
data class ChartPath(
    val points: List<Anchor>,
    val seed: Int,
    /** Stärke der zufälligen Schwankung in Kurspunkten. */
    val noise: Double,
    /** Kerzen, die nur mit dem Docht bis zum Wendepunkt reichen. */
    val longWicks: List<Int> = emptyList(),
    /** Kerzen, die mit einer Kurslücke zur vorherigen eröffnen. */
    val gaps: List<Int> = emptyList(),
    val volumes: List<VolumePhase> = emptyList(),
    /** Kerzen mit fest vorgegebener Form, zum Beispiel ein Hammer. Sie ersetzen die berechneten. */
    val shapes: List<CandleShape> = emptyList(),
) {
    init {
        require(points.size >= 2 && points.first().index == 0) { "Der Chart braucht einen Start bei 0 und ein Ende" }
        require(points.zipWithNext().all { (a, b) -> a.index < b.index }) { "Punkte müssen nach Kerze sortiert sein" }
    }
}

@Serializable
data class CandleShape(val index: Int, val open: Double, val high: Double, val low: Double, val close: Double) {
    init {
        require(high >= maxOf(open, close) && low <= minOf(open, close)) { "Kerze $index: Hoch und Tief passen nicht" }
    }
}

/** Volumen der Kerzen [from] bis und mit [to] im Verhältnis zum Normalen. */
@Serializable
data class VolumePhase(val from: Int, val to: Int, val factor: Double)

fun ChartPath.candles(): List<Candle> {
    val random = StableRandom(seed)
    val result = mutableListOf<Candle>()
    var previousClose = points.first().price
    points.zipWithNext().forEachIndexed { segment, (from, to) ->
        val first = if (segment == 0) 0 else from.index + 1
        for (index in first..to.index) {
            val computed = candleAt(index, segment, from, to, previousClose, random)
            val shape = shapes.find { it.index == index }
            val candle = shape?.let { computed.copy(open = it.open, high = it.high, low = it.low, close = it.close) }
                ?: computed
            result += candle
            previousClose = candle.close
        }
    }
    return result
}

private fun ChartPath.candleAt(
    index: Int,
    segment: Int,
    from: Anchor,
    to: Anchor,
    previousClose: Double,
    random: StableRandom,
): Candle {
    val progress = (index - from.index).toDouble() / (to.index - from.index)
    val margin = EDGE_MARGIN * abs(to.price - from.price)
    val bottom = minOf(from.price, to.price) + margin
    val top = maxOf(from.price, to.price) - margin
    val direct = from.price + progress * (to.price - from.price)
    val turn = turnAt(index, segment)
    val towardsTurn = if (turn == 0) 0.0 else turn * noise * if (index in longWicks) 2.5 else 0.4

    val close = when {
        turn != 0 -> direct - towardsTurn
        progress == 1.0 -> direct
        else -> (direct + noise * sin(PI * progress) * random.between(-1.0, 1.0)).coerceIn(bottom, top)
    }
    val open = when (index) {
        0 -> close
        in gaps -> close - (close - previousClose) * 0.2
        else -> previousClose
    }
    val upperWick = random.between(0.1, 0.7) * noise
    val lowerWick = random.between(0.1, 0.7) * noise
    // Eröffnung und Schluss liegen immer innerhalb der Kerze, auch wenn der Rand sie sonst abschneiden würde.
    val bodyTop = maxOf(open, close)
    val bodyBottom = minOf(open, close)
    var high = maxOf(bodyTop, minOf(bodyTop + upperWick, top))
    var low = minOf(bodyBottom, maxOf(bodyBottom - lowerWick, bottom))
    if (turn > 0) high = direct
    if (turn < 0) low = direct
    if (index in gaps) {
        high = maxOf(bodyTop, if (close > previousClose) high else bodyTop)
        low = minOf(bodyBottom, if (close > previousClose) bodyBottom else low)
    }
    val factor = volumes.lastOrNull { index in it.from..it.to }?.factor ?: 1.0
    val volume = (BASE_VOLUME * factor * random.between(0.85, 1.15)).roundToLong()
    return Candle(open.rounded(), high.rounded(), low.rounded(), close.rounded(), volume)
}

/** 1 bei einem Hoch, −1 bei einem Tief, 0 dazwischen und am Ende des Charts. */
private fun ChartPath.turnAt(index: Int, segment: Int): Int {
    val position = when (index) {
        points[segment].index -> segment
        points[segment + 1].index -> segment + 1
        else -> return 0
    }
    val here = points[position].price
    val before = points.getOrNull(position - 1)?.price
    val after = points.getOrNull(position + 1)?.price ?: return 0
    return when {
        here > after && (before == null || here > before) -> 1
        here < after && (before == null || here < before) -> -1
        else -> 0
    }
}

private fun Double.rounded(): Double = (this * 100).roundToLong() / 100.0

/** Eigener Zufall mit fester Formel. Der Zufall von Kotlin dürfte sich mit einer neuen Version ändern. */
private class StableRandom(seed: Int) {
    private var state = seed.toLong() and MASK

    init {
        repeat(4) { next() }
    }

    fun between(from: Double, to: Double): Double = from + (to - from) * next() / (MASK + 1).toDouble()

    private fun next(): Long {
        state = (state * 1_103_515_245 + 12_345) and MASK
        return state shr 8 shl 8
    }

    private companion object {
        const val MASK = 0x7FFF_FFFFL
    }
}
