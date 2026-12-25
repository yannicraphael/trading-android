package ch.privat.chartcraft.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Längster eigener Text an einer Zeichnung. */
const val MAX_LABEL_LENGTH = 40

val LINE_WIDTHS = listOf(1, 2, 3, 4)
val FILL_PERCENTS = listOf(0, 10, 20, 30)

/** Grün und Rot fehlen, sie bedeuten in der App Long und Short. Die Namen stehen so in der Datenbank. */
enum class DrawingColor { BLUE, CYAN, AMBER, ORANGE, PINK, BROWN, GREY, CONTRAST }

enum class LineDash { SOLID, DASHED, DOTTED }

/** Wohin eine Trendlinie über ihre Punkte hinaus weiterläuft. */
enum class LineExtension { NONE, RIGHT, BOTH }

/** Aussehen einer Zeichnung. Neue Felder brauchen eine Vorgabe, sonst sind gespeicherte nicht mehr lesbar. */
@Serializable
data class DrawingStyle(
    /** null ist die Farbe des Werkzeugs. */
    val color: DrawingColor? = null,
    /** Stärke in dp. */
    val width: Int = 2,
    val dash: LineDash = LineDash.SOLID,
    /** Deckkraft der Fläche in Prozent. */
    val fill: Int = 20,
    val extension: LineExtension = LineExtension.NONE,
    val showsPrice: Boolean = false,
    /** Ausgeblendete Fibonacci-Niveaus. */
    val hiddenRatios: Set<Double> = emptySet(),
    /** Selbst ergänzte Fibonacci-Niveaus. */
    val extraRatios: Set<Double> = emptySet(),
)

/** Alles, was an einer Zeichnung neben ihren Punkten zu sehen ist. */
data class DrawingLook(val style: DrawingStyle = DrawingStyle(), val label: String = "")

/** Vorgabe der App. An einer waagrechten Linie ist der Preis das Wichtigste, darum steht er dort dabei. */
val DrawingTool.factoryStyle: DrawingStyle
    get() = DrawingStyle(showsPrice = this == DrawingTool.HORIZONTAL_LINE)

/** Verhältnisse aller Niveaus, bei anderen Werkzeugen leer. */
val DrawingTool.ratios: List<Double>
    get() = when (this) {
        DrawingTool.FIB_RETRACEMENT -> RETRACEMENT_RATIOS
        DrawingTool.FIB_EXTENSION -> EXTENSION_RATIOS
        DrawingTool.FIB_PROJECTION -> PROJECTION_RATIOS
        DrawingTool.FIB_EXPANSION -> EXPANSION_RATIOS
        else -> emptyList()
    }

/** Niveaus des Werkzeugs und die eigenen, der Grösse nach. */
fun DrawingStyle.ratiosOf(tool: DrawingTool): List<Double> =
    if (tool.ratios.isEmpty()) emptyList() else (tool.ratios + extraRatios).distinct().sorted()

/** Höchstes eigenes Niveau in Prozent. */
private const val MAX_RATIO_PERCENT = 1000.0

/** Verhältnis zu einer Eingabe in Prozent oder null, wenn sie nicht gilt oder es das Niveau schon gibt. */
fun DrawingStyle.newRatio(percent: String, tool: DrawingTool): Double? =
    NumberFormat.parsePrice(percent)
        ?.takeIf { it in 0.0..MAX_RATIO_PERCENT }
        // Angezeigt wird eine Stelle, darum gibt es auch nur eine.
        ?.let { Math.round(it * 10) / 1000.0 }
        ?.takeIf { it !in ratiosOf(tool) }

/** Bei «Messen» und beim Trade-Plan zeigt die Farbe Gewinn oder Verlust, darum lässt sie sich nicht wählen. */
val DrawingTool.hasStyle: Boolean get() = this != DrawingTool.MEASURE && this != DrawingTool.PLAN
val DrawingTool.hasFill: Boolean get() = this == DrawingTool.RECTANGLE || this == DrawingTool.CHANNEL
val DrawingTool.hasExtension: Boolean get() = this == DrawingTool.TREND_LINE
val DrawingTool.hasLabel: Boolean
    get() = this in listOf(
        DrawingTool.TREND_LINE, DrawingTool.HORIZONTAL_LINE, DrawingTool.RAY, DrawingTool.RECTANGLE,
    )

private val StyleJson = Json {
    // Was eine neuere App-Version kennt und diese nicht, fällt auf die Vorgabe zurück.
    ignoreUnknownKeys = true
    coerceInputValues = true
}

fun DrawingStyle.toJson(): String = StyleJson.encodeToString(this)

/** null, wenn [json] fehlt oder nicht lesbar ist. */
fun drawingStyle(json: String?): DrawingStyle? = try {
    json?.let { StyleJson.decodeFromString<DrawingStyle>(it) }
} catch (_: SerializationException) {
    null
}
