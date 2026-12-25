package ch.privat.chartcraft.ui.chart

import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.fibLevels
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow

private const val PADDING = 0.06

/** Mehr Rand, damit die Beschriftung über oder unter der äussersten Kerze Platz hat. */
private const val PADDING_WITH_MARKS = 0.15

/** Fibonacci-Niveaus dürfen den Ausschnitt höchstens um diesen Anteil vergrössern, sonst wird der Kurs zu klein. */
private const val MAX_FIB_STRETCH = 0.35

/** Weiter entfernte Marken liegen ausserhalb des Ausschnitts. */
private const val MAX_LINE_STRETCH = 0.6

/** Ab diesem Verhältnis von Hoch zu Tief zeigt die logarithmische Achse Zehnerpotenzen. */
private const val DECADES_FROM = 500

/** [logarithmic] setzt gleiche Prozente auf gleiche Abstände, dafür muss [low] über 0 liegen. */
data class PriceRange(val low: Double, val high: Double, val logarithmic: Boolean = false) {
    val size: Double get() = high - low

    /** Streckt oder staucht um die Mitte. */
    fun scaledBy(factor: Double): PriceRange {
        val middle = (low + high) / 2
        return copy(low = middle - size * factor / 2, high = middle + size * factor / 2)
    }

    fun movedBy(distance: Double) = copy(low = low + distance, high = high + distance)

    /** Lage von [price] als Anteil der Höhe, 0 ist oben. */
    fun fractionOf(price: Double): Double =
        if (logarithmic) ln(high / price) / ln(high / low) else (high - price) / size

    fun priceAt(fraction: Double): Double =
        if (logarithmic) high * (low / high).pow(fraction) else high - fraction * size
}

/** Preisbereich der sichtbaren Kerzen und Zeichnungen mit etwas Rand. */
internal fun priceRange(
    visible: List<Candle>,
    drawings: List<Drawing>,
    lines: List<PriceLine> = emptyList(),
    isWorkspace: Boolean = false,
    logarithmic: Boolean = false,
): PriceRange {
    if (isWorkspace) return workspaceRange(visible, lines)
    val anchors = drawings.flatMap { it.anchorPrices() } + lines.map { it.price }
    val low = (visible.map { it.low } + anchors).minOrNull() ?: 0.0
    val high = (visible.map { it.high } + anchors).maxOrNull() ?: 1.0
    val stretch = (high - low) * MAX_FIB_STRETCH
    val levels = drawings.flatMap { it.fibLevels() }.map { it.price }.filter { it in low - stretch..high + stretch }
    val bottom = minOf(low, levels.minOrNull() ?: low)
    val top = maxOf(high, levels.maxOrNull() ?: high)
    // Bewegt sich der Kurs gar nicht, braucht der Chart trotzdem eine Höhe.
    val share = if (drawings.any { it is Drawing.Mark }) PADDING_WITH_MARKS else PADDING
    if (logarithmic && bottom > 0 && top > bottom) {
        val factor = (top / bottom).pow(share)
        return PriceRange(bottom / factor, top * factor, logarithmic = true)
    }
    val padding = if (top > bottom) (top - bottom) * share else 1.0
    return PriceRange(bottom - padding, top + padding)
}

/** Zeichnungen verändern den Massstab nie. Marken zählen nur, solange der Kurs dabei gut lesbar bleibt. */
private fun workspaceRange(visible: List<Candle>, lines: List<PriceLine>): PriceRange {
    val low = visible.minOfOrNull { it.low } ?: 0.0
    val high = visible.maxOfOrNull { it.high } ?: 1.0
    val stretch = (high - low) * MAX_LINE_STRETCH
    val near = lines.map { it.price }.filter { it in low - stretch..high + stretch }
    val bottom = minOf(low, near.minOrNull() ?: low)
    val top = maxOf(high, near.maxOrNull() ?: high)
    val padding = if (top > bottom) (top - bottom) * PADDING else 1.0
    return PriceRange(bottom - padding, top + padding)
}

private fun Drawing.anchorPrices(): List<Double> = when (this) {
    is Drawing.TrendLine -> listOf(a.price, b.price)
    is Drawing.HorizontalLine -> listOf(price)
    is Drawing.Ray -> listOf(a.price, b.price)
    is Drawing.Rectangle -> listOf(a.price, b.price)
    is Drawing.Channel -> listOf(a.price, b.price, c.price)
    is Drawing.Measure -> listOf(a.price, b.price)
    is Drawing.FibRetracement -> listOf(start.price, end.price)
    is Drawing.FibExtension -> listOf(start.price, end.price)
    is Drawing.FibProjection -> listOf(a.price, b.price, c.price)
    is Drawing.FibExpansion -> listOf(start.price, end.price)
    is Drawing.Plan -> listOf(entry.price, stop.price, target.price)
    is Drawing.Zone -> listOf(low, high)
    is Drawing.Mark -> listOf(at.price)
}

/** Runde Werte für die Preisachse, höchstens etwa [count]. */
internal fun axisSteps(range: PriceRange, count: Int): List<Double> {
    if (range.logarithmic && range.high / range.low > DECADES_FROM) {
        // Über mehrere Zehnerpotenzen lägen gleiche Beträge oben alle aufeinander.
        val powers = ceil(log10(range.low)).toInt()..floor(log10(range.high)).toInt()
        return powers.map { 10.0.pow(it) }
    }
    val raw = range.size / count
    val magnitude = 10.0.pow(floor(log10(raw)))
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).first { it * magnitude >= raw } * magnitude
    val first = ceil(range.low / step).toLong()
    val last = floor(range.high / step).toLong()
    return (first..last).map { it * step }
}
