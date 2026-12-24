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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.IndicatorValues
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.valuesFor
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Spacing

private val AxisPadding = 8.dp
private const val LAST_CANDLE = 0.999f

data class ChartData(
    val candles: List<Candle>,
    val drawings: List<Drawing> = emptyList(),
    val indicators: List<Indicator> = emptyList(),
) {
    /** Einmal berechnet, damit Verschieben und Zoomen flüssig bleiben. */
    val indicatorValues: Map<Indicator, IndicatorValues> by lazy { indicators.associateWith { it.valuesFor(candles) } }
}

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
    // Eigene Spalte für die Preise, damit sie die neuesten Kerzen nicht verdecken.
    val density = LocalDensity.current
    val axisWidth = remember(data, style.label, density) {
        val widest = NumberFormat.price(data.candles.maxOfOrNull { it.high })
        textMeasurer.measure(widest, style.label).size.width + with(density) { AxisPadding.toPx() }
    }
    val currentViewport by rememberUpdatedState(viewport)
    val changeViewport by rememberUpdatedState(onViewportChange)
    val total = data.candles.size

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        val selected = crosshair?.let { data.candles.getOrNull(viewport.indexAt(it.x)) }
        CandleValues(selected ?: data.candles.lastOrNull())
        if (data.indicators.isNotEmpty()) IndicatorNames(data.indicators)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .semantics { contentDescription = description }
                .pointerInput(total, axisWidth) {
                    detectHorizontalDragGestures { change, dragged ->
                        change.consume()
                        val candles = -dragged / (size.width - axisWidth) * currentViewport.visibleCount
                        changeViewport(currentViewport.panBy(candles, total))
                    }
                }
                .pointerInput(total, axisWidth) {
                    detectPinch { zoom, x ->
                        val focus = (x / (size.width - axisWidth)).coerceIn(0f, 1f)
                        changeViewport(currentViewport.zoomBy(zoom, focus, total))
                    }
                }
                .pointerInput(total, axisWidth) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { crosshair = Offset(it.x / (size.width - axisWidth), it.y / size.height) },
                        onDragEnd = { crosshair = null },
                        onDragCancel = { crosshair = null },
                    ) { change, _ ->
                        change.consume()
                        val position = change.position
                        crosshair = Offset(position.x / (size.width - axisWidth), position.y / size.height)
                    }
                },
        ) {
            drawChart(data, viewport, crosshair, axisWidth, style, textMeasurer)
        }
    }
}

/** Kerze an der waagrechten Lage [fraction]. Rechts von 1 liegt die Preisachse, dort gilt die letzte Kerze. */
internal fun ChartViewport.indexAt(fraction: Float): Int =
    (firstIndex + fraction.coerceIn(0f, LAST_CANDLE) * visibleCount).toInt()

/** Meldet den Zoom und die waagrechte Mitte der Finger in Bildpunkten, sobald zwei Finger aufliegen. */
private suspend fun PointerInputScope.detectPinch(onPinch: (zoom: Float, x: Float) -> Unit) = awaitEachGesture {
    awaitFirstDown(requireUnconsumed = false)
    do {
        val event = awaitPointerEvent()
        if (event.changes.count { it.pressed } >= 2) {
            val zoom = event.calculateZoom()
            if (zoom != 1f) onPinch(zoom, event.calculateCentroid().x)
            event.changes.forEach { it.consume() }
        }
    } while (event.changes.any { it.pressed })
}

@Composable
private fun IndicatorNames(indicators: List<Indicator>) {
    Text(
        text = indicators.joinToString("  ·  ") { it.label },
        style = ChartCraftTheme.numbers.small,
        color = MaterialTheme.colorScheme.primary,
    )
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
