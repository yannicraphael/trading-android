package ch.privat.chartcraft.data.user

import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingTool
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
    val points = try {
        Json.decodeFromString<List<TimePoint>>(anchorsJson)
    } catch (_: SerializationException) {
        return null
    }
    return tool.create(id, points.map { Anchor(indexAt(it.time), it.price) })
}
