package ch.privat.chartcraft.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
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
import ch.privat.chartcraft.domain.DrawingLook
import ch.privat.chartcraft.domain.EconomicEvent
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.IndicatorField
import ch.privat.chartcraft.domain.IndicatorSettings
import ch.privat.chartcraft.domain.IndicatorValues
import ch.privat.chartcraft.domain.KeyLevels
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.StudyValues
import ch.privat.chartcraft.domain.VolumeStrength
import ch.privat.chartcraft.domain.value
import ch.privat.chartcraft.domain.valuesFor
import ch.privat.chartcraft.domain.volumeStrengths
import ch.privat.chartcraft.ui.components.signColor
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Spacing
import kotlin.math.roundToInt

private val AxisPadding = 8.dp

private const val LAST_CANDLE = 0.999f

/** [LAST_ENTRY] ist der letzte Auftrag einer Scaled Order, [ENTRY] ihr erster. */
enum class PriceLineKind { ENTRY, LAST_ENTRY, STOP_LOSS, TAKE_PROFIT, LIQUIDATION, ORDER, ALERT }

/** Waagrechte Marke eines Trades. Mit [canDrag] folgt sie dem Finger, mit [positionId] lässt sie sich antippen, auch
 * bei einem wartenden Auftrag. */
data class PriceLine(
    val kind: PriceLineKind,
    val price: Double,
    val canDrag: Boolean = false,
    val positionId: String? = null,
    /** Eigene Beschriftung statt der üblichen. */
    val label: String? = null,
)

data class ChartData(
    val candles: List<Candle>,
    val drawings: List<Drawing> = emptyList(),
    /** Aussehen nach der ID der Zeichnung. Was fehlt, sieht aus wie vorgegeben. */
    val looks: Map<String, DrawingLook> = emptyMap(),
    val indicators: List<Indicator> = emptyList(),
    /** Eigene Einstellungen. Was fehlt, gilt wie vorgegeben. */
    val indicatorSettings: Map<Indicator, IndicatorSettings> = emptyMap(),
    /** Nur in Grafiken der Kapitel, zum Beispiel VWAP. */
    val study: StudyValues? = null,
    val keyLevels: KeyLevels = KeyLevels(),
    val lines: List<PriceLine> = emptyList(),
    /** Termine auf der Zeitachse. Sie brauchen [axis]. */
    val events: List<EconomicEvent> = emptyList(),
    /** null ohne Zeitachse, zum Beispiel in Übungen, wo die Zeit nichts verraten darf. */
    val axis: TimeAxis? = null,
    /** Nummer der ersten Kerze in der ganzen Kursgeschichte. Links fallen beim Abspielen Kerzen weg. */
    val origin: Int = 0,
    /** Freier Platz rechts in Kerzen, für Ziele und verlängerte Linien. */
    val room: Int = 0,
    /** Arbeits-Chart: Kursmarke, Massstab von Hand, Zeichnungen ohne Einfluss auf den Massstab. */
    val isWorkspace: Boolean = false,
    val form: ChartForm = ChartForm.CANDLES,
    val logarithmic: Boolean = false,
) {
    /** Einmal berechnet, damit Verschieben und Zoomen flüssig bleiben. */
    val indicatorValues: Map<Indicator, IndicatorValues> by lazy {
        indicators.associateWith { it.valuesFor(candles, settingsOf(it)) }
    }

    /** Stärke des Volumens pro Kerze oder null ohne Vektorkerzen. */
    val strengths: List<VolumeStrength>? by lazy {
        val vector = Indicator.VECTOR_CANDLES.takeIf { it in indicators && hasVolume } ?: return@lazy null
        fun number(field: IndicatorField) = vector.value(field, settingsOf(vector))
        volumeStrengths(
            candles = candles,
            period = number(IndicatorField.LENGTH).roundToInt(),
            climax = number(IndicatorField.CLIMAX) / 100,
            raised = number(IndicatorField.RAISED) / 100,
        )
    }

    fun settingsOf(indicator: Indicator): IndicatorSettings = indicatorSettings[indicator] ?: IndicatorSettings()

    /** Breite des ganzen Charts in Kerzen. */
    val total: Int get() = candles.size + room

    val hasVolume: Boolean by lazy { candles.any { it.volume > 0 } }
}

/**
 * Kerzen-Chart mit Volumen. Ziehen verschiebt, zwei Finger zoomen, langes Drücken zeigt ein Fadenkreuz.
 * Senkrechtes Ziehen bleibt frei, damit sich der Screen darunter scrollen lässt.
 * [onTap] meldet die angetippte Kerze und den Preis, zum Beispiel beim Zeichnen.
 *
 * Der Arbeits-Chart hat eigene Gesten, siehe [WorkspaceChart]. [editor], [onDragLine],
 * [onTapPosition] und [onResetTime] gelten nur dort.
 * [viewport] wird erst beim Zeichnen gelesen. So baut Verschieben nur das Bild neu auf, nicht die ganze Seite.
 * Ändert [scaleKey], zum Beispiel mit der Zeiteinheit, passt sich der Massstab wieder selbst an.
 */
@Composable
fun CandleChart(
    data: ChartData,
    viewport: () -> ChartViewport,
    onViewportChange: (ChartViewport) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    onTap: ((Anchor) -> Unit)? = null,
    editor: DrawingEditor? = null,
    onDragLine: ((PriceLineKind, Double) -> Unit)? = null,
    onTapPosition: ((positionId: String) -> Unit)? = null,
    onResetTime: (() -> Unit)? = null,
    scaleKey: Any? = null,
    showsLegend: Boolean = true,
    onAddAlert: ((price: Double) -> Unit)? = null,
) {
    val workspace = remember(scaleKey) { WorkspaceState() }
    var crosshair by remember(data.candles.size) { mutableStateOf<Offset?>(null) }
    val textMeasurer = rememberTextMeasurer()
    val colors = MaterialTheme.colorScheme
    val trading = ChartCraftTheme.trading
    val label = ChartCraftTheme.numbers.small
    val options = LocalChartOptions.current
    val style = remember(colors, trading, label, options) { ChartStyle(colors, trading, label, options) }
    // Eigene Spalte für die Preise, damit sie die neuesten Kerzen nicht verdecken.
    val density = LocalDensity.current
    val axisWidth = remember(data, style.label, density) {
        // Auch der tiefste zählt: 9'999.50 ist breiter als 10'500.
        val widest = listOfNotNull(data.candles.maxOfOrNull { it.high }, data.candles.minOfOrNull { it.low })
            .maxOfOrNull { textMeasurer.measure(NumberFormat.axisPrice(it), style.label).size.width } ?: 0
        widest + with(density) { AxisPadding.toPx() }
    }
    val currentViewport by rememberUpdatedState(viewport)
    val changeViewport by rememberUpdatedState(onViewportChange)
    val currentData by rememberUpdatedState(data)
    val tap by rememberUpdatedState(onTap)
    val total = data.total

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        val chosen = workspace.crosshair?.let { it.index - data.origin } ?: crosshair?.let { viewport().indexAt(it.x) }
        val index = chosen?.takeIf { it in data.candles.indices } ?: data.candles.lastIndex
        if (showsLegend) {
            CandleValues(data.candles.getOrNull(index), data.candles.getOrNull(index - 1).takeIf { data.isWorkspace })
            if (data.indicators.isNotEmpty()) IndicatorNames(data)
            data.study?.let { StudyNames(it) }
        }
        if (data.isWorkspace) {
            WorkspaceChart(
                data, viewport, onViewportChange, workspace, description, axisWidth, style, textMeasurer, editor, onDragLine,
                onTapPosition, onResetTime, onAddAlert,
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            return@Column
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .semantics { contentDescription = description }
                .pointerInput(axisWidth, onTap != null) {
                    if (onTap == null) return@pointerInput
                    detectTapGestures { at ->
                        val fraction = at.x / (size.width - axisWidth)
                        if (fraction > 1f) return@detectTapGestures
                        val anchor = chartPlot(currentData, currentViewport(), size.toSize(), axisWidth)
                            .anchorAt(fraction, at.y)
                        if (anchor.index in 0 until currentData.total) tap?.invoke(anchor)
                    }
                }
                .pointerInput(total, axisWidth) {
                    detectHorizontalDragGestures { change, dragged ->
                        change.consume()
                        val candles = -dragged / (size.width - axisWidth) * currentViewport().visibleCount
                        changeViewport(currentViewport().panBy(candles, total))
                    }
                }
                .pointerInput(total, axisWidth) {
                    detectPinch { zoom, x ->
                        val focus = (x / (size.width - axisWidth)).coerceIn(0f, 1f)
                        changeViewport(currentViewport().zoomBy(zoom, focus, total))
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
            drawChart(data, viewport(), crosshair, axisWidth, style, textMeasurer)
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

/** Jeder Name in der Farbe seiner Linie. */
@Composable
private fun IndicatorNames(data: ChartData) {
    val trading = ChartCraftTheme.trading
    Text(
        text = buildAnnotatedString {
            data.indicators.forEachIndexed { index, indicator ->
                if (index > 0) append("  ")
                val settings = data.settingsOf(indicator)
                withStyle(SpanStyle(color = indicator.color(settings, trading))) { append(indicator.label(settings)) }
            }
        },
        style = ChartCraftTheme.numbers.small,
    )
}

/** Jeder Name in der Farbe seiner Linie. */
@Composable
private fun StudyNames(study: StudyValues) {
    val trading = ChartCraftTheme.trading
    Text(
        text = buildAnnotatedString {
            study.lines.forEachIndexed { index, line ->
                if (index > 0) append("  ")
                withStyle(SpanStyle(color = trading.lines[index])) { append(line.name) }
            }
        },
        style = ChartCraftTheme.numbers.small,
    )
}

/** Werte der gewählten oder letzten Kerze. Oben, damit der Finger sie nicht verdeckt. Mit [before] auch die Veränderung. */
@Composable
private fun CandleValues(candle: Candle?, before: Candle?) {
    if (candle == null) return
    val change = before?.let { NumberFormat.signedPercent(candle.close / it.close - 1) }
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val color = change?.let { signColor(it, neutral) } ?: neutral
    Text(
        text = buildAnnotatedString {
            append(
                listOf("O" to candle.open, "H" to candle.high, "L" to candle.low, "C" to candle.close)
                    .joinToString("  ") { (name, value) -> "$name\u00A0${NumberFormat.price(value)}" },
            )
            if (change != null) withStyle(SpanStyle(color)) { append("  $change") }
        },
        style = ChartCraftTheme.numbers.small,
        color = neutral,
        // Für die Vorlesefunktion steht der Verlauf in der Beschreibung des Charts.
        modifier = Modifier.clearAndSetSemantics {},
    )
}
