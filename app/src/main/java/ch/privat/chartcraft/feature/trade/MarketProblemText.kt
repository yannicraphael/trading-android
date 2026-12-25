package ch.privat.chartcraft.feature.trade

import androidx.annotation.StringRes
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.market.MarketProblem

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
