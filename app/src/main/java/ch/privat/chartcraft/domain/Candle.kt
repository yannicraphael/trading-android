package ch.privat.chartcraft.domain

import kotlin.math.abs

data class Candle(val open: Double, val high: Double, val low: Double, val close: Double, val volume: Long) {
    /** Kerzen ohne Veränderung zählen als steigend. */
    val isRising: Boolean get() = close >= open
}

private const val ATR_PERIOD = 14

/** Durchschnittliche Schwankungsbreite der letzten höchstens 14 Kerzen, Kurslücken eingerechnet. */
fun averageTrueRange(candles: List<Candle>): Double {
    val ranges = candles.mapIndexed { index, candle ->
        val previousClose = candles.getOrNull(index - 1)?.close ?: candle.open
        maxOf(candle.high - candle.low, abs(candle.high - previousClose), abs(candle.low - previousClose))
    }
    return if (ranges.isEmpty()) 0.0 else ranges.takeLast(ATR_PERIOD).average()
}
