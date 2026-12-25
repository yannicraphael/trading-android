package ch.privat.chartcraft.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.FigureColumn
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.ui.theme.ChartCraftTheme

/** Freie Säulen rechts, damit Linien und Beschriftungen Platz haben. */
private const val ROOM = 1

/** Anteil des Kästchens, den ein X oder O ausfüllt. */
private const val SIGN_SHARE = 0.72f

/** Point-&-Figure-Chart: nur Bewegung, keine Zeit. In [drawings] zählt der Index die Säulen ab 0. */
@Composable
fun FigureChart(columns: List<FigureColumn>, box: Double, drawings: List<Drawing>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = ChartStyle(MaterialTheme.colorScheme, ChartCraftTheme.trading, ChartCraftTheme.numbers.small)
    val description = stringResource(
        R.string.figure_description,
        columns.size,
        columns.count { it.isRising },
        columns.count { !it.isRising },
    )
    Canvas(modifier.semantics { contentDescription = description }) {
        if (columns.isEmpty()) return@Canvas
        val highest = columns.maxOf { it.high }
        val widest = measurer.measure(NumberFormat.price(highest * box), style.label).size.width
        // Ein halbes Kästchen Rand oben und unten, das Zeichen steht in der Mitte.
        val range = PriceRange((columns.minOf { it.low } - 1) * box, (highest + 1) * box)
        val plot = Plot(
            area = Rect(0f, 0f, size.width - widest - 8.dp.toPx(), size.height),
            viewport = ChartViewport(0f, columns.size + ROOM.toFloat()),
            range = range,
            shown = columns.indices,
        )
        drawGrid(plot, emptyList(), size.height, style)
        val height = plot.area.height * (box / range.size).toFloat()
        columns.forEachIndexed { index, column ->
            (column.low..column.high).forEach { step ->
                drawSign(column.isRising, Offset(plot.x(index), plot.y(step * box)), plot.candleWidth, height, style)
            }
        }
        clipRect(right = plot.area.right) { drawings.forEach { drawDrawing(it, null, plot, style, measurer) } }
        drawAxisLabels(plot, style, measurer)
    }
}

/** X und O unterscheiden sich in der Form, die Farbe ist nur eine zusätzliche Hilfe. */
private fun DrawScope.drawSign(isRising: Boolean, at: Offset, width: Float, height: Float, style: ChartStyle) {
    val half = Size(width * SIGN_SHARE / 2, height * SIGN_SHARE / 2)
    val stroke = 1.5.dp.toPx()
    if (isRising) {
        val color = style.trading.bullish
        drawLine(color, at + Offset(-half.width, -half.height), at + Offset(half.width, half.height), stroke)
        drawLine(color, at + Offset(-half.width, half.height), at + Offset(half.width, -half.height), stroke)
    } else {
        drawOval(
            color = style.trading.bearish,
            topLeft = at - Offset(half.width, half.height),
            size = Size(half.width * 2, half.height * 2),
            style = Stroke(stroke),
        )
    }
}
