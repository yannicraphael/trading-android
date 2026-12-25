package ch.privat.chartcraft.data.user

import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingLook
import ch.privat.chartcraft.domain.DrawingStyle
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.drawingStyle
import ch.privat.chartcraft.domain.factoryStyle
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Punkt einer Zeichnung an einer Zeit in UTC-Millisekunden statt an einer Kerzennummer. */
@Serializable
data class TimePoint(val time: Long, val price: Double)

internal fun List<TimePoint>.toJson(): String = Json.encodeToString(this)

/** null bei einer Zeichnung aus einer neueren App-Version. Sie bleibt gespeichert, wird aber nicht angezeigt. */
fun SavedDrawing.toDrawing(indexAt: (time: Long) -> Int): Drawing? {
    val tool = DrawingTool.entries.find { it.name == tool } ?: return null
    val points = timePoints() ?: return null
    return tool.create(id, points.map { Anchor(indexAt(it.time), it.price) })
}

/** Eigenes Aussehen oder die Vorgabe des Werkzeugs. */
fun SavedDrawing.look(): DrawingLook {
    val factory = DrawingTool.entries.find { it.name == tool }?.factoryStyle ?: DrawingStyle()
    return DrawingLook(drawingStyle(styleJson) ?: factory, label.orEmpty())
}

private fun SavedDrawing.timePoints(): List<TimePoint>? = try {
    Json.decodeFromString<List<TimePoint>>(anchorsJson)
} catch (_: SerializationException) {
    null
}

/**
 * Dieselbe Zeichnung an neuen Punkten. Ein Punkt, der auf seiner Kerze bleibt, behält seine genaue Zeit.
 * Sonst verschöbe ihn eine Änderung im Tageschart auf den Anfang des Tages.
 */
fun SavedDrawing.movedTo(
    points: List<Anchor>,
    indexAt: (time: Long) -> Int,
    timeAt: (index: Int) -> Long,
): SavedDrawing {
    val old = timePoints().orEmpty()
    val keepsTime = tool == DrawingTool.HORIZONTAL_LINE.name
    val moved = points.mapIndexed { index, point ->
        val time = old.getOrNull(index)?.time?.takeIf { keepsTime || indexAt(it) == point.index }
        TimePoint(time ?: timeAt(point.index), point.price)
    }
    return copy(anchorsJson = moved.toJson())
}

/** Rechnet die Punkte von Franken in Dollar um. [rate] ist der Wert eines Dollars in Franken. */
fun SavedDrawing.inDollars(rate: Double): SavedDrawing = copy(
    anchorsJson = timePoints()?.map { it.copy(price = it.price / rate) }?.toJson() ?: anchorsJson,
    inDollars = true,
)
