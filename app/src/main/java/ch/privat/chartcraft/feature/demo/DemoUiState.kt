package ch.privat.chartcraft.feature.demo

import androidx.annotation.StringRes
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.market.ChartRange
import ch.privat.chartcraft.data.market.LivePrice
import ch.privat.chartcraft.data.market.MarketProblem
import ch.privat.chartcraft.data.market.MarketSource
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.ui.components.LoadState

/** Kurs und Konto laden getrennt. Fällt der Kurs aus, bleiben Kontostand und Verlauf sichtbar. */
data class DemoUiState(
    val ledger: LoadState<Ledger> = LoadState.Loading,
    /** Konto der Übungen, null solange es lädt. */
    val replay: Ledger? = null,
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
            return data.equity(price?.price)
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
