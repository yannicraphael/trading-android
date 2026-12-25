package ch.privat.chartcraft.feature.demo

import androidx.annotation.StringRes
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.market.ChartRange
import ch.privat.chartcraft.data.market.LivePrice
import ch.privat.chartcraft.data.market.MarketProblem
import ch.privat.chartcraft.data.market.MarketSource
import ch.privat.chartcraft.data.user.DemoLedger
import ch.privat.chartcraft.data.user.DemoTrade
import ch.privat.chartcraft.data.user.closed
import ch.privat.chartcraft.data.user.plan
import ch.privat.chartcraft.data.user.resultAt
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.PriceSpan
import ch.privat.chartcraft.domain.firstExit
import ch.privat.chartcraft.ui.components.LoadState

/** Kurs und Konto laden getrennt. Fällt der Kurs aus, bleiben Kontostand und Verlauf sichtbar. */
data class DemoUiState(
    val ledger: LoadState<DemoLedger> = LoadState.Loading,
    val source: MarketSource,
    /** Der Bitpanda-Schlüssel ist nicht mehr lesbar, darum kommen die Kurse von CoinGecko. */
    val keyLost: Boolean = false,
    val price: LivePrice? = null,
    /** Letzter Fehler beim Abfragen des Kurses. [price] kann dabei noch ein älterer Kurs sein. */
    val problem: MarketProblem? = null,
    val range: ChartRange = ChartRange.WEEK,
    val candles: LoadState<List<Candle>> = LoadState.Loading,
    val indicators: List<Indicator> = emptyList(),
    val riskShare: Double,
    @StringRes val notice: Int? = null,
) {
    /** Kontostand samt dem jetzigen Wert der offenen Positionen. */
    val equity: Double?
        get() {
            val data = (ledger as? LoadState.Ready)?.data ?: return null
            val now = price?.price
            return data.balance + data.open.sumOf { it.resultAt(now ?: it.entry) }
        }
}

/**
 * Prüft offene Positionen gegen die Kurse seit der letzten Prüfung. Zurück kommen nur veränderte Trades.
 * [until] ist der Zeitpunkt, bis zu dem [spans] vollständig ist.
 */
internal fun checked(open: List<DemoTrade>, spans: List<PriceSpan>, until: Long): List<DemoTrade> = open.map { trade ->
    val exit = trade.plan.firstExit(spans.filter { it.time >= trade.checkedUntil })
    if (exit != null) {
        trade.closed(exit.price, exit.reason, exit.time)
    } else {
        trade.copy(checkedUntil = maxOf(until, trade.checkedUntil))
    }
}

@get:StringRes
val MarketProblem.textRes: Int
    get() = when (this) {
        MarketProblem.OFFLINE -> R.string.market_offline
        MarketProblem.TOO_MANY_REQUESTS -> R.string.market_too_many
        MarketProblem.KEY_REJECTED -> R.string.market_key_rejected
        MarketProblem.RIGHT_MISSING -> R.string.market_right_missing
        MarketProblem.PAIR_MISSING -> R.string.market_pair_missing
        MarketProblem.UNREADABLE -> R.string.market_unreadable
    }
