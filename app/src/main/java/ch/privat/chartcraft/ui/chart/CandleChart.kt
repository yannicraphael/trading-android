package ch.privat.chartcraft.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Spacing

data class ChartData(val candles: List<Candle>, val drawings: List<Drawing> = emptyList())

/**
 * Kerzen-Chart mit Volumen. Ziehen verschiebt, zwei Finger zoomen, langes Drücken zeigt ein Fadenkreuz.
 * Senkrechtes Ziehen bleibt frei, damit sich der Screen darunter scrollen lässt.
 */
@Composable
fun CandleChart(
    data: ChartData,
    viewport: ChartViewport,
    onViewportChange: (ChartViewport) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
) {
    var crosshair by remember(data.candles.size) { mutableStateOf<Offset?>(null) }
    val textMeasurer = rememberTextMeasurer()
    val style = ChartStyle(
        colors = MaterialTheme.colorScheme,
        trading = ChartCraftTheme.trading,
        label = ChartCraftTheme.numbers.small,
    )
    val currentViewport by rememberUpdatedState(viewport)
    val changeViewport by rememberUpdatedState(onViewportChange)
    val total = data.candles.size

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        val selected = crosshair?.let { data.candles.getOrNull(viewport.indexAt(it.x)) }
        CandleValues(selected ?: data.candles.lastOrNull())
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .semantics { contentDescription = description }
                .pointerInput(total) {
                    detectHorizontalDragGestures { change, dragged ->
                        change.consume()
                        val candles = -dragged / size.width * currentViewport.visibleCount
                        changeViewport(currentViewport.panBy(candles, total))
                    }
                }
                .pointerInput(total) {
                    detectPinch { zoom, focus -> changeViewport(currentViewport.zoomBy(zoom, focus, total)) }
                }
                .pointerInput(total) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { crosshair = Offset(it.x / size.width, it.y / size.height) },
                        onDragEnd = { crosshair = null },
                        onDragCancel = { crosshair = null },
                    ) { change, _ ->
                        change.consume()
                        crosshair = Offset(change.position.x / size.width, change.position.y / size.height)
                    }
                },
        ) {
            drawChart(data, viewport, crosshair, style, textMeasurer)
        }
    }
}

/** [fraction] ist die waagrechte Lage im Chart zwischen 0 und 1. */
internal fun ChartViewport.indexAt(fraction: Float): Int = (firstIndex + fraction * visibleCount).toInt()

/** Meldet Zoom und Mitte der Finger als Anteil der Breite, sobald zwei Finger aufliegen. */
private suspend fun PointerInputScope.detectPinch(onPinch: (zoom: Float, focus: Float) -> Unit) = awaitEachGesture {
    awaitFirstDown(requireUnconsumed = false)
    do {
        val event = awaitPointerEvent()
        if (event.changes.count { it.pressed } >= 2) {
            val zoom = event.calculateZoom()
            if (zoom != 1f) onPinch(zoom, (event.calculateCentroid().x / size.width).coerceIn(0f, 1f))
            event.changes.forEach { it.consume() }
        }
    } while (event.changes.any { it.pressed })
}

/** Werte der gewählten oder letzten Kerze. Oben, damit der Finger sie nicht verdeckt. */
@Composable
private fun CandleValues(candle: Candle?) {
    if (candle == null) return
    Text(
        text = listOf("O" to candle.open, "H" to candle.high, "L" to candle.low, "C" to candle.close)
            .joinToString("  ") { (name, value) -> "$name\u00A0${NumberFormat.price(value)}" },
        style = ChartCraftTheme.numbers.small,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        // Für die Vorlesefunktion steht der Verlauf in der Beschreibung des Charts.
        modifier = Modifier.clearAndSetSemantics {},
    )
}
