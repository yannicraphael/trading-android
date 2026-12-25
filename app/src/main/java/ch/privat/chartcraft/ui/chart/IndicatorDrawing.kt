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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.IndicatorSettings
import ch.privat.chartcraft.domain.IndicatorValues
import ch.privat.chartcraft.domain.LineDash
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.PriceSource
import ch.privat.chartcraft.domain.fields
import ch.privat.chartcraft.domain.hasSource
import ch.privat.chartcraft.domain.isLevel
import ch.privat.chartcraft.domain.value
import ch.privat.chartcraft.ui.theme.TradingColors
import kotlin.math.abs

private const val HISTOGRAM_ALPHA = 0.55f
private const val PANE_PADDING = 0.1

/** Name ohne Zahlen. */
private val Indicator.shortName: String
    get() = when (this) {
        Indicator.SMA_10, Indicator.SMA_20, Indicator.SMA_50, Indicator.SMA_200 -> "SMA"
        Indicator.EMA_50, Indicator.EMA_200 -> "EMA"
        Indicator.BOLLINGER -> "Bollinger"
        Indicator.RSI -> "RSI"
        Indicator.STOCHASTIC -> "Stochastik"
        Indicator.MACD -> "MACD"
        Indicator.DONCHIAN -> "Donchian"
        Indicator.PARABOLIC_SAR -> "SAR"
        Indicator.ADX -> "ADX"
        Indicator.CCI -> "CCI"
        Indicator.MOMENTUM -> "ROC"
        Indicator.ON_BALANCE_VOLUME -> "OBV"
        Indicator.ATR -> "ATR"
        Indicator.KELTNER -> "Keltner"
        Indicator.SUPERTREND -> "SuperTrend"
        Indicator.KEY_LEVELS -> "Vortag und Vorwoche"
        Indicator.VOLUME_PROFILE -> "Volumenprofil"
        Indicator.VECTOR_CANDLES -> "Vektorkerzen"
    }

/** Name mit den eingestellten Zahlen, wie er im Chart steht: `MACD 12, 26, 9`. */
internal fun Indicator.label(settings: IndicatorSettings = IndicatorSettings()): String {
    val numbers = fields.keys.filterNot { it.isLevel }.joinToString(", ") { NumberFormat.plain(value(it, settings)) }
    val source = settings.source.takeIf { hasSource && it != PriceSource.CLOSE }?.shortName
    return listOfNotNull(shortName, numbers.ifEmpty { null }, source).joinToString(" ")
}

/** Nummer der Farbe in `TradingColors.lines`. Kurze Durchschnitte sind durchgezogen, lange gestrichelt. */
internal val Indicator.lineColor: Int
    get() = when (this) {
        Indicator.SMA_10, Indicator.EMA_50, Indicator.EMA_200, Indicator.RSI, Indicator.ADX, Indicator.ON_BALANCE_VOLUME,
        Indicator.KEY_LEVELS, Indicator.VECTOR_CANDLES,
        -> 0
        Indicator.SMA_20, Indicator.SMA_50, Indicator.SMA_200, Indicator.STOCHASTIC, Indicator.CCI,
        Indicator.VOLUME_PROFILE, Indicator.KELTNER,
        -> 1
        Indicator.BOLLINGER, Indicator.MOMENTUM, Indicator.DONCHIAN, Indicator.ATR -> 2
        Indicator.MACD, Indicator.PARABOLIC_SAR, Indicator.SUPERTREND -> 3
    }

/** Selbst gewählte Farbe oder jene der App. */
internal fun Indicator.color(settings: IndicatorSettings, trading: TradingColors): Color =
    settings.color?.let { trading.drawingColors[it.ordinal] } ?: trading.lines[lineColor]

/** Strichdicke ohne eigene Wahl, in dp. */
internal const val DEFAULT_WIDTH = 2

internal val IndicatorSettings.lineWidth: Dp get() = (width ?: DEFAULT_WIDTH).dp

internal val Indicator.isDashed: Boolean
    get() = this == Indicator.SMA_20 || this == Indicator.EMA_200 || this == Indicator.SMA_200 ||
        this == Indicator.KEY_LEVELS

/** Waagrechte Hilfslinien, meistens die Grenzen zwischen normal und übertrieben. */
private fun Indicator.levels(settings: IndicatorSettings): List<Double> {
    val own = fields.keys.filter { it.isLevel }.map { value(it, settings) }
    return when (this) {
        Indicator.RSI, Indicator.STOCHASTIC, Indicator.ADX -> own
        Indicator.CCI -> own + 0.0
        // Beim OBV zählt nur der Verlauf, seine Höhe hängt vom Start ab.
        Indicator.ON_BALANCE_VOLUME, Indicator.ATR -> emptyList()
        else -> listOf(0.0)
    }
}

private val Indicator.hasFixedScale: Boolean get() = this == Indicator.RSI || this == Indicator.STOCHASTIC

/** Linien im Kursfeld. Die Mitte ist durchgezogen, Bänder und der längere Durchschnitt sind gestrichelt. */
internal fun DrawScope.drawOverlay(
    indicator: Indicator,
    values: IndicatorValues,
    settings: IndicatorSettings,
    visible: IntRange,
    x: (Int) -> Float,
    y: (Double) -> Float,
    style: ChartStyle,
) {
    val color = indicator.color(settings, style.trading)
    if (indicator == Indicator.PARABOLIC_SAR) {
        val radius = settings.lineWidth.toPx()
        visible.forEach { index ->
            values.lines.first().getOrNull(index)?.let { drawCircle(color, radius, Offset(x(index), y(it))) }
        }
        return
    }
    // Die Seite des Kurses zeigt den Trend auch ohne Farbe.
    val trend = listOf(style.trading.bullish, style.trading.bearish)
        .takeIf { indicator == Indicator.SUPERTREND && settings.color == null }
    values.lines.forEachIndexed { index, line ->
        val isBand = index > 0 && (indicator == Indicator.BOLLINGER || indicator == Indicator.KELTNER)
        val dash = settings.dash ?: if (indicator.isDashed) LineDash.DASHED else LineDash.SOLID
        drawSeries(
            values = line,
            visible = visible,
            x = x,
            y = y,
            color = trend?.get(index) ?: color,
            settings = settings,
            dash = if (isBand && dash == LineDash.SOLID) LineDash.DASHED else dash,
        )
    }
}

/** Eigenes Feld unter dem Kurs mit Grenzlinien, Linien und Balken. */
internal fun DrawScope.drawPane(
    indicator: Indicator,
    values: IndicatorValues,
    settings: IndicatorSettings,
    visible: IntRange,
    area: Rect,
    candleWidth: Float,
    x: (Int) -> Float,
    style: ChartStyle,
    measurer: TextMeasurer,
) {
    val levels = indicator.levels(settings)
    val (low, high) = paneRange(indicator, values, visible, settings)
    val y = { value: Double -> area.bottom - ((value - low) / (high - low)).toFloat() * area.height }
    drawLine(style.colors.outline, area.topLeft, Offset(size.width, area.top), 1.dp.toPx())
    val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
    levels.forEach { level ->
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
        val color = indicator.color(settings, style.trading)
        drawSeries(values.lines.first(), visible, x, y, color, settings, settings.dash ?: LineDash.SOLID)
        // Beim ADX zeigen die beiden Nebenlinien Käufer und Verkäufer.
        val sides = listOf(style.trading.bullish, style.trading.bearish).takeIf { indicator == Indicator.ADX }
        values.lines.drop(1).forEachIndexed { index, line ->
            drawSeries(line, visible, x, y, sides?.get(index) ?: style.colors.onSurfaceVariant, settings, LineDash.DASHED)
        }
    }
    levels.forEach { level ->
        val color = style.colors.onSurfaceVariant
        drawLabel(level.toInt().toString(), size.width, y(level), color, style, measurer, 1f)
    }
    // Die ATR ist ein Betrag in Dollar. Ohne Zahl liesse sie sich nicht mit einem Abstand vergleichen.
    if (indicator == Indicator.ATR) {
        visible.reversed().firstNotNullOfOrNull { values.lines.first().getOrNull(it) }?.let {
            val color = indicator.color(settings, style.trading)
            drawLabel(NumberFormat.axisPrice(it), size.width, y(it), color, style, measurer, 1f)
        }
    }
}

/** RSI und Stochastik laufen immer von 0 bis 100. Alle anderen nutzen die Höhe aus und zeigen ihre Hilfslinien. */
internal fun paneRange(
    indicator: Indicator,
    values: IndicatorValues,
    visible: IntRange,
    settings: IndicatorSettings = IndicatorSettings(),
): Pair<Double, Double> {
    if (indicator.hasFixedScale) return 0.0 to 100.0
    val shown = (values.lines + listOf(values.histogram)).flatMap { series -> visible.mapNotNull { series.getOrNull(it) } }
    val all = shown + indicator.levels(settings)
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
    settings: IndicatorSettings,
    dash: LineDash,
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
    val width = settings.lineWidth.toPx()
    drawPath(path, color, style = Stroke(width, pathEffect = pathEffect(dash, width)))
}

internal fun DrawScope.pathEffect(dash: LineDash, width: Float): PathEffect? = when (dash) {
    LineDash.SOLID -> null
    LineDash.DASHED -> PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx()))
    LineDash.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(width, width * 2))
}
