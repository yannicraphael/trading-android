package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.data.content.CandleArchive
import ch.privat.chartcraft.data.market.ChartRange
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.ui.chart.ChartData
import ch.privat.chartcraft.ui.chart.ChartViewport
import ch.privat.chartcraft.ui.chart.PriceLine
import ch.privat.chartcraft.ui.chart.PriceLineKind
import ch.privat.chartcraft.ui.chart.TimeAxis
import java.time.ZoneId
import java.time.ZoneOffset

/** So viele Kerzen zeigt die Rückschau vor dem Einstieg und nach dem Ausstieg. */
private const val BEFORE = 40
private const val AFTER = 20

/** Dauert ein Trade länger, passt er nur mit Tageskerzen auf den Bildschirm. */
private const val MAX_SHORT_CANDLES = 120

private const val DAY_MS = 24 * 60 * 60 * 1_000L

/**
 * Verlauf rund um einen Trade aus dem Replay. [known] ist die letzte aufgedeckte Kerze, solange dessen Replay noch läuft.
 * Spätere Kerzen fehlen dann, sonst sähe man die Zukunft.
 */
internal fun CandleArchive.around(position: Position, known: Int?): PriceSeries {
    // Eine offene Position ist genau bis zu diesem Zeitpunkt geprüft.
    val end = indexAt((position.closedAt ?: position.checkedUntil) - 1)
    val zoom = if (end - indexAt(position.openedAt - 1) > MAX_SHORT_CANDLES) Timeframe.D1 else Timeframe.H4
    val last = when {
        known != null -> minOf(end + AFTER * zoom.candles, known)
        position.closedAt == null -> end
        else -> end + AFTER * zoom.candles
    }
    return seriesUntil(last.coerceAtMost(candles.lastIndex), zoom)
}

/** Kleinster Zeitraum, der einen Live-Trade ganz zeigt. null, wenn er zu weit zurückliegt. */
internal fun rangeFor(openedAt: Long, now: Long): ChartRange? = when ((now - openedAt) / DAY_MS) {
    in Long.MIN_VALUE..0L -> ChartRange.DAY
    in 1L..6L -> ChartRange.WEEK
    in 7L..29L -> ChartRange.MONTH
    in 30L..364L -> ChartRange.YEAR
    else -> null
}

/** Kerze, in der [time] liegt. Ein Kauf zum Schlusskurs gehört noch zur alten Kerze. */
private fun PriceSeries.candleAt(time: Long): Int =
    times.indexOfLast { it < time }.coerceIn(0, candles.lastIndex)

/** Der Trade im Chart: Einstieg und Ausstieg am Ort des Geschehens, dazu die Marken. */
internal fun PriceSeries.review(position: Position, hideDate: Boolean, entryLabel: String, exitLabel: String): ChartData {
    val start = Anchor(candleAt(position.openedAt), position.entry)
    val end = position.exit?.let { Anchor(candleAt(position.closedAt ?: position.checkedUntil), it) }
    val isExitHigher = end != null && end.price > start.price
    return ChartData(
        candles = candles,
        drawings = listOfNotNull(
            Drawing.Mark("entry", start, entryLabel, above = !isExitHigher),
            end?.let { Drawing.Mark("exit", it, exitLabel, above = isExitHigher) },
            // Eine Verbindung innerhalb derselben Kerze wäre nur ein senkrechter Strich.
            end?.takeIf { it.index > start.index }?.let { Drawing.TrendLine("trade", start, it) },
        ),
        lines = listOfNotNull(
            position.stopLoss?.let { PriceLine(PriceLineKind.STOP_LOSS, it) },
            position.takeProfit?.let { PriceLine(PriceLineKind.TAKE_PROFIT, it) },
        ),
        axis = if (hideDate) {
            null
        } else {
            TimeAxis(times, stepMs, if (position.replayId == null) ZoneId.systemDefault() else ZoneOffset.UTC)
        },
    )
}

/** Beginnt etwas vor dem Einstieg und reicht bis zum Ende der geladenen Kerzen. */
internal fun PriceSeries.reviewViewport(position: Position): ChartViewport {
    val visible = candles.size - candleAt(position.openedAt) + BEFORE
    return ChartViewport.latest(candles.size, visible.toFloat())
}
