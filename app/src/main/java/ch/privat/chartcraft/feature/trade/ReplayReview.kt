package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.data.content.CandleArchive
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.ReplaySession
import ch.privat.chartcraft.data.user.closed
import ch.privat.chartcraft.data.user.groupId
import ch.privat.chartcraft.data.user.isOpen
import ch.privat.chartcraft.data.user.result
import ch.privat.chartcraft.data.user.resultAt
import ch.privat.chartcraft.data.user.riskMultiple
import ch.privat.chartcraft.data.user.sum
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.FEE_RATE
import ch.privat.chartcraft.domain.TradeStats
import ch.privat.chartcraft.domain.tradeStats

private const val DAY_MS = 24 * 60 * 60 * 1000L

/** Bilanz eines Replays. Die Verläufe sind Veränderungen gegenüber dem Beginn, 0.02 sind 2 %. */
data class ReplayReview(
    val days: Int,
    val result: Double,
    val own: List<Double>,
    /** Wer am Anfang für das ganze Geld Bitcoin gekauft und sonst nichts getan hätte. */
    val held: List<Double>,
    val stats: TradeStats,
    /** Schnitt in R, null ohne Trade mit Stop-Loss. */
    val average: Double?,
    val best: Double,
    val worst: Double,
    /** Offene Positionen zählen, als endeten sie jetzt. So rechnet sie auch ein neues Replay ab. */
    val hasOpen: Boolean,
) {
    val isAhead: Boolean get() = own.last() >= held.last()
    val isCalmer: Boolean get() = drop(own) <= drop(held)
}

/** Grösster Rückgang vom bisherigen Höchststand als Anteil. */
private fun drop(changes: List<Double>): Double {
    val values = changes.map { 1 + it }
    return values.runningReduce(::maxOf).zip(values) { peak, value -> 1 - value / peak }.max()
}

/** null, solange es in diesem Replay keinen Trade gibt. */
internal fun Ledger.review(replay: ReplaySession, candles: CandleArchive): ReplayReview? {
    val from = candles.indexAt(replay.startTime)
    val to = candles.indexAt(replay.currentTime)
    val mine = positions.filter { it.replayId == replay.id }
    val ended = mine.map {
        if (it.isOpen) it.closed(candles.candles[to].close, ExitReason.END_OF_DATA, candles.closeTime(to)) else it
    }
    val trades = ended.groupBy { it.groupId }.values
        .sortedBy { parts -> parts.maxOf { it.closedAt ?: 0 } }
    val start = balance - mine.sumOf { it.result ?: 0.0 }
    val stats = tradeStats(start, trades.map { it.sum }) ?: return null
    val firstPrice = candles.candles[from].close
    return ReplayReview(
        days = ((replay.currentTime - replay.startTime + DAY_MS - 1) / DAY_MS).toInt().coerceAtLeast(1),
        result = ended.sum,
        own = (from..to).map { index ->
            ended.sumOf { it.valueAt(candles.closeTime(index), candles.candles[index].close) } / start
        },
        held = (from..to).map { candles.candles[it].close / firstPrice * (1 - FEE_RATE) / (1 + FEE_RATE) - 1 },
        stats = stats,
        average = trades.mapNotNull { it.riskMultiple }.average().takeIf { it.isFinite() },
        best = trades.maxOf { it.sum },
        worst = trades.minOf { it.sum },
        hasOpen = mine.any { it.isOpen },
    )
}

/** Gewinn oder Verlust einer beendeten Position zum Zeitpunkt [at]. Ihr Funding verteilt sich über die Laufzeit. */
private fun Position.valueAt(at: Long, price: Double): Double {
    val end = closedAt ?: return 0.0
    if (at < openedAt) return 0.0
    if (at >= end) return result ?: 0.0
    return copy(funding = funding * (at - openedAt) / (end - openedAt)).resultAt(price)
}
