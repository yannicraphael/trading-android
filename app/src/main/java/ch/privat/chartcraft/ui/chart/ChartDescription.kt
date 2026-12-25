package ch.privat.chartcraft.ui.chart

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.averageTrueRange
import kotlin.math.abs

/** Eine Wende zählt erst, wenn sich der Kurs um so viele mittlere Kerzen zurückbewegt. */
private const val TURN_IN_RANGES = 2.5

private const val MAX_DESCRIBED = 80

/** Kurse, an denen der Verlauf dreht, samt erstem und letztem Schluss. Kleine Schwankungen fehlen. */
internal fun turningPoints(candles: List<Candle>): List<Double> {
    if (candles.isEmpty()) return emptyList()
    val threshold = averageTrueRange(candles) * TURN_IN_RANGES
    val result = mutableListOf(candles.first().close)
    var extreme = candles.first().close
    var direction = 0
    candles.forEach { candle ->
        val close = candle.close
        when {
            direction == 0 && abs(close - extreme) >= threshold -> {
                direction = if (close > extreme) 1 else -1
                extreme = close
            }
            direction != 0 && (close - extreme) * direction > 0 -> extreme = close
            direction != 0 && (extreme - close) * direction >= threshold -> {
                result += extreme
                direction = -direction
                extreme = close
            }
        }
    }
    if (direction != 0 && extreme != candles.last().close) result += extreme
    return result + candles.last().close
}

/** Beschreibt der Vorlesefunktion den Verlauf, ohne ein Muster zu nennen. */
@Composable
fun chartDescription(data: ChartData): String {
    val candles = data.candles
    // Im Arbeits-Chart liegen über tausend Kerzen. Vorgelesen wird nur der jüngste Teil.
    val described = if (data.isWorkspace) candles.takeLast(MAX_DESCRIBED) else candles
    val points = turningPoints(described)
    if (points.isEmpty()) return stringResource(R.string.chart_empty)
    val moves = points.zipWithNext().map { (from, to) ->
        stringResource(if (to >= from) R.string.chart_rises else R.string.chart_falls, NumberFormat.price(to))
    }
    val indicators = data.indicatorValues.mapNotNull { (indicator, values) ->
        // Der SuperTrend hat nur auf einer Seite einen Wert, andere Werkzeuge zeichnen gar keine Linie.
        val latest = values.lines.firstNotNullOfOrNull { it.lastOrNull() } ?: return@mapNotNull null
        stringResource(R.string.chart_indicator, indicator.label(data.settingsOf(indicator)), NumberFormat.price(latest))
    }
    val studies = data.study?.lines.orEmpty().mapNotNull { line ->
        val latest = line.values.lastOrNull() ?: return@mapNotNull null
        stringResource(R.string.chart_indicator, line.name, NumberFormat.price(latest))
    }
    val levels = if (Indicator.KEY_LEVELS in data.indicators) data.keyLevels.named() else emptyList()
    val marks = levels.map { (name, price) ->
        stringResource(R.string.chart_indicator, name, NumberFormat.price(price))
    }
    return stringResource(R.string.chart_description, described.size, NumberFormat.price(points.first())) +
        moves.joinToString(", ") + "." + (indicators + studies + marks).joinToString("")
}
