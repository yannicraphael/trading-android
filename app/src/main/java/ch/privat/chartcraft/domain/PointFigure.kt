package ch.privat.chartcraft.domain

import kotlin.math.ceil
import kotlin.math.floor

/** Säule im Point-&-Figure-Chart: steigend aus X, fallend aus O. Die Kästchen [low] bis [high] gehören dazu. */
data class FigureColumn(val isRising: Boolean, val low: Int, val high: Int)

/**
 * Verdichtet Schlusskurse zu Säulen. Ein Kästchen ist [box] hoch, eine neue Säule braucht [reversal] Kästchen Gegenbewegung.
 * Kästchen `n` steht für den Preis `n * box`.
 */
fun pointAndFigure(closes: List<Double>, box: Double, reversal: Int): List<FigureColumn> {
    require(box > 0 && reversal > 0)
    val columns = mutableListOf<FigureColumn>()
    if (closes.isEmpty()) return columns
    val start = floor(closes.first() / box).toInt()
    var current = FigureColumn(isRising = true, low = start, high = start)
    closes.drop(1).forEach { close ->
        val up = floor(close / box).toInt()
        val down = ceil(close / box).toInt()
        val isNew = columns.isEmpty() && current.low == current.high
        when {
            isNew && down < current.low -> current = FigureColumn(isRising = false, low = down, high = current.high)
            current.isRising && up > current.high -> current = current.copy(high = up)
            !current.isRising && down < current.low -> current = current.copy(low = down)
            current.isRising && down <= current.high - reversal -> {
                columns += current
                current = FigureColumn(isRising = false, low = down, high = current.high - 1)
            }
            !current.isRising && up >= current.low + reversal -> {
                columns += current
                current = FigureColumn(isRising = true, low = current.low + 1, high = up)
            }
        }
    }
    return columns + current
}
