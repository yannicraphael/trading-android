package ch.privat.chartcraft.domain

/** Kerzen mit dem Beginn jeder Kerze in UTC-Millisekunden und dem üblichen Abstand zwischen zweien. */
data class PriceSeries(val candles: List<Candle>, val times: List<Long>, val stepMs: Long)

/** Eine Kerze aus mehreren aufeinanderfolgenden. */
internal fun List<Candle>.merged() = singleOrNull() ?: Candle(
    open = first().open,
    high = maxOf { it.high },
    low = minOf { it.low },
    close = last().close,
    volume = sumOf { it.volume },
)
