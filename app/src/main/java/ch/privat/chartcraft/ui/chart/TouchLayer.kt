package ch.privat.chartcraft.ui.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingLook
import ch.privat.chartcraft.domain.NumberFormat

private val HandleRadius = 6.dp
private val HaloWidth = 10.dp
private const val HALO_ALPHA = 0.25f
private val LoupeRadius = 56.dp

/** Mitte der Lupe über dem Finger. */
private val LoupeDistance = 96.dp
private const val LOUPE_ZOOM = 2f

/** Entstehende Zeichnung und die Griffe der gewählten. */
internal fun DrawScope.drawTouchLayer(
    drawings: List<Drawing>,
    looks: Map<String, DrawingLook>,
    newPoint: Anchor?,
    editor: DrawingEditor?,
    plot: Plot,
    style: ChartStyle,
    measurer: TextMeasurer,
) = clipRect(right = plot.area.right, bottom = plot.area.bottom) {
    if (editor == null) return@clipRect
    val set = editor.points + listOfNotNull(newPoint)
    val preview = editor.tool?.let { it.create("preview", it.completed(set)) }
    if (preview != null) {
        drawDrawing(preview, editor.look, plot, style, measurer)
        preview.shownLevels(editor.look).forEach { level ->
            val line = plot.level(level.price, plot.levelStart(preview))
            drawLine(style.trading.fibonacci, line.from, line.to, 1.dp.toPx())
        }
    } else {
        set.zipWithNext { a, b -> drawLine(style.trading.drawing, plot.point(a), plot.point(b), 1.5.dp.toPx()) }
    }
    set.forEach { drawHandle(plot.point(it), style) }
    val selected = drawings.find { it.id == editor.selectedId } ?: return@clipRect
    // Ein heller Saum hebt die Auswahl hervor. Gesperrt sind die Griffe grau, weil sie sich nicht ziehen lassen.
    val halo = style.colors.primary.copy(alpha = HALO_ALPHA)
    plot.segments(selected, looks[selected.id]).forEach { drawLine(halo, it.from, it.to, HaloWidth.toPx()) }
    plot.handles(selected).forEach { drawHandle(it, style, isLocked = editor.isLocked) }
}

private fun DrawScope.drawHandle(at: Offset, style: ChartStyle, isLocked: Boolean = false) {
    drawCircle(style.colors.surface, HandleRadius.toPx(), at)
    val color = if (isLocked) style.colors.outline else style.colors.primary
    drawCircle(color, HandleRadius.toPx(), at, style = Stroke(2.dp.toPx()))
}

/** Preis unter dem Finger auf der Achse, wie beim Fadenkreuz. */
internal fun DrawScope.drawFingerPrice(price: Double, plot: Plot, style: ChartStyle, measurer: TextMeasurer) = drawLabel(
    NumberFormat.axisPrice(price), size.width, plot.y(price), style.colors.onPrimary, style, measurer, 1f,
    style.colors.primary,
)

/** Mitte der Lupe: über dem Finger, am oberen Rand seitlich davon. */
internal fun loupeCenter(finger: Offset, area: Rect, radius: Float, distance: Float): Offset {
    if (finger.y - distance >= area.top + radius) {
        return Offset(finger.x.coerceIn(area.left + radius, area.right - radius), finger.y - distance)
    }
    val x = if (finger.x - distance >= area.left + radius) finger.x - distance else finger.x + distance
    return Offset(x, finger.y.coerceAtLeast(area.top + radius))
}

/** Zeigt die Stelle unter dem Finger vergrössert, damit er sie nicht verdeckt. */
internal fun DrawScope.drawLoupe(finger: Offset, plot: Plot, style: ChartStyle, content: DrawScope.() -> Unit) {
    val radius = LoupeRadius.toPx()
    val center = loupeCenter(finger, plot.area, radius, LoupeDistance.toPx())
    val circle = Path().apply { addOval(Rect(center, radius)) }
    clipPath(circle) {
        drawCircle(style.colors.background, radius, center)
        withTransform({
            translate(center.x - finger.x, center.y - finger.y)
            scale(LOUPE_ZOOM, LOUPE_ZOOM, finger)
        }) { content() }
        val cross = 8.dp.toPx()
        drawLine(style.colors.primary, center - Offset(cross, 0f), center + Offset(cross, 0f), 1.dp.toPx())
        drawLine(style.colors.primary, center - Offset(0f, cross), center + Offset(0f, cross), 1.dp.toPx())
    }
    drawCircle(style.colors.outline, radius, center, style = Stroke(1.5.dp.toPx()))
}
