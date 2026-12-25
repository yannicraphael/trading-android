package ch.privat.chartcraft.ui.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.fibLevels
import ch.privat.chartcraft.domain.points
import kotlin.math.max
import kotlin.math.min

/** Linie von einem Punkt zum anderen in Bildpunkten. */
internal data class Segment(val from: Offset, val to: Offset) {
    /** Abstand zum nächsten Punkt der Strecke. */
    fun distanceTo(at: Offset): Float {
        val line = to - from
        val length = line.getDistanceSquared()
        if (length == 0f) return (at - from).getDistance()
        val share = (((at.x - from.x) * line.x + (at.y - from.y) * line.y) / length).coerceIn(0f, 1f)
        return (at - (from + line * share)).getDistance()
    }
}

/** Läuft vom linken der zwei Punkte durch den anderen bis zum rechten Rand. */
internal fun Plot.ray(a: Offset, b: Offset): Segment {
    val (from, to) = if (a.x <= b.x) a to b else b to a
    if (to.x >= area.right || to.x == from.x) return Segment(from, to)
    return Segment(from, Offset(area.right, from.y + (to.y - from.y) * (area.right - from.x) / (to.x - from.x)))
}

internal fun Plot.level(price: Double) = Segment(Offset(area.left, y(price)), Offset(area.right, y(price)))

/** Trendlinie und Parallele. Deren Abstand ist senkrecht an der Stelle des dritten Punkts gemessen. */
internal fun Plot.channel(channel: Drawing.Channel): List<Segment> {
    val (a, b, c) = channel.points.map(::point)
    val shift = Offset(0f, c.y - (a.y + (b.y - a.y) * (c.x - a.x) / (b.x - a.x)))
    return listOf(ray(a, b), ray(a + shift, b + shift))
}

internal fun box(a: Offset, b: Offset) = Rect(min(a.x, b.x), min(a.y, b.y), max(a.x, b.x), max(a.y, b.y))

/** Alle sichtbaren Linien einer Zeichnung, an denen man sie antippen kann. */
private fun Plot.segments(drawing: Drawing): List<Segment> {
    val points = drawing.points.map(::point)
    return when (drawing) {
        is Drawing.HorizontalLine -> listOf(level(drawing.price))
        is Drawing.Ray -> listOf(ray(points[0], points[1]))
        is Drawing.Channel -> channel(drawing)
        is Drawing.TrendLine, is Drawing.Rectangle, is Drawing.Measure -> listOf(Segment(points[0], points[1]))
        is Drawing.Zone, is Drawing.Mark -> emptyList()
        else -> points.zipWithNext(::Segment) + drawing.fibLevels().map { level(it.price) }
    }
}

/** 0 im Innern einer Fläche. */
private fun Plot.distanceTo(drawing: Drawing, at: Offset): Float {
    if (drawing is Drawing.Rectangle || drawing is Drawing.Measure) {
        val box = box(point(drawing.points[0]), point(drawing.points[1]))
        return (at - Offset(at.x.coerceIn(box.left, box.right), at.y.coerceIn(box.top, box.bottom))).getDistance()
    }
    return segments(drawing).minOfOrNull { it.distanceTo(at) } ?: Float.MAX_VALUE
}

/** Zeichnung unter dem Finger. Linien gehen vor Flächen, sonst wäre eine Linie in einem Rechteck nicht erreichbar. */
internal fun Plot.drawingAt(at: Offset, drawings: List<Drawing>, reach: Float): Drawing? {
    val (areas, lines) = drawings.partition { it is Drawing.Rectangle || it is Drawing.Measure }
    // Bei gleichem Abstand gewinnt die zuletzt gezeichnete, sie liegt oben.
    return listOf(lines, areas).firstNotNullOfOrNull { group ->
        group.asReversed().minByOrNull { distanceTo(it, at) }?.takeIf { distanceTo(it, at) <= reach }
    }
}

/** Lage der Griffe. Eine waagrechte Linie hat keinen eigenen Ort und bekommt ihren Griff in der Mitte. */
internal fun Plot.handles(drawing: Drawing): List<Offset> = when (drawing) {
    is Drawing.HorizontalLine -> listOf(Offset(area.center.x, y(drawing.price)))
    else -> drawing.points.map(::point)
}

internal fun Plot.handleAt(at: Offset, drawing: Drawing, reach: Float): Int? {
    val distances = handles(drawing).map { (it - at).getDistance() }
    return distances.indices.minByOrNull { distances[it] }?.takeIf { distances[it] <= reach }
}
