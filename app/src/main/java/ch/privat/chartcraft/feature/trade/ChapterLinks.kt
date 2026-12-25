package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.Indicator

/** Kapitel im Bereich «Wissen», auf die der Chart verweist. Ein Test prüft, dass es sie gibt. */
internal const val ORDER_CHAPTER = "order-types"
internal const val STOP_CHAPTER = "stop-loss"
internal const val LEVERAGE_CHAPTER = "leverage"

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
        Indicator.KEY_LEVELS, Indicator.VOLUME_PROFILE -> "pivot-points"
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
