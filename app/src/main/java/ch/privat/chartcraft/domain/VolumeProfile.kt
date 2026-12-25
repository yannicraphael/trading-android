package ch.privat.chartcraft.domain

/**
 * Gehandeltes Volumen pro Preisstufe, unten beginnend bei [low]. Eine Kerze verrät nicht, zu welchem Preis wie viel
 * gehandelt wurde. Darum verteilt sich ihr Volumen gleichmässig von ihrem Tief bis zu ihrem Hoch: eine Näherung.
 */
class VolumeProfile(
    val low: Double,
    /** Höhe einer Stufe. */
    val step: Double,
    val volumes: List<Double>,
    /** Stufe mit dem grössten Volumen. */
    val peak: Int,
    /** Stufen der Wertzone rund um [peak]. */
    val valueArea: IntRange,
) {
    /** Mitte der Stufe mit dem grössten Volumen. */
    val peakPrice: Double get() = low + (peak + 0.5) * step
}

/** Profil mit [rows] Stufen. In der Wertzone liegt mindestens der Anteil [share] des Volumens. null ohne Volumen. */
fun volumeProfile(candles: List<Candle>, rows: Int, share: Double): VolumeProfile? {
    val traded = candles.filter { it.volume > 0 }
    if (traded.isEmpty()) return null
    val low = traded.minOf { it.low }
    val step = (traded.maxOf { it.high } - low) / rows
    if (step <= 0) return null
    val volumes = DoubleArray(rows)
    traded.forEach { candle ->
        val first = ((candle.low - low) / step).toInt().coerceIn(0, rows - 1)
        val last = ((candle.high - low) / step).toInt().coerceIn(first, rows - 1)
        val height = candle.high - candle.low
        for (row in first..last) {
            val bottom = low + row * step
            val covered = minOf(candle.high, bottom + step) - maxOf(candle.low, bottom)
            // Eine Kerze ohne Spanne gehört ganz in ihre Stufe.
            volumes[row] += candle.volume * if (height > 0) covered.coerceAtLeast(0.0) / height else 1.0
        }
    }
    val peak = volumes.indices.maxBy { volumes[it] }
    return VolumeProfile(low, step, volumes.toList(), peak, valueArea(volumes, peak, share))
}

/** Wächst von der grössten Stufe aus immer auf die Seite mit dem grösseren Nachbarn. */
private fun valueArea(volumes: DoubleArray, peak: Int, share: Double): IntRange {
    val goal = volumes.sum() * share
    var first = peak
    var last = peak
    var sum = volumes[peak]
    while (sum < goal && (first > 0 || last < volumes.lastIndex)) {
        val below = volumes.getOrNull(first - 1) ?: -1.0
        val above = volumes.getOrNull(last + 1) ?: -1.0
        sum += if (above >= below) volumes[++last] else volumes[--first]
    }
    return first..last
}
