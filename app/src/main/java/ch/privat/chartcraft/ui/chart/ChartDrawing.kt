package ch.privat.chartcraft.ui.chart

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.FibLevel
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.fibLevels
import ch.privat.chartcraft.ui.theme.TradingColors
import kotlin.math.abs
import kotlin.math.ceil

private const val VOLUME_SHARE = 0.18f
/** Ein Indikator mit eigenem Feld ersetzt das Volumen und braucht mehr Höhe. */
private const val PANE_SHARE = 0.32f
private const val BODY_SHARE = 0.68f
private const val GRID_LINES = 5
private const val ZONE_ALPHA = 0.18f
private const val VOLUME_ALPHA = 0.55f
/** Reihenfolge, in der die Niveaus ihre Beschriftung bekommen. */
private val IMPORTANT_RATIOS = listOf(0.618, 0.382, 0.5, 1.0, 1.618)

/** Rechts von den Fibonacci-Beschriftungen am linken Rand. */
private const val LINE_LABEL_AT = 0.25f

internal class ChartStyle(val colors: ColorScheme, val trading: TradingColors, val label: TextStyle)

/** Rechnet Kerzennummer und Preis in Bildpunkte um. */
internal class Plot(val area: Rect, val viewport: ChartViewport, val range: PriceRange, val shown: IntRange) {
    val candleWidth = area.width / viewport.visibleCount

    /** Mitte der Kerze [index]. */
    fun x(index: Number): Float = area.left + (index.toFloat() - viewport.firstIndex + 0.5f) * candleWidth

    fun y(price: Double): Float = area.top + ((range.high - price) / range.size).toFloat() * area.height

    fun price(y: Float): Double = range.high - (y - area.top) / area.height * range.size

    fun point(anchor: Anchor) = Offset(x(anchor.index), y(anchor.price))

    /** Kerze und Preis an der waagrechten Lage [fraction] und der Höhe [y] in Bildpunkten. */
    fun anchorAt(fraction: Float, y: Float) =
        Anchor(viewport.indexAt(fraction), price(y.coerceIn(area.top, area.bottom)))
}

/** Zeichnen und Antippen rechnen mit demselben Feld, sonst läge ein Punkt neben dem Finger. */
internal fun Density.chartPlot(data: ChartData, viewport: ChartViewport, size: Size, axisWidth: Float): Plot {
    val first = viewport.firstIndex.toInt().coerceIn(0, data.candles.lastIndex)
    val last = ceil(viewport.lastIndex).toInt().coerceIn(first + 1, data.candles.size)
    val area = Rect(0f, 0f, size.width - axisWidth, size.height - lowerAreaHeight(data, size) - 4.dp.toPx())
    val range = priceRange(data.candles.subList(first, last), data.drawings, data.lines)
    return Plot(area, viewport, range, first until last)
}

private fun lowerAreaHeight(data: ChartData, size: Size): Float =
    size.height * if (data.indicators.none { it.ownPane }) VOLUME_SHARE else PANE_SHARE

/**
 * Gezeichnet wird nur der sichtbare Ausschnitt. Rechts bleibt [axisWidth] für die Preise frei.
 * [crosshair] ist die Lage im Chart als Anteil von 0 bis 1.
 */
internal fun DrawScope.drawChart(
    data: ChartData,
    viewport: ChartViewport,
    crosshair: Offset?,
    axisWidth: Float,
    style: ChartStyle,
    measurer: TextMeasurer,
) {
    if (data.candles.isEmpty()) return
    val plot = chartPlot(data, viewport, size, axisWidth)
    val area = plot.area
    val shown = plot.shown
    val first = shown.first
    val visible = data.candles.slice(shown)
    val pane = data.indicators.firstOrNull { it.ownPane }
    val lowerHeight = lowerAreaHeight(data, size)

    drawGrid(plot, style)
    clipRect(right = area.right) {
        if (pane == null) drawVolume(visible, first, plot, lowerHeight, style)
        data.drawings.filterIsInstance<Drawing.Zone>().forEach { drawZone(it, plot, style) }
        visible.forEachIndexed { offset, candle -> drawCandle(candle, first + offset, plot, style) }
    }
    clipRect(right = area.right, bottom = area.bottom) {
        data.indicators.filterNot { it.ownPane }.forEach { indicator ->
            drawOverlay(indicator, data.indicatorValues.getValue(indicator), shown, plot::x, plot::y, style)
        }
        data.drawings.forEach { drawDrawing(it, plot, style, measurer) }
        drawFibLevels(data.drawings, plot, style, measurer)
        data.lines.forEach { drawPriceLine(it, plot, style, measurer) }
    }
    drawAxisLabels(plot, style, measurer)
    if (pane != null) {
        val paneArea = Rect(0f, size.height - lowerHeight, area.right, size.height)
        val values = data.indicatorValues.getValue(pane)
        drawPane(pane, values, shown, paneArea, plot.candleWidth, plot::x, style, measurer)
    }
    if (crosshair != null) drawCrosshair(crosshair, plot, style, measurer)
}

private fun DrawScope.drawGrid(plot: Plot, style: ChartStyle) {
    axisSteps(plot.range, GRID_LINES).forEach { price ->
        val y = plot.y(price)
        drawLine(style.trading.chartGrid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
    }
}

private fun DrawScope.drawAxisLabels(plot: Plot, style: ChartStyle, measurer: TextMeasurer) {
    axisSteps(plot.range, GRID_LINES).forEach { price ->
        val color = style.colors.onSurfaceVariant
        drawLabel(NumberFormat.price(price), size.width, plot.y(price), color, style, measurer, 1f)
    }
}

/** Steigend ist hohl, fallend gefüllt. So bleibt die Richtung auch ohne Farbe erkennbar. */
private fun DrawScope.drawCandle(candle: Candle, index: Int, plot: Plot, style: ChartStyle) {
    val color = if (candle.isRising) style.trading.bullish else style.trading.bearish
    val x = plot.x(index)
    val stroke = 1.5.dp.toPx().coerceAtMost(plot.candleWidth / 3)
    val top = plot.y(maxOf(candle.open, candle.close))
    val bottom = maxOf(plot.y(minOf(candle.open, candle.close)), top + stroke)
    drawLine(color, Offset(x, plot.y(candle.high)), Offset(x, top), stroke)
    drawLine(color, Offset(x, bottom), Offset(x, plot.y(candle.low)), stroke)

    val width = plot.candleWidth * BODY_SHARE
    if (candle.isRising) {
        // Der Strich liegt auf dem Rand, darum rückt das Rechteck um die halbe Strichbreite ein.
        drawRect(
            color = color,
            topLeft = Offset(x - width / 2 + stroke / 2, top + stroke / 2),
            size = Size((width - stroke).coerceAtLeast(0f), (bottom - top - stroke).coerceAtLeast(0f)),
            style = Stroke(stroke),
        )
    } else {
        drawRect(color, Offset(x - width / 2, top), Size(width, bottom - top))
    }
}

private fun DrawScope.drawVolume(visible: List<Candle>, first: Int, plot: Plot, maxHeight: Float, style: ChartStyle) {
    val max = visible.maxOf { it.volume }.coerceAtLeast(1)
    val width = plot.candleWidth * BODY_SHARE
    visible.forEachIndexed { offset, candle ->
        val height = maxHeight * candle.volume / max
        drawRect(
            color = style.colors.outline.copy(alpha = VOLUME_ALPHA),
            topLeft = Offset(plot.x(first + offset) - width / 2, size.height - height),
            size = Size(width, height),
        )
    }
}

private fun DrawScope.drawZone(zone: Drawing.Zone, plot: Plot, style: ChartStyle) {
    val top = plot.y(zone.high)
    // Auch eine sehr schmale Zone bleibt sichtbar.
    val height = (plot.y(zone.low) - top).coerceAtLeast(3.dp.toPx())
    drawRect(style.trading.fibonacci.copy(alpha = ZONE_ALPHA), Offset(0f, top), Size(size.width, height))
    val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
    listOf(top, top + height).forEach { y ->
        drawLine(style.trading.fibonacci, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = dash)
    }
}

private fun DrawScope.drawDrawing(drawing: Drawing, plot: Plot, style: ChartStyle, measurer: TextMeasurer) {
    val line = 2.dp.toPx()
    val color = style.colors.primary
    when (drawing) {
        is Drawing.TrendLine -> drawLine(color, plot.point(drawing.a), plot.point(drawing.b), line)
        is Drawing.HorizontalLine -> {
            val y = plot.y(drawing.price)
            drawLine(color, Offset(0f, y), Offset(size.width, y), line)
        }
        is Drawing.FibRetracement -> drawSwing(listOf(drawing.start, drawing.end), plot, style)
        is Drawing.FibExtension -> drawSwing(listOf(drawing.start, drawing.end), plot, style)
        is Drawing.FibExpansion -> drawSwing(listOf(drawing.start, drawing.end), plot, style)
        is Drawing.FibProjection -> drawSwing(listOf(drawing.a, drawing.b, drawing.c), plot, style)
        is Drawing.Zone -> {
            val middle = (plot.y(drawing.low) + plot.y(drawing.high)) / 2
            drawLabel(drawing.label, 0f, middle, style.trading.fibonacci, style, measurer, 0f)
        }
        is Drawing.Mark -> {
            val point = plot.point(drawing.at)
            val gap = 12.dp.toPx()
            val y = (if (drawing.above) point.y - gap else point.y + gap).coerceIn(gap, plot.area.bottom - gap)
            drawLabel(drawing.label, point.x, y, color, style, measurer, 0.5f)
        }
    }
}

/** Der Text auf der Linie macht SL und TP auch ohne Farbe unterscheidbar. */
private fun DrawScope.drawPriceLine(line: PriceLine, plot: Plot, style: ChartStyle, measurer: TextMeasurer) {
    val (color, name) = when (line.kind) {
        PriceLineKind.ENTRY -> style.colors.onSurface to "Einstieg"
        PriceLineKind.STOP_LOSS -> style.trading.bearish to "SL"
        PriceLineKind.TAKE_PROFIT -> style.trading.bullish to "TP"
    }
    val y = plot.y(line.price)
    val dash = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 4.dp.toPx()))
    drawLine(color, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = dash)
    val text = "$name\u00A0${NumberFormat.price(line.price)}"
    drawLabel(text, plot.area.width * LINE_LABEL_AT, y, color, style, measurer, 0f)
}

/** Gestrichelte Verbindung der gemessenen Punkte. */
private fun DrawScope.drawSwing(points: List<Anchor>, plot: Plot, style: ChartStyle) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
    points.zipWithNext().forEach { (a, b) ->
        drawLine(style.trading.fibonacci, plot.point(a), plot.point(b), 1.5.dp.toPx(), pathEffect = dash)
    }
}

/** Alle Linien, aber nur so viele Beschriftungen, wie ohne Überdecken Platz haben. */
private fun DrawScope.drawFibLevels(drawings: List<Drawing>, plot: Plot, style: ChartStyle, measurer: TextMeasurer) {
    val levels = drawings.flatMap { it.fibLevels() }.filter { it.price in plot.range.low..plot.range.high }
    levels.forEach { level ->
        val y = plot.y(level.price)
        drawLine(style.trading.fibonacci, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
    }
    val height = measurer.measure(NumberFormat.fibLevel(0.0), style.label).size.height.toFloat()
    readableLevels(levels, height) { plot.y(it.price) }.forEach { level ->
        val color = style.trading.fibonacci
        drawLabel(NumberFormat.fibLevel(level.ratio), 0f, plot.y(level.price), color, style, measurer, 0f)
    }
}

/** Bei wenig Platz haben die meistbeachteten Niveaus Vorrang. */
internal fun readableLevels(levels: List<FibLevel>, minDistance: Float, y: (FibLevel) -> Float): List<FibLevel> {
    val result = mutableListOf<FibLevel>()
    levels.sortedBy { level -> IMPORTANT_RATIOS.indexOf(level.ratio).let { if (it < 0) IMPORTANT_RATIOS.size else it } }
        .forEach { level -> if (result.none { abs(y(it) - y(level)) < minDistance }) result += level }
    return result
}

private fun DrawScope.drawCrosshair(at: Offset, plot: Plot, style: ChartStyle, measurer: TextMeasurer) {
    val x = plot.x(plot.viewport.indexAt(at.x))
    val y = (at.y * size.height).coerceIn(plot.area.top, plot.area.bottom)
    val color = style.colors.onSurface
    drawLine(color, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
    drawLine(color, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
    drawLabel(NumberFormat.price(plot.price(y)), size.width, y, color, style, measurer, 1f)
}

/**
 * Text mit Hintergrund, senkrecht um [y] zentriert. [align] ist der Anteil der Textbreite links von [x]:
 * 0 beginnt bei x, 1 endet dort.
 */
internal fun DrawScope.drawLabel(
    text: String,
    x: Float,
    y: Float,
    color: Color,
    style: ChartStyle,
    measurer: TextMeasurer,
    align: Float,
) {
    val layout = measurer.measure(text, style.label)
    val padding = 3.dp.toPx()
    val width = layout.size.width + 2 * padding
    val left = (x - width * align).coerceIn(0f, (size.width - width).coerceAtLeast(0f))
    val top = (y - layout.size.height / 2f).coerceIn(0f, (size.height - layout.size.height).coerceAtLeast(0f))
    drawRect(
        color = style.colors.surface.copy(alpha = 0.85f),
        topLeft = Offset(left, top),
        size = Size(width, layout.size.height.toFloat()),
    )
    drawText(layout, color, Offset(left + padding, top))
}
