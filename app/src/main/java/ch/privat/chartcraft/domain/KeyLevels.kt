package ch.privat.chartcraft.domain

/** Höchster und tiefster Kurs eines Zeitraums. */
data class HighLow(val high: Double, val low: Double)

internal fun List<Candle>.highLow(): HighLow? = if (isEmpty()) null else HighLow(maxOf { it.high }, minOf { it.low })

/** Hoch und Tief des letzten ganzen Tages und der letzten ganzen Woche, in UTC. null, wo Kerzen fehlen. */
data class KeyLevels(val day: HighLow? = null, val week: HighLow? = null)
