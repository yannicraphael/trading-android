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
 * Meldung, falls das Replay bei der Kerze [index] an einer Linie anhält. Bewegt sich der Kurs danach entlang der Linie,
 * läuft es weiter. Erst wenn eine Kerze sie nicht mehr berührt, zählt die nächste Berührung wieder.
 */
internal fun CandleArchive.haltAt(index: Int, drawings: List<SavedDrawing>): TradeNotice.Halted? =
    drawings.firstNotNullOfOrNull {
        if (!it.haltsReplay || !it.canHalt) return@firstNotNullOfOrNull null
        val line = it.toDrawing(::indexAt) ?: return@firstNotNullOfOrNull null
        val extension = it.look().style.extension
        val price = touchedPrice(line, extension, index)
        if (price == null || touchedPrice(line, extension, index - 1) != null) return@firstNotNullOfOrNull null
        TradeNotice.Halted(it.label, it.tool, price)
    }

/** Preis der Linie, falls die Kerze sie berührt. Auch eine Kurslücke über die Linie hinweg ist eine Berührung. */
private fun CandleArchive.touchedPrice(line: Drawing, extension: LineExtension, index: Int): Double? {
    if (index < 1) return null
    val before = candles[index - 1].close
    val candle = candles[index]
    return line.priceAt(index, extension)?.takeIf { it in minOf(before, candle.low)..maxOf(before, candle.high) }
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
