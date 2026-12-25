package ch.privat.chartcraft.domain

/** Kerzen mit dem Beginn jeder Kerze in UTC-Millisekunden und dem üblichen Abstand zwischen zweien. */
data class PriceSeries(val candles: List<Candle>, val times: List<Long>, val stepMs: Long)
