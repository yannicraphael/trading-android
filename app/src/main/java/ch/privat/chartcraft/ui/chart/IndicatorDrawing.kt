package ch.privat.chartcraft.ui.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.IndicatorValues
import kotlin.math.abs

private const val HISTOGRAM_ALPHA = 0.55f
private const val PANE_PADDING = 0.1

/** Darüber gilt ein Trend als kräftig. */
private const val ADX_TREND = 25.0

/** Name des Indikators, wie er im Chart steht. */
internal val Indicator.label: String
    get() = when (this) {
        Indicator.SMA_10 -> "SMA 10"
        Indicator.SMA_20 -> "SMA 20"
        Indicator.EMA_50 -> "EMA 50"
        Indicator.EMA_200 -> "EMA 200"
        Indicator.SMA_50 -> "SMA 50"
        Indicator.SMA_200 -> "SMA 200"
        Indicator.BOLLINGER -> "Bollinger 20, 2"
        Indicator.RSI -> "RSI 14"
        Indicator.STOCHASTIC -> "Stochastik 14, 3, 3"
        Indicator.MACD -> "MACD 12, 26, 9"
        Indicator.DONCHIAN -> "Donchian 20"
        Indicator.PARABOLIC_SAR -> "SAR 0.02, 0.2"
        Indicator.ADX -> "ADX 14"
        Indicator.CCI -> "CCI 20"
        Indicator.MOMENTUM -> "ROC 10"
        Indicator.ON_BALANCE_VOLUME -> "OBV"
    }

/** Nummer der Farbe in `TradingColors.lines`. Kurze Durchschnitte sind durchgezogen, lange gestrichelt. */
internal val Indicator.lineColor: Int
    get() = when (this) {
        Indicator.SMA_10, Indicator.EMA_50, Indicator.EMA_200, Indicator.RSI, Indicator.ADX, Indicator.ON_BALANCE_VOLUME -> 0
        Indicator.SMA_20, Indicator.SMA_50, Indicator.SMA_200, Indicator.STOCHASTIC, Indicator.CCI -> 1
        Indicator.BOLLINGER, Indicator.MOMENTUM, Indicator.DONCHIAN -> 2
        Indicator.MACD, Indicator.PARABOLIC_SAR -> 3
    }

private val Indicator.isDashed: Boolean
    get() = this == Indicator.SMA_20 || this == Indicator.EMA_200 || this == Indicator.SMA_200

/** Waagrechte Hilfslinien, meistens die Grenzen zwischen normal und übertrieben. */
private val Indicator.levels: List<Double>
    get() = when (this) {
        Indicator.RSI -> listOf(30.0, 70.0)
        Indicator.STOCHASTIC -> listOf(20.0, 80.0)
        Indicator.ADX -> listOf(ADX_TREND)
        Indicator.CCI -> listOf(-100.0, 0.0, 100.0)
        // Beim OBV zählt nur der Verlauf, seine Höhe hängt vom Start ab.
        Indicator.ON_BALANCE_VOLUME -> emptyList()
        else -> listOf(0.0)
    }

private val Indicator.hasFixedScale: Boolean get() = this == Indicator.RSI || this == Indicator.STOCHASTIC

/** Linien im Kursfeld. Die Mitte ist durchgezogen, Bänder und der längere Durchschnitt sind gestrichelt. */
internal fun DrawScope.drawOverlay(
    indicator: Indicator,
    values: IndicatorValues,
    visible: IntRange,
    x: (Int) -> Float,
    y: (Double) -> Float,
    style: ChartStyle,
) {
    val color = style.trading.lines[indicator.lineColor]
    if (indicator == Indicator.PARABOLIC_SAR) {
        visible.forEach { index ->
            values.lines.first().getOrNull(index)?.let { drawCircle(color, 1.75.dp.toPx(), Offset(x(index), y(it))) }
        }
        return
    }
    values.lines.forEachIndexed { index, line ->
        drawSeries(line, visible, x, y, color, dashed = indicator.isDashed || index > 0 && indicator != Indicator.DONCHIAN)
    }
}

/** Eigenes Feld unter dem Kurs mit Grenzlinien, Linien und Balken. */
internal fun DrawScope.drawPane(
    indicator: Indicator,
    values: IndicatorValues,
    visible: IntRange,
    area: Rect,
    candleWidth: Float,
    x: (Int) -> Float,
    style: ChartStyle,
    measurer: TextMeasurer,
) {
    val (low, high) = paneRange(indicator, values, visible)
    val y = { value: Double -> area.bottom - ((value - low) / (high - low)).toFloat() * area.height }
    drawLine(style.colors.outline, area.topLeft, Offset(size.width, area.top), 1.dp.toPx())
    val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
    indicator.levels.forEach { level ->
        val height = y(level)
        drawLine(style.colors.outline, Offset(0f, height), Offset(area.right, height), 1.dp.toPx(), pathEffect = dash)
    }
    clipRect(area.left, area.top, area.right, area.bottom) {
        val width = candleWidth * 0.5f
        visible.forEach { index ->
            val value = values.histogram.getOrNull(index) ?: return@forEach
            val top = minOf(y(value), y(0.0))
            drawRect(
                color = style.colors.outline.copy(alpha = HISTOGRAM_ALPHA),
                topLeft = Offset(x(index) - width / 2, top),
                size = Size(width, abs(y(value) - y(0.0))),
            )
        }
        drawSeries(values.lines.first(), visible, x, y, style.trading.lines[indicator.lineColor], dashed = false)
        // Beim ADX zeigen die beiden Nebenlinien Käufer und Verkäufer.
        val sides = listOf(style.trading.bullish, style.trading.bearish).takeIf { indicator == Indicator.ADX }
        values.lines.drop(1).forEachIndexed { index, line ->
            drawSeries(line, visible, x, y, sides?.get(index) ?: style.colors.onSurfaceVariant, dashed = true)
        }
    }
    indicator.levels.forEach { level ->
        val color = style.colors.onSurfaceVariant
        drawLabel(level.toInt().toString(), size.width, y(level), color, style, measurer, 1f)
    }
}

/** RSI und Stochastik laufen immer von 0 bis 100. Alle anderen nutzen die Höhe aus und zeigen ihre Hilfslinien. */
internal fun paneRange(indicator: Indicator, values: IndicatorValues, visible: IntRange): Pair<Double, Double> {
    if (indicator.hasFixedScale) return 0.0 to 100.0
    val shown = (values.lines + listOf(values.histogram)).flatMap { series -> visible.mapNotNull { series.getOrNull(it) } }
    val all = shown + indicator.levels
    val low = all.minOrNull() ?: 0.0
    val high = all.maxOrNull() ?: 0.0
    val padding = if (high > low) (high - low) * PANE_PADDING else 1.0
    return low - padding to high + padding
}

private fun DrawScope.drawSeries(
    values: List<Double?>,
    visible: IntRange,
    x: (Int) -> Float,
    y: (Double) -> Float,
    color: Color,
    dashed: Boolean,
) {
    val path = Path()
    var drawing = false
    visible.forEach { index ->
        val value = values.getOrNull(index)
        when {
            value == null -> drawing = false
            drawing -> path.lineTo(x(index), y(value))
            else -> {
                path.moveTo(x(index), y(value))
                drawing = true
            }
        }
    }
    val effect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx())) else null
    drawPath(path, color, style = Stroke(1.75.dp.toPx(), pathEffect = effect))
}
