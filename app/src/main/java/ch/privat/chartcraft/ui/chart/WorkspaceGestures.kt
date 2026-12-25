package ch.privat.chartcraft.ui.chart

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange

/** Was der Finger beim Aufsetzen gegriffen hat. */
internal sealed interface Grab {
    data object Chart : Grab
    data object PriceAxis : Grab

    /** Setzt den nächsten Punkt einer Zeichnung. */
    data object NewPoint : Grab
    data object Crosshair : Grab
    data class Line(val kind: PriceLineKind) : Grab
    data class Handle(val index: Int) : Grab

    /** Die ganze gewählte Zeichnung. */
    data object Body : Grab
}

internal interface WorkspaceTouch {
    fun grabAt(at: Offset, type: PointerType): Grab
    fun onStart(grab: Grab, at: Offset)
    fun onDrag(grab: Grab, at: Offset, moved: Offset)

    /** [velocity] in Bildpunkten pro Sekunde. */
    fun onEnd(grab: Grab, velocity: Offset)

    /** Ein zweiter Finger oder das System hat übernommen. Nichts davon wird gespeichert. */
    fun onCancel(grab: Grab)
    fun onTap(at: Offset, type: PointerType)
    fun onPinch(zoom: Float, center: Offset, moved: Offset)
}

/**
 * Ein einziger Empfänger für alle Berührungen im Arbeits-Chart. Mehrere nebeneinander nähmen sich die Finger weg.
 * Reihenfolge: zwei Finger, dann was unter dem Finger liegt, zuletzt der Ausschnitt.
 */
internal suspend fun PointerInputScope.detectWorkspaceTouch(touch: WorkspaceTouch) = awaitEachGesture {
    val down = awaitFirstDown()
    down.consume()
    var grab = touch.grabAt(down.position, down.type)
    var isDragging = grab == Grab.NewPoint
    var isPinching = false
    var isLifted = false
    if (isDragging) touch.onStart(grab, down.position)
    var last = down
    val tracker = VelocityTracker().apply { addPointerInputChange(down) }
    while (true) {
        val wait = viewConfiguration.longPressTimeoutMillis - (last.uptimeMillis - down.uptimeMillis)
        val event = when {
            isDragging || isPinching -> awaitPointerEvent()
            wait <= 0 -> null
            else -> withTimeoutOrNull(wait) { awaitPointerEvent() }
        }
        if (event == null) {
            grab = Grab.Crosshair
            isDragging = true
            touch.onStart(grab, last.position)
            continue
        }
        val pressed = event.changes.filter { it.pressed }
        if (pressed.size >= 2) {
            if (!isPinching && isDragging) touch.onCancel(grab)
            isPinching = true
            touch.onPinch(event.calculateZoom(), event.calculateCentroid(), event.calculatePan())
        }
        val change = event.changes.find { it.id == down.id }
        if (!isPinching && change != null) {
            // Hat das System die Berührung übernommen, etwa für die Zurück-Geste, gilt sie hier nicht mehr.
            if (change.isConsumed) break
            isLifted = !change.pressed
            tracker.addPointerInputChange(change)
            if (!isDragging && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                isDragging = true
                touch.onStart(grab, down.position)
            }
            if (isDragging && change.position != last.position) {
                touch.onDrag(grab, change.position, change.position - last.position)
            }
            last = change
        }
        event.changes.forEach { it.consume() }
        if (pressed.isEmpty()) break
    }
    when {
        isPinching -> Unit
        !isLifted -> if (isDragging) touch.onCancel(grab)
        isDragging -> touch.onEnd(grab, tracker.calculateVelocity().let { Offset(it.x, it.y) })
        else -> touch.onTap(down.position, down.type)
    }
}
