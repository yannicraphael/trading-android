package ch.privat.chartcraft.ui.chart

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.ChartForm
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.IndicatorValues
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.valuesFor
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Spacing
import kotlin.math.abs
import kotlin.math.exp

private val AxisPadding = 8.dp

/** So nah muss der Finger an einer Marke aufsetzen. */
private val LineReach = 24.dp
private const val AXIS_SPEED = 2f
private const val LAST_CANDLE = 0.999f

enum class PriceLineKind { ENTRY, STOP_LOSS, TAKE_PROFIT, LIQUIDATION, ORDER }

/** Waagrechte Marke eines Trades. Eine Marke mit [canDrag] folgt dem Finger. */
data class PriceLine(val kind: PriceLineKind, val price: Double, val canDrag: Boolean = false)

data class ChartData(
    val candles: List<Candle>,
    val drawings: List<Drawing> = emptyList(),
    val indicators: List<Indicator> = emptyList(),
    val lines: List<PriceLine> = emptyList(),
    /** null ohne Zeitachse, zum Beispiel in Übungen, wo die Zeit nichts verraten darf. */
    val axis: TimeAxis? = null,
    /** Freier Platz rechts in Kerzen, für Ziele und verlängerte Linien. */
    val room: Int = 0,
    /** Arbeits-Chart: Kursmarke, Massstab von Hand, Zeichnungen ohne Einfluss auf den Massstab. */
    val isWorkspace: Boolean = false,
    val form: ChartForm = ChartForm.CANDLES,
    val logarithmic: Boolean = false,
) {
    /** Einmal berechnet, damit Verschieben und Zoomen flüssig bleiben. */
    val indicatorValues: Map<Indicator, IndicatorValues> by lazy { indicators.associateWith { it.valuesFor(candles) } }

    /** Breite des ganzen Charts in Kerzen. */
    val total: Int get() = candles.size + room

    val hasVolume: Boolean by lazy { candles.any { it.volume > 0 } }
}

/**
 * Kerzen-Chart mit Volumen. Ziehen verschiebt, zwei Finger zoomen, langes Drücken zeigt ein Fadenkreuz.
 * Senkrechtes Ziehen bleibt frei, damit sich der Screen darunter scrollen lässt.
 * [onTap] meldet die angetippte Kerze und den Preis, zum Beispiel beim Zeichnen.
 *
 * Im Arbeits-Chart streckt senkrechtes Ziehen auf der Preisachse den Massstab, ein Doppeltipp dort setzt ihn zurück.
 * [onDragLine] meldet den neuen Preis einer gezogenen Marke.
 */
@Composable
fun CandleChart(
    data: ChartData,
    viewport: ChartViewport,
    onViewportChange: (ChartViewport) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    onTap: ((Anchor) -> Unit)? = null,
    onDragLine: ((PriceLineKind, Double) -> Unit)? = null,
) {
    var manualRange by remember(data.isWorkspace) { mutableStateOf<PriceRange?>(null) }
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
    val currentData by rememberUpdatedState(data)
    val tap by rememberUpdatedState(onTap)
    val dragLine by rememberUpdatedState(onDragLine)
    val total = data.total

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        val selected = crosshair?.let { data.candles.getOrNull(viewport.indexAt(it.x)) }
        CandleValues(selected ?: data.candles.lastOrNull())
        if (data.indicators.isNotEmpty()) IndicatorNames(data)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .semantics { contentDescription = description }
                .pointerInput(axisWidth, data.isWorkspace, onTap != null) {
                    if (!data.isWorkspace && onTap == null) return@pointerInput
                    // Ein einziger Empfänger für alle Tipper: Zwei hintereinander nehmen sich die Berührung weg.
                    var lastAxisTap = 0L
                    detectTapGestures { at ->
                        val fraction = at.x / (size.width - axisWidth)
                        if (fraction > 1f) {
                            val now = SystemClock.uptimeMillis()
                            if (now - lastAxisTap < viewConfiguration.doubleTapTimeoutMillis) manualRange = null
                            lastAxisTap = now
                            return@detectTapGestures
                        }
                        val anchor = chartPlot(currentData, currentViewport, size.toSize(), axisWidth, manualRange)
                            .anchorAt(fraction, at.y)
                        if (anchor.index in 0 until currentData.total) tap?.invoke(anchor)
                    }
                }
                .pointerInput(data.isWorkspace, axisWidth) {
                    if (!data.isWorkspace) return@pointerInput
                    detectWorkspaceDrag(
                        axisWidth = axisWidth,
                        plot = { chartPlot(currentData, currentViewport, size.toSize(), axisWidth, manualRange) },
                        lines = { if (dragLine == null) emptyList() else currentData.lines.filter { it.canDrag } },
                        onPan = { changeViewport(currentViewport.panBy(it, currentData.total)) },
                        // Ein Massstab von Hand gilt erst, wenn jemand die Achse angefasst hat.
                        onRange = { range, isAxis -> if (isAxis || manualRange != null) manualRange = range },
                        onLine = { kind, price -> dragLine?.invoke(kind, price) },
                    )
                }
                .pointerInput(total, axisWidth, data.isWorkspace) {
                    if (data.isWorkspace) return@pointerInput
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
            drawChart(data, viewport, manualRange, crosshair, axisWidth, style, textMeasurer)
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

/** Zieht den Ausschnitt, den Massstab oder eine Marke, je nachdem, wo der Finger aufsetzt. */
private suspend fun PointerInputScope.detectWorkspaceDrag(
    axisWidth: Float,
    plot: () -> Plot,
    lines: () -> List<PriceLine>,
    onPan: (candles: Float) -> Unit,
    onRange: (PriceRange, isAxis: Boolean) -> Unit,
    onLine: (PriceLineKind, Double) -> Unit,
) {
    var isAxis = false
    var line: PriceLineKind? = null
    detectDragGestures(
        onDragStart = { at ->
            val start = plot()
            isAxis = at.x > size.width - axisWidth
            line = lines().minByOrNull { abs(start.y(it.price) - at.y) }
                ?.takeIf { !isAxis && abs(start.y(it.price) - at.y) < LineReach.toPx() }?.kind
        },
    ) { change, dragged ->
        change.consume()
        val now = plot()
        val kind = line
        when {
            kind != null -> onLine(kind, now.price(change.position.y))
            isAxis -> onRange(now.range.scaledBy(exp(dragged.y / size.height * AXIS_SPEED).toDouble()), true)
            else -> {
                onPan(-dragged.x / now.candleWidth)
                onRange(now.range.movedBy(now.price(0f) - now.price(dragged.y)), false)
            }
        }
    }
}

/** Jeder Name in der Farbe seiner Linie. */
@Composable
private fun IndicatorNames(data: ChartData) {
    val lines = ChartCraftTheme.trading.lines
    Text(
        text = buildAnnotatedString {
            data.indicators.forEachIndexed { index, indicator ->
                if (index > 0) append("  ")
                withStyle(SpanStyle(color = lines[indicator.lineColor])) { append(indicator.label) }
            }
        },
        style = ChartCraftTheme.numbers.small,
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
