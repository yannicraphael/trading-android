package ch.privat.chartcraft.ui.chart

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import androidx.compose.ui.unit.sp
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.ChartForm
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingLook
import ch.privat.chartcraft.domain.DrawingStyle
import ch.privat.chartcraft.domain.FibLevel
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.LineDash
import ch.privat.chartcraft.domain.LineExtension
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.VolumeStrength
import ch.privat.chartcraft.domain.hasLevels
import ch.privat.chartcraft.ui.theme.TradingColors
import kotlin.math.abs
import kotlin.math.ceil

private const val VOLUME_SHARE = 0.18f
/** Ein Indikator mit eigenem Feld ersetzt das Volumen und braucht mehr Höhe. */
private const val PANE_SHARE = 0.28f
private const val TWO_PANES_SHARE = 0.42f
/** Kleinster Abstand zweier Zeiten auf der Achse. */
private val TimeLabelDistance = 72.dp

/** Schmaler als so sind einzelne Kerzen nicht mehr zu unterscheiden. Dann genügt die Linie der Schlusskurse. */
private val MinCandleWidth = 1.5.dp
private const val BODY_SHARE = 0.68f
private const val GRID_LINES = 5
/** Abstand eines Textes über seiner Linie. */
private val LabelGap = 12.dp
private val LabelPadding = 4.dp
private val TagPadding = 2.dp
private val TagCorner = 5.dp
/** Abstand der Namen vom linken Rand. */
private val TagInset = 4.dp
private val TagGap = 4.dp
private const val ZONE_ALPHA = 0.18f
private const val VOLUME_PERCENTILE = 0.95f
private const val VOLUME_HEADROOM = 1.5f
private const val VOLUME_ALPHA = 0.55f
/** Reihenfolge, in der die Niveaus ihre Beschriftung bekommen. */
/** Ring um einen Berührungspunkt, für Marken ohne Text. */
private const val RING_RADIUS = 7
private val IMPORTANT_RATIOS = listOf(0.618, 0.382, 0.5, 1.0, 1.618)

internal class ChartStyle(
    val colors: ColorScheme,
    val trading: TradingColors,
    val label: TextStyle,
    val options: ChartOptions = ChartOptions(),
)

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

/** Eine Zeile der kleinen Schrift, auch bei grosser Systemschrift. */
internal fun Density.timeAxisHeight(data: ChartData): Float = if (data.axis == null) 0f else 16.sp.toPx() + 2.dp.toPx()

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

    val times = data.axis?.labels(plot.viewport, plot.candleWidth, TimeLabelDistance.toPx() * fontScale).orEmpty()
    drawGrid(plot, times, bottom, style)
    if (style.options.showsEvents) drawEvents(data, plot, style, measurer)
    val profile = if (Indicator.VOLUME_PROFILE in data.indicators) {
        profileOf(visible, data.settingsOf(Indicator.VOLUME_PROFILE))
    } else {
        null
    }
    clipRect(right = area.right, bottom = if (panes.isEmpty()) bottom else area.bottom) {
        if (data.hasVolume && data.isWorkspace) {
            drawVolume(visible, first, plot, area.bottom, area.height * VOLUME_SHARE, style)
        } else if (data.hasVolume && panes.isEmpty()) {
            drawVolume(visible, first, plot, bottom, lowerHeight, style)
        }
        profile?.let { drawVolumeProfile(it, data.settingsOf(Indicator.VOLUME_PROFILE), plot, style) }
        data.drawings.filterIsInstance<Drawing.Zone>().forEach { drawZone(it, plot, style) }
        data.study?.let { drawCloud(it, plot, style) }
        val form = data.form.takeUnless { it.hasBodies && plot.candleWidth < MinCandleWidth.toPx() } ?: ChartForm.LINE
        when (form) {
            ChartForm.CANDLES -> visible.forEachIndexed { offset, it ->
                drawCandle(it, first + offset, plot, style, it.color(data.strengths?.get(first + offset), style))
            }
            ChartForm.BARS -> visible.forEachIndexed { offset, it -> drawBar(it, first + offset, plot, style) }
            ChartForm.LINE -> drawCloses(visible, first, plot, style)
            // Eigener Chart ohne Zeit, siehe FigureChart.
            ChartForm.POINT_FIGURE -> Unit
        }
    }
    clipRect(right = area.right, bottom = area.bottom) {
        data.indicators.filterNot { it.ownPane }.forEach { indicator ->
            drawOverlay(indicator, data.indicatorValues.getValue(indicator), data.settingsOf(indicator), shown, plot::x, plot::y, style)
        }
        data.study?.let { drawStudyLines(it, plot, style) }
        if (Indicator.KEY_LEVELS in data.indicators) {
            drawKeyLevels(data.keyLevels, data.settingsOf(Indicator.KEY_LEVELS), plot, style, measurer)
        }
        profile?.let { drawProfilePeak(it, data.settingsOf(Indicator.VOLUME_PROFILE), plot, style, measurer) }
    }
    drawAxisLabels(plot, style, measurer, keepFree = priceTags(data, plot, style, measurer).map { it.y })
    panes.forEachIndexed { index, pane ->
        val height = lowerHeight / panes.size
        val top = bottom - lowerHeight + index * height
        val values = data.indicatorValues.getValue(pane)
        val space = Rect(0f, top, area.right, top + height)
        drawPane(pane, values, data.settingsOf(pane), shown, space, plot.candleWidth, plot::x, style, measurer)
    }
    times.forEach { (index, text) -> drawTime(text, plot.x(index), bottom, style.colors.onSurfaceVariant, style, measurer) }
    if (data.isWorkspace) drawLastPrice(data.candles.last(), plot, style)
}

/** Mittlere Schicht: Zeichnungen, die Marken der Trades und alle Schilder in der Preisspalte. */
internal fun DrawScope.drawMarks(
    data: ChartData,
    drawings: List<Drawing>,
    plot: Plot,
    style: ChartStyle,
    measurer: TextMeasurer,
) {
    clipRect(right = plot.area.right, bottom = plot.area.bottom) {
        drawings.forEach { drawDrawing(it, data.looks[it.id], plot, style, measurer) }
        drawFibLevels(drawings, data, plot, style, measurer)
        plot.visible(data.lines).forEach { drawPriceLine(it, plot, style) }
    }
    val tags = priceTags(data, plot, style, measurer)
    drawNames(tags.filter { it.name != null }, plot, style, measurer)
    tags.forEach { tag ->
        if (tag.name == null) {
            drawTag(tag.text, size.width, tag.y, tag.color, tag.background, style, measurer, 1f)
        } else {
            // Nur der aktuelle Kurs ist gefüllt.
            drawTag(tag.text, size.width, tag.y, tag.background, style.colors.surface, style, measurer, 1f, tag.background)
        }
    }
}

/** Die Namen stehen links auf ihrer Linie, wo keine neue Kerze hinkommt. Enge Nachbarn stehen nebeneinander. */
private fun DrawScope.drawNames(tags: List<PriceTag>, plot: Plot, style: ChartStyle, measurer: TextMeasurer) {
    val height = tagHeight(style, measurer)
    val drawn = mutableListOf<Pair<Float, Float>>()
    tags.forEach { tag ->
        val y = tag.line.coerceIn(plot.area.top + height / 2, plot.area.bottom - height / 2)
        val neighbours = drawn.filter { (other, _) -> abs(other - y) < height }
        val x = neighbours.maxOfOrNull { (_, end) -> end + TagGap.toPx() } ?: TagInset.toPx()
        drawn += y to x + drawTag(tag.name.orEmpty(), x, y, tag.color, tag.background, style, measurer, 0f)
    }
}

private fun DrawScope.tagHeight(style: ChartStyle, measurer: TextMeasurer): Float =
    measurer.measure("0", style.label).size.height + 2 * TagPadding.toPx() + 1.dp.toPx()

internal fun DrawScope.drawGrid(plot: Plot, times: List<Pair<Int, String>>, bottom: Float, style: ChartStyle) {
    if (!style.options.showsGrid) return
    times.forEach { (index, _) ->
        val x = plot.x(index)
        drawLine(style.trading.chartGrid, Offset(x, 0f), Offset(x, bottom), 1.dp.toPx())
    }
    axisSteps(plot.range, GRID_LINES).forEach { price ->
        val y = plot.y(price)
        drawLine(style.trading.chartGrid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
    }
}

/** Auf den Höhen [keepFree] stehen Schilder. Eine Beschriftung darunter schaute nur halb hervor. */
internal fun DrawScope.drawAxisLabels(
    plot: Plot,
    style: ChartStyle,
    measurer: TextMeasurer,
    keepFree: List<Float> = emptyList(),
) {
    val height = measurer.measure("0", style.label).size.height
    axisSteps(plot.range, GRID_LINES).forEach { price ->
        if (keepFree.any { abs(plot.y(price) - it) < height }) return@forEach
        val color = style.colors.onSurfaceVariant
        drawLabel(NumberFormat.axisPrice(price), size.width, plot.y(price), color, style, measurer, 1f)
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

/** Gepunktete Linie in der Farbe der letzten Kerze. Die Form unterscheidet sie von allen anderen Marken. */
private fun DrawScope.drawLastPrice(candle: Candle, plot: Plot, style: ChartStyle) {
    if (candle.close !in plot.range.low..plot.range.high) return
    val y = plot.y(candle.close)
    val dots = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx()))
    val color = if (candle.isRising) style.trading.bullish else style.trading.bearish
    drawLine(color, Offset(0f, y), Offset(plot.area.right, y), 1.dp.toPx(), pathEffect = dots)
}

/** Schild in der Preisspalte auf der Höhe [y], seine Linie liegt bei [line]. [name] fehlt beim aktuellen Kurs. */
private class PriceTag(
    val line: Float,
    val text: String,
    val name: String?,
    val color: Color,
    val background: Color,
    val y: Float = line,
)

/** Aktueller Kurs und Marken der Trades. Liegen sie eng beieinander, rücken die Schilder auseinander. */
private fun DrawScope.priceTags(
    data: ChartData,
    plot: Plot,
    style: ChartStyle,
    measurer: TextMeasurer,
): List<PriceTag> {
    val trading = style.trading
    val tags = plot.visible(data.lines).map { line ->
        val handle = if (line.canDrag) "↕\u00A0" else ""
        val (color, name) = line.kind.look(style)
        PriceTag(plot.y(line.price), NumberFormat.axisPrice(line.price), handle + (line.label ?: name), style.colors.surface, color)
    } + listOfNotNull(
        data.candles.last().takeIf { data.isWorkspace }?.let {
            val color = if (it.isRising) trading.onBullish else trading.onBearish
            val background = if (it.isRising) trading.bullish else trading.bearish
            PriceTag(plot.y(it.close), NumberFormat.axisPrice(it.close), null, color, background)
        },
    )
    val height = tagHeight(style, measurer)
    return tags.zip(spread(tags.map { it.line }, height, plot.area.top + height / 2, plot.area.bottom - height / 2))
        .map { (tag, y) -> PriceTag(tag.line, tag.text, tag.name, tag.color, tag.background, y) }
}

/**
 * Rückt Höhen auseinander, bis zwischen zweien mindestens [gap] liegt. Eng beieinander liegende weichen gemeinsam nach
 * oben und unten aus, ihre Reihenfolge bleibt.
 */
internal fun spread(heights: List<Float>, gap: Float, top: Float, bottom: Float): List<Float> {
    val order = heights.indices.sortedBy { heights[it] }
    // Ohne die Abstände gerechnet heisst «zu eng» nur noch «kleiner als der Vorgänger». Solche teilen sich ihre Mitte.
    val groups = mutableListOf<MutableList<Float>>()
    order.forEachIndexed { rank, index ->
        var group = mutableListOf(heights[index] - rank * gap)
        while (groups.isNotEmpty() && groups.last().average() > group.average()) {
            group = groups.removeAt(groups.lastIndex).apply { addAll(group) }
        }
        groups += group
    }
    val lowest = (bottom - (heights.size - 1) * gap).coerceAtLeast(top)
    val result = FloatArray(heights.size)
    groups.flatMap { group -> List(group.size) { group.average().toFloat().coerceIn(top, lowest) } }
        .forEachIndexed { rank, y -> result[order[rank]] = y + rank * gap }
    return result.toList()
}

/** Mit Vektorkerzen zeigen nur jene mit viel Volumen Farbe. [strength] ist ohne sie null. */
private fun Candle.color(strength: VolumeStrength?, style: ChartStyle): Color = when (strength) {
    null, VolumeStrength.CLIMAX -> if (isRising) style.trading.bullish else style.trading.bearish
    VolumeStrength.RAISED -> if (isRising) style.trading.drawing else style.trading.liquidation
    VolumeStrength.NORMAL -> style.colors.outline
}

/** Steigend ist hohl, fallend gefüllt. So bleibt die Richtung auch ohne Farbe erkennbar. */
internal fun DrawScope.drawCandle(candle: Candle, index: Int, plot: Plot, style: ChartStyle, color: Color) {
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

/** Zeigt jede Kerze einzeln. Ganz herausgezoomt bliebe davon nur ein Fleck. */
private val ChartForm.hasBodies: Boolean get() = this == ChartForm.CANDLES || this == ChartForm.BARS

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

/** Farbe, Stärke und Strichart einer Zeichnung, fertig zum Zeichnen. */
private class Pen(val color: Color, val width: Float, val effect: PathEffect?, val fill: Float)

/** Strichart im Verhältnis zur Stärke, null bei einer durchgezogenen Linie. */
internal fun Density.dashEffect(style: DrawingStyle): PathEffect? {
    val width = style.width.dp.toPx()
    return when (style.dash) {
        LineDash.SOLID -> null
        LineDash.DASHED -> PathEffect.dashPathEffect(floatArrayOf(4 * width, 3 * width))
        LineDash.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(width, 2 * width))
    }
}

private fun DrawScope.pen(look: DrawingLook?, standard: Color, style: ChartStyle): Pen {
    val chosen = look?.style ?: DrawingStyle()
    return Pen(
        color = chosen.color?.let { style.trading.drawingColors[it.ordinal] } ?: standard,
        width = chosen.width.dp.toPx(),
        effect = dashEffect(chosen),
        fill = chosen.fill / 100f,
    )
}

/** Eigener Text und Preis, sofern gewünscht. */
private fun DrawingLook.text(price: Double): String =
    listOfNotNull(label.takeIf { it.isNotBlank() }, if (style.showsPrice) NumberFormat.price(price) else null)
        .joinToString("  ")

/** [look] ist null, wo es keine Auswahl gibt, zum Beispiel in den Kapiteln. */
internal fun DrawScope.drawDrawing(
    drawing: Drawing,
    look: DrawingLook?,
    plot: Plot,
    style: ChartStyle,
    measurer: TextMeasurer,
) {
    val color = style.trading.drawing
    val pen = pen(look, color, style)
    fun label(price: Double, x: Float, y: Float, align: Float) {
        val text = look?.text(price).orEmpty()
        if (text.isNotEmpty()) drawLabel(text, x, y, pen.color, style, measurer, align, right = plot.area.right)
    }
    val swing = pen(look, style.trading.fibonacci, style)
    when (drawing) {
        is Drawing.TrendLine -> {
            val line = plot.trendLine(drawing, look?.style?.extension ?: LineExtension.NONE)
            drawSegment(line, pen)
            val middle = (plot.point(drawing.a) + plot.point(drawing.b)) / 2f
            label(drawing.b.price, middle.x, middle.y - LabelGap.toPx(), 0.5f)
        }
        is Drawing.HorizontalLine -> {
            drawSegment(plot.level(drawing.price), pen)
            label(drawing.price, plot.area.right, plot.y(drawing.price), 1f)
        }
        is Drawing.Ray -> {
            drawSegment(plot.ray(plot.point(drawing.a), plot.point(drawing.b)), pen)
            val middle = (plot.point(drawing.a) + plot.point(drawing.b)) / 2f
            label(drawing.b.price, middle.x, middle.y - LabelGap.toPx(), 0.5f)
        }
        is Drawing.Rectangle -> {
            val box = box(plot.point(drawing.a), plot.point(drawing.b))
            drawBox(box, pen)
            label(drawing.b.price, box.left, box.top, 0f)
        }
        is Drawing.Channel -> {
            val (line, parallel) = plot.channel(drawing)
            // Ohne eigenes Aussehen bleibt der Kanal leer, wie in den Kapiteln.
            if (look != null) {
                val area = Path().apply {
                    moveTo(line.from.x, line.from.y)
                    lineTo(line.to.x, line.to.y)
                    lineTo(parallel.to.x, parallel.to.y)
                    lineTo(parallel.from.x, parallel.from.y)
                    close()
                }
                drawPath(area, pen.color.copy(alpha = pen.fill))
            }
            drawSegment(line, pen)
            drawSegment(parallel, pen)
        }
        is Drawing.Measure -> drawMeasure(drawing, plot, style, measurer)
        is Drawing.Plan -> drawPlan(drawing, plot, style, measurer)
        is Drawing.FibRetracement -> drawSwing(listOf(drawing.start, drawing.end), plot, swing)
        is Drawing.FibExtension -> drawSwing(listOf(drawing.start, drawing.end), plot, swing)
        is Drawing.FibExpansion -> drawSwing(listOf(drawing.start, drawing.end), plot, swing)
        is Drawing.FibProjection -> drawSwing(listOf(drawing.a, drawing.b, drawing.c), plot, swing)
        is Drawing.Zone -> {
            val middle = (plot.y(drawing.low) + plot.y(drawing.high)) / 2
            drawLabel(drawing.label, 0f, middle, style.trading.fibonacci, style, measurer, 0f)
        }
        is Drawing.Mark -> {
            val point = plot.point(drawing.at)
            // Aus dem Bild geschoben, zeigte der Text am Rand auf die falsche Kerze.
            if (point.x !in 0f..plot.area.right) return
            if (drawing.label.isEmpty()) {
                drawCircle(color, RING_RADIUS.dp.toPx(), point, style = Stroke(1.5.dp.toPx()))
                return
            }
            val gap = 12.dp.toPx()
            val y = (if (drawing.above) point.y - gap else point.y + gap).coerceIn(gap, plot.area.bottom - gap)
            drawLabel(drawing.label, point.x, y, color, style, measurer, 0.5f, right = plot.area.right)
        }
    }
}

private fun DrawScope.drawSegment(segment: Segment, pen: Pen) =
    drawLine(pen.color, segment.from, segment.to, pen.width, pathEffect = pen.effect)

/** Der Rand ist halb so stark wie eine Linie, weil die Fläche mitträgt. */
private fun DrawScope.drawBox(box: Rect, pen: Pen) {
    drawRect(pen.color.copy(alpha = pen.fill), box.topLeft, box.size)
    drawRect(pen.color, box.topLeft, box.size, style = Stroke(pen.width / 2, pathEffect = pen.effect))
}

private fun DrawScope.drawMeasure(measure: Drawing.Measure, plot: Plot, style: ChartStyle, measurer: TextMeasurer) {
    val from = plot.point(measure.a)
    val to = plot.point(measure.b)
    val change = measure.b.price - measure.a.price
    val color = if (change < 0) style.trading.bearish else style.trading.bullish
    drawBox(box(from, to), pen(null, color, style))
    val share = NumberFormat.signedPercent(if (measure.a.price == 0.0) null else change / measure.a.price)
    val text = "$share  ${NumberFormat.signedPrice(change)}  ${abs(measure.b.index - measure.a.index)} Kerzen"
    drawLabel(text, (from.x + to.x) / 2, to.y, color, style, measurer, 0.5f, right = plot.area.right)
}

/** Gewinn und Verlust als zwei Flächen. SL und TP stehen dabei, damit es auch ohne Farbe verständlich ist. */
private fun DrawScope.drawPlan(plan: Drawing.Plan, plot: Plot, style: ChartStyle, measurer: TextMeasurer) {
    val left = plot.x(plan.entry.index)
    val right = plot.x(plan.end)
    val entry = plot.y(plan.entry.price)
    fun side(price: Double, name: String, color: Color, extra: String) {
        val y = plot.y(price)
        drawBox(box(Offset(left, entry), Offset(right, y)), pen(null, color, style))
        val share = NumberFormat.signedPercent(plan.direction.sign * (price / plan.entry.price - 1))
        val text = "$name\u00A0${NumberFormat.price(price)}  $share$extra"
        val gap = LabelGap.toPx()
        val at = if (y < entry) y - gap else y + gap
        drawLabel(text, right, at, color, style, measurer, 1f, right = plot.area.right)
    }
    side(plan.target.price, "TP", style.trading.bullish, "  ${NumberFormat.riskReward(plan.riskReward)}")
    side(plan.stop.price, "SL", style.trading.bearish, "")
    drawLine(style.colors.onSurface, Offset(left, entry), Offset(right, entry), 2.dp.toPx())
}

private fun Plot.visible(lines: List<PriceLine>) = lines.filter { it.price in range.low..range.high }

private fun PriceLineKind.look(style: ChartStyle): Pair<Color, String> = when (this) {
    PriceLineKind.ENTRY -> style.colors.onSurface to "Einstieg"
    PriceLineKind.LAST_ENTRY -> style.colors.onSurface to "Einstieg"
    PriceLineKind.STOP_LOSS -> style.trading.bearish to "SL"
    PriceLineKind.TAKE_PROFIT -> style.trading.bullish to "TP"
    PriceLineKind.LIQUIDATION -> style.trading.liquidation to "Liq."
    PriceLineKind.ORDER -> style.colors.onSurface to "Auftrag"
    PriceLineKind.ALERT -> style.colors.primary to "Alarm"
}

private fun DrawScope.drawPriceLine(line: PriceLine, plot: Plot, style: ChartStyle) {
    val y = plot.y(line.price)
    val dash = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 4.dp.toPx()))
    val (color, _) = line.kind.look(style)
    drawLine(color, Offset(0f, y), Offset(plot.area.right, y), 1.5.dp.toPx(), pathEffect = dash)
}

/** Gestrichelte Verbindung der gemessenen Punkte. */
private fun DrawScope.drawSwing(points: List<Anchor>, plot: Plot, pen: Pen) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
    points.zipWithNext().forEach { (a, b) ->
        drawLine(pen.color, plot.point(a), plot.point(b), pen.width * 3 / 4, pathEffect = dash)
    }
}

/** Alle Linien, aber nur so viele Beschriftungen, wie ohne Überdecken Platz haben. */
private fun DrawScope.drawFibLevels(
    drawings: List<Drawing>,
    data: ChartData,
    plot: Plot,
    style: ChartStyle,
    measurer: TextMeasurer,
) {
    val levels = drawings.flatMap { it.shownLevels(data.looks[it.id]) }
        .filter { it.price in plot.range.low..plot.range.high }
    val starts = drawings.associate { it.id to if (data.isWorkspace && it.hasLevels) plot.levelStart(it) else 0f }
    val pens = drawings.associate { it.id to pen(data.looks[it.id], style.trading.fibonacci, style) }
    levels.forEach { level ->
        val pen = pens.getValue(level.sourceId)
        val line = plot.level(level.price, starts.getValue(level.sourceId))
        drawLine(pen.color, line.from, line.to, pen.width / 2, pathEffect = pen.effect)
    }
    val height = measurer.measure(NumberFormat.fibLevel(0.0), style.label).size.height.toFloat()
    readableLevels(levels, height) { plot.y(it.price) }.forEach { level ->
        val ratio = NumberFormat.fibLevel(level.ratio)
        val text = if (data.isWorkspace) "$ratio  ${NumberFormat.price(level.price)}" else ratio
        val color = pens.getValue(level.sourceId).color
        // Rechts ist im Arbeits-Chart freier Platz, links lägen die Beschriftungen auf den Kerzen.
        val (x, align) = if (data.isWorkspace) plot.area.right to 1f else 0f to 0f
        drawLabel(text, x, plot.y(level.price), color, style, measurer, align)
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
    val color = style.colors.onSurface
    drawLine(color, Offset(x, 0f), Offset(x, bottom), 1.dp.toPx())
    // Über dem Rand bliebe die Linie am falschen Preis kleben.
    if (at.y >= 0) {
        val y = (at.y * size.height).coerceIn(plot.area.top, plot.area.bottom)
        drawLine(color, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        drawLabel(NumberFormat.axisPrice(plot.price(y)), size.width, y, color, style, measurer, 1f)
    }
    data.axis?.let {
        val middle = (bottom + size.height) / 2
        drawLabel(it.fullLabel(index), x, middle, color, style, measurer, 0.5f, style.colors.surfaceContainerHighest)
    }
}

/** Abgerundetes Schild, senkrecht um [y] zentriert. [border] zeichnet einen Rand. */
/** Gibt die Breite des Schilds zurück. */
private fun DrawScope.drawTag(
    text: String,
    x: Float,
    y: Float,
    color: Color,
    background: Color,
    style: ChartStyle,
    measurer: TextMeasurer,
    align: Float,
    border: Color? = null,
): Float {
    val layout = measurer.measure(text, style.label)
    val padding = LabelPadding.toPx()
    val box = Size(layout.size.width + 2 * padding, layout.size.height + 2 * TagPadding.toPx())
    val corner = CornerRadius(TagCorner.toPx())
    val at = Offset(x - box.width * align, y - box.height / 2)
    drawRoundRect(background, at, box, corner)
    if (border != null) {
        val stroke = 1.dp.toPx()
        val inset = Offset(stroke / 2, stroke / 2)
        drawRoundRect(border, at + inset, Size(box.width - stroke, box.height - stroke), corner, Stroke(stroke))
    }
    drawText(layout, color, at + Offset(padding, TagPadding.toPx()))
    return box.width
}

/**
 * Text mit Hintergrund, senkrecht um [y] zentriert. [align] ist der Anteil der Textbreite links von [x]:
 * 0 beginnt bei x, 1 endet dort. Über [right] hinaus reicht er nie, damit ihn die Preisspalte nicht abschneidet.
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
    right: Float = size.width,
) {
    val layout = measurer.measure(text, style.label)
    val padding = LabelPadding.toPx()
    val width = layout.size.width + 2 * padding
    val left = (x - width * align).coerceIn(0f, (right - width).coerceAtLeast(0f))
    val top = (y - layout.size.height / 2f).coerceIn(0f, (size.height - layout.size.height).coerceAtLeast(0f))
    drawRect(
        color = background,
        topLeft = Offset(left, top),
        size = Size(width, layout.size.height.toFloat()),
    )
    drawText(layout, color, Offset(left + padding, top))
}
