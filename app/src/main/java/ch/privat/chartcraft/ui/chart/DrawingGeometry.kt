package ch.privat.chartcraft.ui.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingLook
import ch.privat.chartcraft.domain.FibLevel
import ch.privat.chartcraft.domain.LineExtension
import ch.privat.chartcraft.domain.fibLevels
import ch.privat.chartcraft.domain.points
import ch.privat.chartcraft.domain.ratiosOf
import ch.privat.chartcraft.domain.tool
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

/** Trendlinie, die je nach Einstellung über ihre Punkte hinausläuft. */
internal fun Plot.trendLine(line: Drawing.TrendLine, extension: LineExtension): Segment {
    val (a, b) = listOf(line.a, line.b).sortedBy { it.index }.map(::point)
    val right = if (extension == LineExtension.NONE) Segment(a, b) else ray(a, b)
    if (extension != LineExtension.BOTH || a.x <= area.left || a.x == b.x) return right
    return right.copy(from = Offset(area.left, a.y - (b.y - a.y) * (a.x - area.left) / (b.x - a.x)))
}

internal fun Plot.level(price: Double, from: Float = area.left) =
    Segment(Offset(from, y(price)), Offset(area.right, y(price)))

/** Im Arbeits-Chart beginnen Niveaus beim ersten Punkt, damit sie ältere Kerzen nicht durchstreichen. */
internal fun Plot.levelStart(drawing: Drawing): Float =
    drawing.points.minOf { x(it.index) }.coerceIn(area.left, area.right)

internal fun Drawing.shownLevels(look: DrawingLook?): List<FibLevel> {
    val style = look?.style ?: return fibLevels()
    return fibLevels(tool?.let(style::ratiosOf).orEmpty().filter { it !in style.hiddenRatios })
}

/** Trendlinie und Parallele. Deren Abstand ist senkrecht an der Stelle des dritten Punkts gemessen. */
internal fun Plot.channel(channel: Drawing.Channel): List<Segment> {
    val (a, b, c) = channel.points.map(::point)
    val shift = Offset(0f, c.y - (a.y + (b.y - a.y) * (c.x - a.x) / (b.x - a.x)))
    return listOf(ray(a, b), ray(a + shift, b + shift))
}

internal fun box(a: Offset, b: Offset) = Rect(min(a.x, b.x), min(a.y, b.y), max(a.x, b.x), max(a.y, b.y))

/** Fläche einer Zeichnung oder null, wenn sie nur aus Linien besteht. */
internal fun Plot.areaOf(drawing: Drawing): Rect? = when (drawing) {
    is Drawing.Rectangle -> box(point(drawing.a), point(drawing.b))
    is Drawing.Measure -> box(point(drawing.a), point(drawing.b))
    is Drawing.Plan -> box(point(drawing.stop), point(drawing.target.copy(index = drawing.end)))
    else -> null
}

private val Rect.edges: List<Segment>
    get() = listOf(topLeft, topRight, bottomRight, bottomLeft, topLeft).zipWithNext(::Segment)

/** Alle sichtbaren Linien einer Zeichnung, an denen man sie antippen kann. */
internal fun Plot.segments(drawing: Drawing, look: DrawingLook?): List<Segment> {
    val points = drawing.points.map(::point)
    return when (drawing) {
        is Drawing.HorizontalLine -> listOf(level(drawing.price))
        is Drawing.Ray -> listOf(ray(points[0], points[1]))
        is Drawing.Channel -> channel(drawing)
        is Drawing.TrendLine -> listOf(trendLine(drawing, look?.style?.extension ?: LineExtension.NONE))
        is Drawing.Rectangle, is Drawing.Measure, is Drawing.Plan -> areaOf(drawing)?.edges.orEmpty()
        is Drawing.Zone, is Drawing.Mark -> emptyList()
        else -> points.zipWithNext(::Segment) + drawing.shownLevels(look).map { level(it.price, levelStart(drawing)) }
    }
}

/** 0 im Innern einer Fläche. */
private fun Plot.distanceTo(drawing: Drawing, at: Offset, look: DrawingLook?): Float {
    areaOf(drawing)?.let { box ->
        return (at - Offset(at.x.coerceIn(box.left, box.right), at.y.coerceIn(box.top, box.bottom))).getDistance()
    }
    return segments(drawing, look).minOfOrNull { it.distanceTo(at) } ?: Float.MAX_VALUE
}

/**
 * Alle Zeichnungen unter dem Finger, die nächste zuerst. Linien gehen vor Flächen, sonst wäre eine Linie in einem
 * Rechteck nicht erreichbar. Bei gleichem Abstand gewinnt die zuletzt gezeichnete, sie liegt oben.
 */
internal fun Plot.drawingsAt(
    at: Offset,
    drawings: List<Drawing>,
    reach: Float,
    looks: Map<String, DrawingLook> = emptyMap(),
): List<Drawing> {
    val near = drawings.asReversed()
        .map { it to distanceTo(it, at, looks[it.id]) }
        .filter { (_, distance) -> distance <= reach }
        .sortedBy { (_, distance) -> distance }
        .map { (drawing, _) -> drawing }
    val (areas, lines) = near.partition { areaOf(it) != null }
    return lines + areas
}

/** Nochmals antippen wählt die nächste darunter, nach der untersten wieder die erste. */
internal fun List<Drawing>.after(selectedId: String?): Drawing? =
    getOrNull(indexOfFirst { it.id == selectedId } + 1) ?: firstOrNull()

/** Lage der Griffe. Eine waagrechte Linie hat keinen eigenen Ort und bekommt ihren Griff in der Mitte. */
internal fun Plot.handles(drawing: Drawing): List<Offset> = when (drawing) {
    is Drawing.HorizontalLine -> listOf(Offset(area.center.x, y(drawing.price)))
    // Jeder Preis hat seinen Griff an einer anderen Stelle, damit sie sich auch bei engem Stop-Loss nicht überdecken.
    is Drawing.Plan -> {
        val end = drawing.target.copy(index = drawing.end)
        listOf(point(drawing.entry), Offset((x(drawing.entry.index) + x(end.index)) / 2, y(drawing.stop.price)), point(end))
    }
    else -> drawing.points.map(::point)
}

internal fun Plot.handleAt(at: Offset, drawing: Drawing, reach: Float): Int? {
    val distances = handles(drawing).map { (it - at).getDistance() }
    return distances.indices.minByOrNull { distances[it] }?.takeIf { distances[it] <= reach }
}
