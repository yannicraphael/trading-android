package ch.privat.chartcraft.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
fun Drawing.fibLevels(): List<FibLevel> = when (this) {
    is Drawing.FibRetracement ->
        RETRACEMENT_RATIOS.map { FibLevel(id, it, retracement(start.price, end.price, it)) }
    is Drawing.FibExtension ->
        EXTENSION_RATIOS.map { FibLevel(id, it, retracement(start.price, end.price, it)) }
    is Drawing.FibProjection ->
        PROJECTION_RATIOS.map { FibLevel(id, it, projection(a.price, b.price, c.price, it)) }
    is Drawing.FibExpansion ->
        EXPANSION_RATIOS.map { FibLevel(id, it, expansion(start.price, end.price, it)) }
    else -> emptyList()
}
