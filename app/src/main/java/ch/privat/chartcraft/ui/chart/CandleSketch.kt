package ch.privat.chartcraft.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.CandleShape
import ch.privat.chartcraft.ui.theme.ChartCraftTheme

/** Rand über und unter den Kerzen als Anteil ihrer Spanne. */
private const val SKETCH_PADDING = 0.08

/** Wenige Kerzen ohne Achse und Bedienung, so gross wie der Platz. */
@Composable
internal fun CandleSketch(candles: List<CandleShape>, modifier: Modifier = Modifier) {
    val style = ChartStyle(MaterialTheme.colorScheme, ChartCraftTheme.trading, ChartCraftTheme.numbers.small)
    Canvas(modifier) {
        val low = candles.minOf { it.low }
        val high = candles.maxOf { it.high }
        val padding = (high - low) * SKETCH_PADDING
        val plot = Plot(
            area = Rect(Offset.Zero, size),
            viewport = ChartViewport(0f, candles.size.toFloat()),
            range = PriceRange(low - padding, high + padding),
            shown = candles.indices,
        )
        candles.forEachIndexed { index, shape ->
            val candle = Candle(shape.open, shape.high, shape.low, shape.close, 0)
            drawCandle(candle, index, plot, style, if (candle.isRising) style.trading.bullish else style.trading.bearish)
        }
    }
}
