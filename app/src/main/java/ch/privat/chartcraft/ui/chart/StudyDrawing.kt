package ch.privat.chartcraft.ui.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.domain.LineDash
import ch.privat.chartcraft.domain.StudyValues

private const val CLOUD_ALPHA = 0.22f

/** Wolke hinter den Kerzen: grün, solange der erste Rand oben liegt, sonst rot. Beide Ränder sind dünne Linien. */
internal fun DrawScope.drawCloud(study: StudyValues, plot: Plot, style: ChartStyle) {
    val (first, second) = study.cloud ?: return
    val edges = first.zip(second)
    edges.zipWithNext().forEachIndexed { index, (from, to) ->
        val (a1, b1) = from
        val (a2, b2) = to
        if (a1 == null || b1 == null || a2 == null || b2 == null) return@forEachIndexed
        val left = plot.x(index)
        val right = plot.x(index + 1)
        val color = if (a1 + a2 >= b1 + b2) style.trading.bullish else style.trading.bearish
        val area = Path().apply {
            moveTo(left, plot.y(a1))
            lineTo(right, plot.y(a2))
            lineTo(right, plot.y(b2))
            lineTo(left, plot.y(b1))
            close()
        }
        drawPath(area, color.copy(alpha = CLOUD_ALPHA))
        drawLine(color, Offset(left, plot.y(a1)), Offset(right, plot.y(a2)), 1.dp.toPx())
        drawLine(color, Offset(left, plot.y(b1)), Offset(right, plot.y(b2)), 1.dp.toPx())
    }
}

/** Die zweite Linie ist gestrichelt, damit man sie auch ohne Farbe unterscheidet. */
internal fun DrawScope.drawStudyLines(study: StudyValues, plot: Plot, style: ChartStyle) {
    study.lines.forEachIndexed { number, line ->
        val path = Path()
        var drawing = false
        line.values.forEachIndexed { index, value ->
            if (value == null) return@forEachIndexed
            if (drawing) path.lineTo(plot.x(index), plot.y(value)) else path.moveTo(plot.x(index), plot.y(value))
            drawing = true
        }
        val width = DEFAULT_WIDTH.dp.toPx()
        val dash = if (number == 0) LineDash.SOLID else LineDash.DASHED
        drawPath(path, style.trading.lines[number], style = Stroke(width, pathEffect = pathEffect(dash, width)))
    }
}
