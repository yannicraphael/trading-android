package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.data.user.TradeGroup
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.Mistake
import ch.privat.chartcraft.domain.Setup

/** Kapitel im Bereich «Wissen», auf die der Chart verweist. Ein Test prüft, dass es sie gibt. */
internal const val ORDER_CHAPTER = "order-types"
internal const val STOP_CHAPTER = "stop-loss"
internal const val LEVERAGE_CHAPTER = "leverage"

/** null, wenn kein Kapitel zur ganzen Gruppe passt. */
internal val TradeGroup.chapterId: String?
    get() = when (this) {
        is TradeGroup.ByMistake -> mistake.chapterId
        is TradeGroup.BySetup -> setup.chapterId
        is TradeGroup.InReplay -> null
    }

internal val Mistake.chapterId: String
    get() = when (this) {
        Mistake.NO_PLAN -> "trading-plan"
        Mistake.TOO_EARLY -> "traders-trick"
        Mistake.TOO_LATE, Mistake.CLOSED_TOO_EARLY -> "risk-reward"
        Mistake.AGAINST_TREND -> "trend-structure"
        Mistake.STOP_TOO_TIGHT, Mistake.MOVED_STOP -> STOP_CHAPTER
        Mistake.TOO_LARGE -> "position-size"
    }

internal val Setup.chapterId: String
    get() = when (this) {
        Setup.TREND -> "trend-structure"
        Setup.PULLBACK -> "fib-retracement"
        Setup.BREAKOUT -> "channel-breakout"
        Setup.LEVEL -> "support-resistance"
        Setup.PATTERN -> "measured-move"
        Setup.CANDLE -> "candle-context"
        Setup.FIBONACCI -> "fib-accuracy"
        Setup.INDICATOR -> "indicator-use"
    }

internal val Indicator.chapterId: String
    get() = when (this) {
        Indicator.SMA_10, Indicator.SMA_20, Indicator.SMA_50, Indicator.SMA_200, Indicator.EMA_50, Indicator.EMA_200 ->
            "moving-averages"
        Indicator.BOLLINGER -> "bollinger-bands"
        Indicator.RSI -> "rsi-divergence"
        Indicator.STOCHASTIC -> "stochastic"
        Indicator.MACD -> "macd"
        Indicator.DONCHIAN -> "channel-breakout"
        Indicator.PARABOLIC_SAR, Indicator.SUPERTREND -> "parabolic-sar"
        Indicator.KELTNER, Indicator.ATR -> "ma-variants"
        Indicator.VECTOR_CANDLES -> "volume-confirmation"
        Indicator.KEY_LEVELS -> "pivot-points"
        Indicator.VOLUME_PROFILE -> "volume-profile"
        Indicator.ADX -> "adx"
        Indicator.CCI -> "cci"
        Indicator.MOMENTUM -> "momentum"
        Indicator.ON_BALANCE_VOLUME -> "on-balance-volume"
    }

internal val DrawingTool.chapterId: String
    get() = when (this) {
        DrawingTool.TREND_LINE, DrawingTool.RAY -> "trendline"
        DrawingTool.HORIZONTAL_LINE, DrawingTool.RECTANGLE -> "support-resistance"
        DrawingTool.CHANNEL -> "trend-channel"
        DrawingTool.MEASURE -> "measured-move"
        DrawingTool.FIB_RETRACEMENT -> "fib-retracement"
        DrawingTool.FIB_EXTENSION -> "fib-overshoot"
        DrawingTool.FIB_PROJECTION -> "fib-extension"
        DrawingTool.FIB_EXPANSION -> "fib-expansion"
        DrawingTool.PLAN -> "risk-reward"
    }
