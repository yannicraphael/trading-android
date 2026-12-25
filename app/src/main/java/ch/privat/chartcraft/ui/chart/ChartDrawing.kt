package ch.privat.chartcraft.ui.chart

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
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
import ch.privat.chartcraft.domain.ChartForm
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.FibLevel
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.fibLevels
import ch.privat.chartcraft.ui.theme.TradingColors
import kotlin.math.abs
import kotlin.math.ceil

private const val VOLUME_SHARE = 0.18f
/** Ein Indikator mit eigenem Feld ersetzt das Volumen und braucht mehr Höhe. */
private const val PANE_SHARE = 0.28f
private const val TWO_PANES_SHARE = 0.42f
private val TimeAxisHeight = 18.dp
/** Kleinster Abstand zweier Zeiten auf der Achse. */
private val TimeLabelDistance = 72.dp
private const val BODY_SHARE = 0.68f
private const val GRID_LINES = 5
private const val ZONE_ALPHA = 0.18f
private const val VOLUME_PERCENTILE = 0.95f
private const val VOLUME_HEADROOM = 1.5f
private const val VOLUME_ALPHA = 0.55f
/** Reihenfolge, in der die Niveaus ihre Beschriftung bekommen. */
private val IMPORTANT_RATIOS = listOf(0.618, 0.382, 0.5, 1.0, 1.618)

/** Rechts von den Fibonacci-Beschriftungen am linken Rand. */
private const val LINE_LABEL_AT = 0.25f
private const val LINE_LABEL_STEP = 0.33f
private const val LINE_LABEL_COLUMNS = 2

internal class ChartStyle(val colors: ColorScheme, val trading: TradingColors, val label: TextStyle)

/** Rechnet Kerzennummer und Preis in Bildpunkte um. */
internal class Plot(val area: Rect, val viewport: ChartViewport, val range: PriceRange, val shown: IntRange) {
    val candleWidth = area.width / viewport.visibleCount

    /** Mitte der Kerze [index]. */
    fun x(index: Number): Float = area.left + (index.toFloat() - viewport.firstIndex + 0.5f) * candleWidth

    fun y(price: Double): Float = area.top + range.fractionOf(price).toFloat() * area.height

    fun price(y: Float): Double = range.priceAt(((y - area.top) / area.height).toDouble())

    fun point(anchor: Anchor) = Offset(x(anchor.index), y(anchor.price))

    /** Kerze und Preis an der waagrechten Lage [fraction] und der Höhe [y] in Bildpunkten. */
    fun anchorAt(fraction: Float, y: Float) =
        Anchor(viewport.indexAt(fraction), price(y.coerceIn(area.top, area.bottom)))
}

/** Zeichnen und Antippen rechnen mit demselben Feld, sonst läge ein Punkt neben dem Finger. */
internal fun Density.chartPlot(
    data: ChartData,
    viewport: ChartViewport,
    size: Size,
    axisWidth: Float,
    manualRange: PriceRange? = null,
): Plot {
    val first = viewport.firstIndex.toInt().coerceIn(0, data.candles.lastIndex)
    val last = ceil(viewport.lastIndex).toInt().coerceIn(first + 1, data.candles.size)
    val bottom = size.height - timeAxisHeight(data) - lowerAreaHeight(data, size) - 4.dp.toPx()
    val area = Rect(0f, 0f, size.width - axisWidth, bottom)
    val range = manualRange
        ?: priceRange(data.candles.subList(first, last), data.drawings, data.lines, data.isWorkspace, data.logarithmic)
    return Plot(area, viewport, range, first until last)
}

private fun Density.timeAxisHeight(data: ChartData): Float = if (data.axis == null) 0f else TimeAxisHeight.toPx()

/** Höhe aller Felder unter dem Kurs. Im Arbeits-Chart liegt das Volumen hinter den Kerzen. */
private fun lowerAreaHeight(data: ChartData, size: Size): Float = size.height * when (data.panes.size) {
    0 -> if (data.isWorkspace || !data.hasVolume) 0f else VOLUME_SHARE
    1 -> PANE_SHARE
    else -> TWO_PANES_SHARE
}

private val ChartData.panes get() = indicators.filter { it.ownPane }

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
    drawBase(data, plot, style, measurer)
    drawMarks(data, data.drawings, plot, style, measurer)
    if (crosshair != null) drawCrosshair(crosshair, data, plot, style, measurer)
}

/** Unterste Schicht: Raster, Kerzen, Volumen, Indikatoren und Achsen. */
internal fun DrawScope.drawBase(data: ChartData, plot: Plot, style: ChartStyle, measurer: TextMeasurer) {
    val area = plot.area
    val shown = plot.shown
    val first = shown.first
    val visible = data.candles.slice(shown)
    val panes = data.panes
    val lowerHeight = lowerAreaHeight(data, size)
    val bottom = size.height - timeAxisHeight(data)

    val times = data.axis?.labels(plot.viewport, plot.candleWidth, TimeLabelDistance.toPx()).orEmpty()
    drawGrid(plot, times, bottom, style)
    clipRect(right = area.right, bottom = if (panes.isEmpty()) bottom else area.bottom) {
        if (data.hasVolume && data.isWorkspace) {
            drawVolume(visible, first, plot, area.bottom, area.height * VOLUME_SHARE, style)
        } else if (data.hasVolume && panes.isEmpty()) {
            drawVolume(visible, first, plot, bottom, lowerHeight, style)
        }
        data.drawings.filterIsInstance<Drawing.Zone>().forEach { drawZone(it, plot, style) }
        when (data.form) {
            ChartForm.CANDLES -> visible.forEachIndexed { offset, it -> drawCandle(it, first + offset, plot, style) }
            ChartForm.BARS -> visible.forEachIndexed { offset, it -> drawBar(it, first + offset, plot, style) }
            ChartForm.LINE -> drawCloses(visible, first, plot, style)
            // Eigener Chart ohne Zeit, siehe FigureChart.
            ChartForm.POINT_FIGURE -> Unit
        }
    }
    clipRect(right = area.right, bottom = area.bottom) {
        data.indicators.filterNot { it.ownPane }.forEach { indicator ->
            drawOverlay(indicator, data.indicatorValues.getValue(indicator), shown, plot::x, plot::y, style)
        }
    }
    drawAxisLabels(plot, style, measurer)
    panes.forEachIndexed { index, pane ->
        val height = lowerHeight / panes.size
        val top = bottom - lowerHeight + index * height
        val values = data.indicatorValues.getValue(pane)
        drawPane(pane, values, shown, Rect(0f, top, area.right, top + height), plot.candleWidth, plot::x, style, measurer)
    }
    times.forEach { (index, text) -> drawTime(text, plot.x(index), bottom, style.colors.onSurfaceVariant, style, measurer) }
    if (data.isWorkspace) drawLastPrice(data.candles.last(), plot, style, measurer)
}

/** Mittlere Schicht: Zeichnungen und die Marken der Trades. */
internal fun DrawScope.drawMarks(
    data: ChartData,
    drawings: List<Drawing>,
    plot: Plot,
    style: ChartStyle,
    measurer: TextMeasurer,
) = clipRect(right = plot.area.right, bottom = plot.area.bottom) {
    drawings.forEach { drawDrawing(it, plot, style, measurer) }
    drawFibLevels(drawings, plot, style, measurer)
    drawPriceLines(data.lines, plot, style, measurer)
}

internal fun DrawScope.drawGrid(plot: Plot, times: List<Pair<Int, String>>, bottom: Float, style: ChartStyle) {
    times.forEach { (index, _) ->
        val x = plot.x(index)
        drawLine(style.trading.chartGrid, Offset(x, 0f), Offset(x, bottom), 1.dp.toPx())
    }
    axisSteps(plot.range, GRID_LINES).forEach { price ->
        val y = plot.y(price)
        drawLine(style.trading.chartGrid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
    }
}

internal fun DrawScope.drawAxisLabels(plot: Plot, style: ChartStyle, measurer: TextMeasurer) {
    axisSteps(plot.range, GRID_LINES).forEach { price ->
        val color = style.colors.onSurfaceVariant
        drawLabel(NumberFormat.price(price), size.width, plot.y(price), color, style, measurer, 1f)
    }
}

private fun DrawScope.drawTime(
    text: String,
    x: Float,
    top: Float,
    color: Color,
    style: ChartStyle,
    measurer: TextMeasurer,
) {
    val layout = measurer.measure(text, style.label)
    val left = (x - layout.size.width / 2f).coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
    drawText(layout, color, Offset(left, top + 1.dp.toPx()))
}

/** Gepunktete Linie und Preis in der Farbe der letzten Kerze. Die Form unterscheidet sie von allen anderen Marken. */
private fun DrawScope.drawLastPrice(candle: Candle, plot: Plot, style: ChartStyle, measurer: TextMeasurer) {
    val trading = style.trading
    val y = plot.y(candle.close).coerceIn(plot.area.top, plot.area.bottom)
    val dots = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx()))
    val line = if (candle.isRising) trading.bullish else trading.bearish
    if (candle.close in plot.range.low..plot.range.high) {
        drawLine(line, Offset(0f, y), Offset(plot.area.right, y), 1.dp.toPx(), pathEffect = dots)
    }
    val background = if (candle.isRising) trading.bullishContainer else trading.bearishContainer
    val color = if (candle.isRising) trading.onBullishContainer else trading.onBearishContainer
    drawLabel(NumberFormat.price(candle.close), size.width, y, color, style, measurer, 1f, background)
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

/** Die Eröffnung zeigt nach links, der Schluss nach rechts. */
private fun DrawScope.drawBar(candle: Candle, index: Int, plot: Plot, style: ChartStyle) {
    val color = if (candle.isRising) style.trading.bullish else style.trading.bearish
    val x = plot.x(index)
    val stroke = 1.5.dp.toPx().coerceAtMost(plot.candleWidth / 3)
    val arm = plot.candleWidth * BODY_SHARE / 2
    val open = plot.y(candle.open)
    val close = plot.y(candle.close)
    drawLine(color, Offset(x, plot.y(candle.high)), Offset(x, plot.y(candle.low)), stroke)
    drawLine(color, Offset(x - arm, open), Offset(x, open), stroke)
    drawLine(color, Offset(x, close), Offset(x + arm, close), stroke)
}

/** Verbindet nur die Schlusskurse. */
private fun DrawScope.drawCloses(visible: List<Candle>, first: Int, plot: Plot, style: ChartStyle) {
    val points = visible.mapIndexed { offset, candle -> Offset(plot.x(first + offset), plot.y(candle.close)) }
    points.zipWithNext().forEach { (a, b) -> drawLine(style.colors.onSurface, a, b, 2.dp.toPx(), StrokeCap.Round) }
}

/** Höchster Wert der Skala. Ein einzelner Ausreisser wird oben gekappt, sonst drückt er alle anderen Balken flach. */
internal fun volumeScale(volumes: List<Long>): Float {
    val sorted = volumes.sorted()
    val typical = sorted[(sorted.lastIndex * VOLUME_PERCENTILE).toInt()]
    return minOf(sorted.last(), (typical * VOLUME_HEADROOM).toLong()).coerceAtLeast(1).toFloat()
}

private fun DrawScope.drawVolume(
    visible: List<Candle>,
    first: Int,
    plot: Plot,
    bottom: Float,
    maxHeight: Float,
    style: ChartStyle,
) {
    val max = volumeScale(visible.map { it.volume })
    val width = plot.candleWidth * BODY_SHARE
    visible.forEachIndexed { offset, candle ->
        val height = maxHeight * (candle.volume / max).coerceAtMost(1f)
        drawRect(
            color = style.colors.outline.copy(alpha = VOLUME_ALPHA),
            topLeft = Offset(plot.x(first + offset) - width / 2, bottom - height),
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

internal fun DrawScope.drawDrawing(drawing: Drawing, plot: Plot, style: ChartStyle, measurer: TextMeasurer) {
    val line = 2.dp.toPx()
    val color = style.trading.drawing
    when (drawing) {
        is Drawing.TrendLine -> drawLine(color, plot.point(drawing.a), plot.point(drawing.b), line)
        is Drawing.HorizontalLine -> {
            val y = plot.y(drawing.price)
            drawLine(color, Offset(0f, y), Offset(size.width, y), line)
        }
        is Drawing.Ray -> drawSegment(plot.ray(plot.point(drawing.a), plot.point(drawing.b)), color)
        is Drawing.Rectangle -> drawBox(plot.point(drawing.a), plot.point(drawing.b), color)
        is Drawing.Channel -> plot.channel(drawing).forEach { drawSegment(it, color) }
        is Drawing.Measure -> drawMeasure(drawing, plot, style, measurer)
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

private fun DrawScope.drawSegment(segment: Segment, color: Color) =
    drawLine(color, segment.from, segment.to, 1.5.dp.toPx())

private fun DrawScope.drawBox(a: Offset, b: Offset, color: Color) {
    val box = box(a, b)
    drawRect(color.copy(alpha = ZONE_ALPHA), box.topLeft, box.size)
    drawRect(color, box.topLeft, box.size, style = Stroke(1.dp.toPx()))
}

private fun DrawScope.drawMeasure(measure: Drawing.Measure, plot: Plot, style: ChartStyle, measurer: TextMeasurer) {
    val from = plot.point(measure.a)
    val to = plot.point(measure.b)
    val change = measure.b.price - measure.a.price
    val color = if (change < 0) style.trading.bearish else style.trading.bullish
    drawBox(from, to, color)
    val share = NumberFormat.signedPercent(if (measure.a.price == 0.0) null else change / measure.a.price)
    val text = "$share  ${NumberFormat.signedPrice(change)}  ${abs(measure.b.index - measure.a.index)} Kerzen"
    drawLabel(text, (from.x + to.x) / 2, to.y, color, style, measurer, 0.5f)
}

/** Der Text auf der Linie macht SL und TP auch ohne Farbe unterscheidbar. */
private fun DrawScope.drawPriceLines(lines: List<PriceLine>, plot: Plot, style: ChartStyle, measurer: TextMeasurer) {
    val visible = lines.filter { it.price in plot.range.low..plot.range.high }
    val height = measurer.measure("0", style.label).size.height.toFloat()
    val columns = labelColumns(visible.map { plot.y(it.price) }, height)
    visible.forEachIndexed { index, line ->
        drawPriceLine(line, LINE_LABEL_AT + columns[index] * LINE_LABEL_STEP, plot, style, measurer)
    }
}

/** Spalte je Beschriftung: Liegen zwei Linien näher als [minDistance], rückt die zweite Beschriftung zur Seite. */
internal fun labelColumns(heights: List<Float>, minDistance: Float): List<Int> {
    val result = IntArray(heights.size)
    val placed = mutableListOf<Int>()
    heights.indices.sortedBy { heights[it] }.forEach { index ->
        val taken = placed.filter { abs(heights[it] - heights[index]) < minDistance }.map { result[it] }
        result[index] = (0 until LINE_LABEL_COLUMNS).firstOrNull { it !in taken } ?: 0
        placed += index
    }
    return result.toList()
}

private fun DrawScope.drawPriceLine(
    line: PriceLine,
    labelAt: Float,
    plot: Plot,
    style: ChartStyle,
    measurer: TextMeasurer,
) {
    val (color, name) = when (line.kind) {
        PriceLineKind.ENTRY -> style.colors.onSurface to "Einstieg"
        PriceLineKind.STOP_LOSS -> style.trading.bearish to "SL"
        PriceLineKind.TAKE_PROFIT -> style.trading.bullish to "TP"
        PriceLineKind.LIQUIDATION -> style.trading.liquidation to "Liq."
        PriceLineKind.ORDER -> style.colors.onSurfaceVariant to "Auftrag"
    }
    val y = plot.y(line.price)
    val dash = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 4.dp.toPx()))
    drawLine(color, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = dash)
    val handle = if (line.canDrag) "↕\u00A0" else ""
    val text = "$handle$name\u00A0${NumberFormat.price(line.price)}"
    drawLabel(text, plot.area.width * labelAt, y, color, style, measurer, 0f)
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

internal fun DrawScope.drawCrosshair(
    at: Offset,
    data: ChartData,
    plot: Plot,
    style: ChartStyle,
    measurer: TextMeasurer,
) {
    val bottom = size.height - timeAxisHeight(data)
    val index = plot.viewport.indexAt(at.x)
    val x = plot.x(index)
    val y = (at.y * size.height).coerceIn(plot.area.top, plot.area.bottom)
    val color = style.colors.onSurface
    drawLine(color, Offset(x, 0f), Offset(x, bottom), 1.dp.toPx())
    drawLine(color, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
    drawLabel(NumberFormat.price(plot.price(y)), size.width, y, color, style, measurer, 1f)
    data.axis?.let {
        val middle = (bottom + size.height) / 2
        drawLabel(it.fullLabel(index), x, middle, color, style, measurer, 0.5f, style.colors.surfaceContainerHighest)
    }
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
    background: Color = style.colors.surface.copy(alpha = 0.85f),
) {
    val layout = measurer.measure(text, style.label)
    val padding = 3.dp.toPx()
    val width = layout.size.width + 2 * padding
    val left = (x - width * align).coerceIn(0f, (size.width - width).coerceAtLeast(0f))
    val top = (y - layout.size.height / 2f).coerceIn(0f, (size.height - layout.size.height).coerceAtLeast(0f))
    drawRect(
        color = background,
        topLeft = Offset(left, top),
        size = Size(width, layout.size.height.toFloat()),
    )
    drawText(layout, color, Offset(left + padding, top))
}
