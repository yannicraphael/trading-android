package ch.privat.chartcraft.domain

import kotlin.math.abs
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private const val MIN_PLAN_CANDLES = 3

/** Punkt im Chart. [index] ist die Nummer der Kerze ab 0. */
@Serializable
data class Anchor(val index: Int, val price: Double)

/** Zeichnung im Chart. Die Namen stehen so in den JSON-Dateien und dürfen nicht ändern. */
@Serializable
sealed interface Drawing {
    val id: String

    @Serializable
    @SerialName("TREND_LINE")
    data class TrendLine(override val id: String, val a: Anchor, val b: Anchor) : Drawing

    @Serializable
    @SerialName("HORIZONTAL_LINE")
    data class HorizontalLine(override val id: String, val price: Double) : Drawing

    @Serializable
    @SerialName("FIB_RETRACEMENT")
    data class FibRetracement(override val id: String, val start: Anchor, val end: Anchor) : Drawing

    /** Überschiessende Korrektur: dieselben Punkte wie beim Retracement, Niveaus über 100 %. */
    @Serializable
    @SerialName("FIB_EXTENSION")
    data class FibExtension(override val id: String, val start: Anchor, val end: Anchor) : Drawing

    /** Ziel ab dem Ende der Korrektur [c]. */
    @Serializable
    @SerialName("FIB_PROJECTION")
    data class FibProjection(override val id: String, val a: Anchor, val b: Anchor, val c: Anchor) : Drawing

    /** Ziel ab dem Ende der Bewegung, ohne Rücksicht auf die Korrektur. */
    @Serializable
    @SerialName("FIB_EXPANSION")
    data class FibExpansion(override val id: String, val start: Anchor, val end: Anchor) : Drawing

    /** Linie, die über den zweiten Punkt hinaus weiterläuft. */
    @Serializable
    @SerialName("RAY")
    data class Ray(override val id: String, val a: Anchor, val b: Anchor) : Drawing

    /** Rechteck zwischen zwei gegenüberliegenden Ecken, zum Beispiel eine Unterstützungszone. */
    @Serializable
    @SerialName("RECTANGLE")
    data class Rectangle(override val id: String, val a: Anchor, val b: Anchor) : Drawing

    /** Trendlinie von [a] nach [b] und die Parallele dazu durch [c]. */
    @Serializable
    @SerialName("CHANNEL")
    data class Channel(override val id: String, val a: Anchor, val b: Anchor, val c: Anchor) : Drawing

    /** Abstand in Prozent, Preis und Kerzen. */
    @Serializable
    @SerialName("MEASURE")
    data class Measure(override val id: String, val a: Anchor, val b: Anchor) : Drawing

    /**
     * Trade-Plan vom Einstieg bis zum Ziel. Vom Stop-Loss zählt nur der Preis, er steht immer auf der Kerze des Einstiegs.
     */
    @Serializable
    @SerialName("PLAN")
    data class Plan(override val id: String, val entry: Anchor, val stop: Anchor, val target: Anchor) : Drawing {
        val direction: Direction get() = if (stop.price < entry.price) Direction.LONG else Direction.SHORT

        /** Letzte Kerze der Fläche. Sie behält eine Breite, damit sie sich antippen lässt. */
        val end: Int get() = maxOf(target.index, entry.index + MIN_PLAN_CANDLES)

        val riskReward: Double get() = abs(target.price - entry.price) / abs(entry.price - stop.price)
    }

    /** Beschrifteter Preisbereich, zum Beispiel ein Cluster. */
    @Serializable
    @SerialName("ZONE")
    data class Zone(override val id: String, val low: Double, val high: Double, val label: String) : Drawing

    /** Beschrifteter Punkt, zum Beispiel eine Elliott-Welle. */
    @Serializable
    @SerialName("MARK")
    data class Mark(override val id: String, val at: Anchor, val label: String, val above: Boolean) : Drawing
}

/** Niveaus einer Fibonacci-Zeichnung, bei allen anderen Zeichnungen leer. */
fun Drawing.fibLevels(ratios: List<Double> = tool?.ratios.orEmpty()): List<FibLevel> {
    val price: (Double) -> Double = when (this) {
        is Drawing.FibRetracement -> { ratio -> retracement(start.price, end.price, ratio) }
        is Drawing.FibExtension -> { ratio -> retracement(start.price, end.price, ratio) }
        is Drawing.FibProjection -> { ratio -> projection(a.price, b.price, c.price, ratio) }
        is Drawing.FibExpansion -> { ratio -> expansion(start.price, end.price, ratio) }
        else -> return emptyList()
    }
    return ratios.map { FibLevel(id, it, price(it)) }
}

/** Hat Fibonacci-Niveaus. */
val Drawing.hasLevels: Boolean get() = tool?.ratios?.isNotEmpty() == true

/** Punkte zum Anfassen in der Reihenfolge des Antippens. Leer bei Zonen und Marken, die niemand von Hand setzt. */
val Drawing.points: List<Anchor>
    get() = when (this) {
        is Drawing.TrendLine -> listOf(a, b)
        is Drawing.HorizontalLine -> listOf(Anchor(0, price))
        is Drawing.FibRetracement -> listOf(start, end)
        is Drawing.FibExtension -> listOf(start, end)
        is Drawing.FibProjection -> listOf(a, b, c)
        is Drawing.FibExpansion -> listOf(start, end)
        is Drawing.Ray -> listOf(a, b)
        is Drawing.Rectangle -> listOf(a, b)
        is Drawing.Channel -> listOf(a, b, c)
        is Drawing.Measure -> listOf(a, b)
        is Drawing.Plan -> listOf(entry, stop, target)
        is Drawing.Zone, is Drawing.Mark -> emptyList()
    }

val Drawing.tool: DrawingTool?
    get() = when (this) {
        is Drawing.TrendLine -> DrawingTool.TREND_LINE
        is Drawing.HorizontalLine -> DrawingTool.HORIZONTAL_LINE
        is Drawing.FibRetracement -> DrawingTool.FIB_RETRACEMENT
        is Drawing.FibExtension -> DrawingTool.FIB_EXTENSION
        is Drawing.FibProjection -> DrawingTool.FIB_PROJECTION
        is Drawing.FibExpansion -> DrawingTool.FIB_EXPANSION
        is Drawing.Ray -> DrawingTool.RAY
        is Drawing.Rectangle -> DrawingTool.RECTANGLE
        is Drawing.Channel -> DrawingTool.CHANNEL
        is Drawing.Measure -> DrawingTool.MEASURE
        is Drawing.Plan -> DrawingTool.PLAN
        is Drawing.Zone, is Drawing.Mark -> null
    }

/** Dieselbe Zeichnung an anderen Punkten oder null, wenn diese keine ergeben. */
fun Drawing.withPoints(at: List<Anchor>): Drawing? = tool?.create(id, at)

/** Verschiebt nur den Punkt [index]. */
fun Drawing.withPoint(index: Int, at: Anchor): Drawing? =
    withPoints(points.mapIndexed { i, point -> if (i == index) at else point })

/** Verschiebt die ganze Zeichnung. Kein Punkt verlässt dabei die Kerzen 0 bis [total]. */
fun Drawing.movedBy(candles: Int, price: Double, total: Int): Drawing? {
    val indices = points.map { it.index }
    if (indices.isEmpty()) return null
    val least = minOf(0, -indices.min())
    val most = maxOf(0, total - 1 - indices.max())
    val shift = if (this is Drawing.HorizontalLine) 0 else candles.coerceIn(least, most)
    return withPoints(points.map { Anchor(it.index + shift, it.price + price) })
}
