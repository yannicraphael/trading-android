package ch.privat.chartcraft.ui.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.domain.EventKind

private val EventKind.shortName: String
    get() = when (this) {
        EventKind.RATES -> "Zinsentscheid"
        EventKind.INFLATION -> "US-Inflation"
    }

/** Senkrechte Linie bei jeder Kerze mit einem Termin, unten beschriftet, soweit sich die Namen nicht überdecken. */
internal fun DrawScope.drawEvents(data: ChartData, plot: Plot, style: ChartStyle, measurer: TextMeasurer) {
    val axis = data.axis ?: return
    val color = style.colors.onSurfaceVariant
    val dots = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx()))
    var free = 0f
    data.events.forEach { event ->
        val index = axis.indexAt(event.time)
        val x = plot.x(index)
        if (index !in 0 until data.total || x < 0 || x > plot.area.right) return@forEach
        drawLine(color, Offset(x, 0f), Offset(x, plot.area.bottom), 1.dp.toPx(), pathEffect = dots)
        val layout = measurer.measure(event.kind.shortName, style.label)
        val width = layout.size.width + 8.dp.toPx()
        val left = (x - width / 2).coerceIn(0f, (plot.area.right - width).coerceAtLeast(0f))
        if (left < free) return@forEach
        free = left + width
        val y = plot.area.top + layout.size.height / 2f
        drawLabel(event.kind.shortName, left, y, color, style, measurer, 0f, right = plot.area.right)
    }
}
