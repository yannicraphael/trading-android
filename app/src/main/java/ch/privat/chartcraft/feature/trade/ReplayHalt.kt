package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.data.content.CandleArchive
import ch.privat.chartcraft.data.user.SavedDrawing
import ch.privat.chartcraft.data.user.look
import ch.privat.chartcraft.data.user.toDrawing
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.LineExtension
import ch.privat.chartcraft.domain.toJson

private val HALTING_TOOLS = setOf(DrawingTool.TREND_LINE.name, DrawingTool.HORIZONTAL_LINE.name, DrawingTool.RAY.name)

/** Live prüft die App den Kurs nur, solange sie offen ist. Ein Alarm wäre dort nicht verlässlich. */
internal val SavedDrawing.canHalt: Boolean get() = replayId != null && tool in HALTING_TOOLS

/** Eine Trendlinie läuft dabei nach rechts weiter, sonst endete sie vor den nächsten Kerzen. */
internal fun SavedDrawing.withHalt(halts: Boolean): SavedDrawing {
    val style = look().style
    val isTooShort = tool == DrawingTool.TREND_LINE.name && style.extension == LineExtension.NONE
    val longer = if (halts && isTooShort) style.copy(extension = LineExtension.RIGHT).toJson() else styleJson
    return copy(haltsReplay = halts, styleJson = longer)
}

/**
 * Linie, an der das Replay bei der Kerze [index] anhält. Bewegt sich der Kurs danach entlang der Linie,
 * läuft es weiter. Erst wenn eine Kerze sie nicht mehr berührt, zählt die nächste Berührung wieder.
 */
internal fun CandleArchive.haltAt(index: Int, drawings: List<SavedDrawing>): SavedDrawing? = drawings.firstOrNull {
    if (!it.haltsReplay || !it.canHalt) return@firstOrNull false
    val line = it.toDrawing(::indexAt) ?: return@firstOrNull false
    val extension = it.look().style.extension
    touches(line, extension, index) && !touches(line, extension, index - 1)
}

/** Auch eine Kurslücke über die Linie hinweg ist eine Berührung. */
private fun CandleArchive.touches(line: Drawing, extension: LineExtension, index: Int): Boolean {
    if (index < 1) return false
    val price = line.priceAt(index, extension) ?: return false
    val before = candles[index - 1].close
    val candle = candles[index]
    return price in minOf(before, candle.low)..maxOf(before, candle.high)
}

/** Preis der Linie bei der Kerze [index] oder null, wo sie nicht gezeichnet ist. */
private fun Drawing.priceAt(index: Int, extension: LineExtension): Double? = when (this) {
    is Drawing.HorizontalLine -> price
    is Drawing.TrendLine -> {
        val (left, right) = listOf(a, b).sortedBy { it.index }
        val isDrawn = (index >= left.index || extension == LineExtension.BOTH) &&
            (index <= right.index || extension != LineExtension.NONE)
        if (isDrawn) priceBetween(left, right, index) else null
    }
    is Drawing.Ray -> {
        val isDrawn = if (b.index > a.index) index >= a.index else index <= a.index
        if (isDrawn) priceBetween(a, b, index) else null
    }
    else -> null
}

/** null bei einer senkrechten Linie. */
private fun priceBetween(a: Anchor, b: Anchor, index: Int): Double? =
    if (a.index == b.index) null else a.price + (b.price - a.price) * (index - a.index) / (b.index - a.index)
