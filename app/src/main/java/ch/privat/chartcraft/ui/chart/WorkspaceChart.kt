package ch.privat.chartcraft.ui.chart

import android.os.SystemClock
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.splineBasedDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingLook
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.Magnet
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.movedBy
import ch.privat.chartcraft.domain.points
import ch.privat.chartcraft.domain.snapped
import ch.privat.chartcraft.domain.withPoint
import ch.privat.chartcraft.ui.theme.Spacing
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** So nah muss der Finger an einer Linie oder einem Griff aufsetzen. Der Stift trifft genauer. */
private val FingerReach = 24.dp
private val StylusReach = 12.dp

/** Ab hier zieht ein schwacher Magnet. */
private val MagnetReach = 16.dp
private const val AXIS_SPEED = 2f

/** Kürzester Abstand zweier Vibrationen beim Einrasten. */
private const val TICK_MS = 50L

private object FullMotion : MotionDurationScale {
    override val scaleFactor = 1f
}

/** Zeichnen und Bearbeiten im Arbeits-Chart. */
class DrawingEditor(
    /** Gewähltes Werkzeug mit den schon gesetzten [points] oder null, wenn nichts entsteht. */
    val tool: DrawingTool?,
    val points: List<Anchor>,
    /** Aussehen der entstehenden Zeichnung. */
    val look: DrawingLook,
    val selectedId: String?,
    /** Die gewählte Zeichnung ist gesperrt: Sie lässt sich wählen, aber nicht verschieben. */
    val isLocked: Boolean,
    val magnet: Magnet,
    val onPoint: (Anchor) -> Unit,
    /** null hebt die Auswahl auf. */
    val onSelect: (id: String?) -> Unit,
    val onChange: (id: String, points: List<Anchor>) -> Unit,
)

/** Alles, was nur während einer Berührung gilt, dazu der von Hand gestreckte Massstab. */
@Stable
internal class WorkspaceState {
    var manualRange by mutableStateOf<PriceRange?>(null)

    /**
     * Steht an seiner Kerze, bis jemand tippt. So lassen sich die Werte ohne Finger auf dem Chart lesen. Gezählt ab
     * dem Beginn der Kursgeschichte, sonst rückte es beim Abspielen zur nächsten Kerze.
     */
    var crosshair by mutableStateOf<Anchor?>(null)

    /** Lage des Fingers, solange er einen Punkt setzt oder verschiebt. */
    var finger by mutableStateOf<Offset?>(null)

    /** Wo der Punkt wirklich liegt. Der Magnet rückt ihn vom Finger weg. */
    var target by mutableStateOf<Anchor?>(null)
    var newPoint by mutableStateOf<Anchor?>(null)
    private var edited by mutableStateOf<Drawing?>(null)
    private var editedIn: List<Drawing> = emptyList()

    fun edit(drawing: Drawing, all: List<Drawing>) {
        edited = drawing
        editedIn = all
    }

    fun stopEditing() {
        edited = null
    }

    /** Die verschobene Zeichnung gilt, bis die gespeicherte eintrifft. Sonst spränge sie kurz zurück. */
    fun shown(all: List<Drawing>): List<Drawing> {
        val moved = edited ?: return all
        return if (all == editedIn) all.map { if (it.id == moved.id) moved else it } else all
    }
}

/**
 * Drei Schichten übereinander: Kerzen, Zeichnungen, Finger. Beim Zeichnen ändert nur die oberste.
 * [onDragLine] meldet den neuen Preis einer gezogenen Marke, [onTapPosition] den Trade einer angetippten.
 * [onResetTime] folgt auf einen Doppeltipp auf die Zeitachse, [onAddAlert] auf den Knopf neben dem Fadenkreuz.
 */
@Composable
internal fun WorkspaceChart(
    data: ChartData,
    viewport: () -> ChartViewport,
    onViewportChange: (ChartViewport) -> Unit,
    state: WorkspaceState,
    description: String,
    axisWidth: Float,
    style: ChartStyle,
    measurer: TextMeasurer,
    editor: DrawingEditor?,
    onDragLine: ((PriceLineKind, Double) -> Unit)?,
    onTapPosition: ((positionId: String) -> Unit)?,
    onResetTime: (() -> Unit)?,
    onAddAlert: ((price: Double) -> Unit)?,
    modifier: Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val doubleTapMillis = LocalViewConfiguration.current.doubleTapTimeoutMillis
    val scope = rememberCoroutineScope()
    val touch = remember(state) { ChartTouch(state, scope) }
    val latest by rememberUpdatedState(
        ChartTouch.Input(data, viewport, onViewportChange, axisWidth, editor, onDragLine, onTapPosition, onResetTime),
    )
    Box(
        modifier
            .semantics { contentDescription = description }
            .pointerInput(touch) {
                touch.connect(this, doubleTapMillis, { size.toSize() }, { latest }, haptics::performHapticFeedback)
                detectWorkspaceTouch(touch)
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (data.candles.isEmpty()) return@Canvas
            drawBase(data, chartPlot(data, viewport(), size, axisWidth, state.manualRange), style, measurer)
        }
        // Viele Schilder in einem niedrigen Chart dürfen nicht über den Text darunter laufen.
        Canvas(
            Modifier
                .fillMaxSize()
                .clipToBounds(),
        ) {
            if (data.candles.isEmpty()) return@Canvas
            val plot = chartPlot(data, viewport(), size, axisWidth, state.manualRange)
            drawMarks(data, state.shown(data.drawings), plot, style, measurer)
        }
        Canvas(Modifier.fillMaxSize()) {
            if (data.candles.isEmpty()) return@Canvas
            val plot = chartPlot(data, viewport(), size, axisWidth, state.manualRange)
            val drawings = state.shown(data.drawings)
            val finger = state.finger
            drawTouchLayer(drawings, data.looks, state.newPoint, editor, plot, style, measurer)
            state.crosshair?.let { it.copy(index = it.index - data.origin) }
                ?.let { plot.fractionOf(it, size) }
                ?.let { drawCrosshair(it, data, plot, style, measurer) }
            if (finger != null) {
                state.target?.let { drawFingerPrice(it.price, plot, style, measurer) }
                if (style.options.showsLoupe) {
                    drawLoupe(finger, plot, style) {
                        drawBase(data, plot, style, measurer)
                        drawMarks(data, drawings, plot, style, measurer)
                        drawTouchLayer(drawings, data.looks, state.newPoint, editor, plot, style, measurer)
                    }
                }
            }
        }
        val marked = state.crosshair?.price?.takeIf { it > 0 }
        if (onAddAlert != null && marked != null) {
            // Der Finger trifft keinen Rappen genau, darum gilt der Kurs, den die Preisspalte zeigt.
            val price = marked.roundToInt().toDouble()
            FilledTonalButton(
                onClick = {
                    state.crosshair = null
                    onAddAlert(price)
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(Spacing.s),
            ) { Text(stringResource(R.string.alert_at, NumberFormat.axisPrice(price))) }
        }
        if (state.manualRange != null) {
            TextButton(
                onClick = { state.manualRange = null },
                modifier = Modifier.align(Alignment.TopEnd),
            ) { Text(stringResource(R.string.chart_auto_scale)) }
        }
    }
}

/** Lage im Chart als Anteil. null, wenn die Kerze gerade nicht zu sehen ist, y unter 0 bei einem Preis ausserhalb. */
private fun Plot.fractionOf(anchor: Anchor, size: Size): Offset? =
    if (anchor.index in shown || anchor.index > shown.last && x(anchor.index) < area.right) {
        val y = if (anchor.price in range.low..range.high) y(anchor.price) / size.height else -1f
        Offset(x(anchor.index) / area.width, y)
    } else {
        null
    }

/** Übersetzt Berührungen in Ausschnitt, Massstab, Marken und Zeichnungen. */
private class ChartTouch(private val state: WorkspaceState, private val scope: CoroutineScope) : WorkspaceTouch {

    class Input(
        val data: ChartData,
        private val currentViewport: () -> ChartViewport,
        val onViewportChange: (ChartViewport) -> Unit,
        val axisWidth: Float,
        val editor: DrawingEditor?,
        val onDragLine: ((PriceLineKind, Double) -> Unit)?,
        val onTapPosition: ((positionId: String) -> Unit)?,
        val onResetTime: (() -> Unit)?,
    ) {
        val viewport: ChartViewport get() = currentViewport()
    }

    private var density: Density = Density(1f)
    private var doubleTapMillis = 0L
    private var size: () -> Size = { Size.Zero }
    private lateinit var latest: () -> Input
    private var vibrate: (HapticFeedbackType) -> Unit = {}
    private var lastAxisTap = 0L
    private var lastTimeTap = 0L
    private var lastTick = 0L

    /** Schwung nach dem Loslassen. */
    private var fling: Job? = null

    /** Dieser Finger hat nur den Schwung angehalten. */
    private var hasStoppedFling = false

    /** Beginn einer Verschiebung: die Zeichnung, wie sie war, und der Punkt unter dem Finger. */
    private var original: Drawing? = null
    private var startedAt = Offset.Zero

    fun connect(
        density: Density,
        doubleTapMillis: Long,
        size: () -> Size,
        latest: () -> Input,
        vibrate: (HapticFeedbackType) -> Unit,
    ) {
        this.density = density
        this.doubleTapMillis = doubleTapMillis
        this.size = size
        this.latest = latest
        this.vibrate = vibrate
    }

    private fun plot(): Plot = with(latest()) {
        density.chartPlot(data, viewport, size(), axisWidth, state.manualRange)
    }

    private fun reach(type: PointerType) =
        with(density) { (if (type == PointerType.Stylus) StylusReach else FingerReach).toPx() }

    /** Die gewählte Zeichnung, sofern sie sich verschieben lässt. */
    private fun movable(): Drawing? = latest().run {
        if (editor?.isLocked == true) null else data.drawings.find { it.id == editor?.selectedId }
    }

    /** Nächste Marke unter dem Finger, für die [matches] gilt. */
    private fun lineAt(at: Offset, type: PointerType, matches: (PriceLine) -> Boolean): PriceLine? {
        val plot = plot()
        return latest().data.lines.filter(matches)
            .minByOrNull { abs(plot.y(it.price) - at.y) }
            ?.takeIf { abs(plot.y(it.price) - at.y) < reach(type) }
    }

    /** Spürbar einrasten, aber nie als Dauerbrummen. */
    private fun tick() {
        val now = SystemClock.uptimeMillis()
        if (now - lastTick < TICK_MS) return
        lastTick = now
        vibrate(HapticFeedbackType.SegmentTick)
    }

    /** Meldet, wenn der Magnet den Punkt neu an einen Kurs gezogen hat. */
    private fun tickIfSnapped(target: Anchor, at: Offset, plot: Plot) {
        val isSnapped = target.price != plot.anchorAt(at.x / plot.area.width, at.y).price
        if (isSnapped && target != state.target) tick()
    }

    private fun dragLine(kind: PriceLineKind, price: Double, input: Input) {
        val old = input.data.lines.find { it.kind == kind }?.price
        val crossed = input.data.lines.filter { it.kind == PriceLineKind.ENTRY || it.kind == PriceLineKind.LIQUIDATION }
            .any { it.kind != kind && old != null && (old > it.price) != (price > it.price) }
        if (crossed) tick()
        input.onDragLine?.invoke(kind, price)
    }

    private fun isTimeAxis(at: Offset) = latest().data.let { data ->
        data.axis != null && at.y > size().height - with(density) { timeAxisHeight(data) }
    }

    private fun isAxis(at: Offset) = at.x > size().width - latest().axisWidth

    private fun anchorAt(at: Offset, plot: Plot): Anchor {
        val input = latest()
        val anchor = plot.anchorAt(at.x / plot.area.width, at.y)
        val inside = anchor.copy(index = anchor.index.coerceIn(0, input.data.total - 1))
        val reach = with(density) { MagnetReach.toPx() } / plot.area.height * (plot.range.high - plot.range.low)
        return inside.snapped(input.data.candles, input.editor?.magnet ?: Magnet.OFF, reach)
    }

    override fun grabAt(at: Offset, type: PointerType): Grab {
        val input = latest()
        hasStoppedFling = fling?.isActive == true
        fling?.cancel()
        if (input.data.candles.isEmpty()) return Grab.Chart
        if (isAxis(at)) return Grab.PriceAxis
        if (input.editor?.tool != null) return Grab.NewPoint
        val plot = plot()
        val reach = reach(type)
        val selected = movable()
        selected?.let { plot.handleAt(at, it, reach) }?.let { return Grab.Handle(it) }
        val line = if (input.onDragLine == null) null else lineAt(at, type) { it.canDrag }
        if (line != null) return Grab.Line(line.kind)
        if (selected != null && plot.drawingsAt(at, listOf(selected), reach, input.data.looks).isNotEmpty()) return Grab.Body
        return Grab.Chart
    }

    override fun onStart(grab: Grab, at: Offset) {
        original = movable()
        startedAt = at
        when (grab) {
            Grab.NewPoint -> {
                state.crosshair = null
                onDrag(grab, at, Offset.Zero)
            }
            Grab.Crosshair -> {
                vibrate(HapticFeedbackType.LongPress)
                onDrag(grab, at, Offset.Zero)
            }
            else -> Unit
        }
    }

    override fun onDrag(grab: Grab, at: Offset, moved: Offset) {
        val input = latest()
        if (input.data.candles.isEmpty()) return
        val now = plot()
        when (grab) {
            Grab.Chart -> {
                input.onViewportChange(input.viewport.panBy(-moved.x / now.candleWidth, input.data.total))
                // Ein Massstab von Hand gilt erst, wenn jemand die Achse angefasst hat.
                if (state.manualRange != null) {
                    state.manualRange = now.range.movedBy(now.price(0f) - now.price(moved.y))
                }
            }
            Grab.PriceAxis ->
                state.manualRange = now.range.scaledBy(exp(moved.y / size().height * AXIS_SPEED).toDouble())
            Grab.NewPoint -> {
                state.finger = at
                val target = anchorAt(at, now)
                tickIfSnapped(target, at, now)
                state.newPoint = target
                state.target = target
            }
            Grab.Crosshair -> {
                val index = now.viewport.indexAt(at.x / now.area.width).coerceIn(0, input.data.total - 1)
                state.crosshair = Anchor(index + input.data.origin, now.price(at.y.coerceIn(now.area.top, now.area.bottom)))
            }
            is Grab.Line -> dragLine(grab.kind, now.price(at.y), input)
            is Grab.Handle -> {
                state.finger = at
                val target = anchorAt(at, now)
                tickIfSnapped(target, at, now)
                state.target = target
                original?.withPoint(grab.index, target)?.let { state.edit(it, input.data.drawings) }
            }
            Grab.Body -> {
                val candles = ((at.x - startedAt.x) / now.candleWidth).roundToInt()
                val price = now.price(at.y) - now.price(startedAt.y)
                original?.movedBy(candles, price, input.data.total)?.let { state.edit(it, input.data.drawings) }
            }
        }
    }

    /** Läuft wie eine Liste in Android aus und hält am Rand. */
    private fun startFling(velocity: Float) {
        val decay = splineBasedDecay<Float>(density)
        // Der Schwung gehört zum Finger und bleibt darum auch bei abgeschalteten Animationen.
        fling = scope.launch(FullMotion) {
            var last = 0f
            AnimationState(0f, velocity).animateDecay(decay) {
                val input = latest()
                val before = input.viewport
                val after = before.panBy(-(value - last) / plot().candleWidth, input.data.total)
                last = value
                input.onViewportChange(after)
                if (after == before && value != 0f) cancelAnimation()
            }
        }
    }

    override fun onEnd(grab: Grab, velocity: Offset) {
        val input = latest()
        val point = state.newPoint
        val changed = original?.id?.let { id -> state.shown(input.data.drawings).find { it.id == id } }
        state.finger = null
        state.newPoint = null
        state.target = null
        when (grab) {
            Grab.NewPoint -> if (point != null) input.editor?.onPoint?.invoke(point)
            Grab.Body, is Grab.Handle ->
                if (changed == null || changed == original) {
                    state.stopEditing()
                } else {
                    input.editor?.onChange?.invoke(changed.id, changed.points)
                }
            Grab.Chart -> if (input.data.candles.isNotEmpty()) startFling(velocity.x)
            else -> Unit
        }
    }

    override fun onCancel(grab: Grab) {
        state.finger = null
        state.crosshair = null
        state.newPoint = null
        state.target = null
        if (grab == Grab.Body || grab is Grab.Handle) state.stopEditing()
    }

    override fun onTap(at: Offset, type: PointerType) {
        if (hasStoppedFling) return
        val input = latest()
        if (isAxis(at)) {
            val now = SystemClock.uptimeMillis()
            if (now - lastAxisTap < doubleTapMillis) state.manualRange = null
            lastAxisTap = now
        } else if (isTimeAxis(at)) {
            val now = SystemClock.uptimeMillis()
            if (now - lastTimeTap < doubleTapMillis) input.onResetTime?.invoke()
            lastTimeTap = now
        } else if (state.crosshair != null) {
            state.crosshair = null
        } else if (input.data.candles.isNotEmpty()) {
            val hit = plot().drawingsAt(at, input.data.drawings, reach(type), input.data.looks)
                .after(input.editor?.selectedId)
            // Eine Zeichnung geht vor. Sie ist kürzer als eine Marke, die über die ganze Breite reicht.
            val line = if (hit == null) lineAt(at, type) { it.positionId != null } else null
            if (hit != null || line != null) vibrate(HapticFeedbackType.LongPress)
            line?.positionId?.let { input.onTapPosition?.invoke(it) } ?: input.editor?.onSelect?.invoke(hit?.id)
        }
    }

    override fun onPinch(zoom: Float, center: Offset, moved: Offset) {
        val input = latest()
        val plot = plot()
        val focus = (center.x / plot.area.width).coerceIn(0f, 1f)
        input.onViewportChange(
            input.viewport.zoomBy(zoom, focus, input.data.total).panBy(-moved.x / plot.candleWidth, input.data.total),
        )
    }
}
