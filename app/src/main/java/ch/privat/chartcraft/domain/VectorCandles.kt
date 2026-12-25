package ch.privat.chartcraft.domain

/** Volumen einer Kerze im Vergleich zu den Kerzen davor. */
enum class VolumeStrength { NORMAL, RAISED, CLIMAX }

/**
 * Regel der Vektorkerzen, wie sie Traders Reality beschreibt. Ein Höhepunkt ist eine Kerze mit mindestens [climax]-mal
 * dem durchschnittlichen Volumen der [period] Kerzen davor, oder wenn Spanne mal Volumen grösser ist als bei jeder davon.
 * Erhöht ist das Volumen ab [raised]-mal dem Durchschnitt. Ohne genug Kerzen davor bleibt es bei normal.
 */
internal fun volumeStrengths(candles: List<Candle>, period: Int, climax: Double, raised: Double): List<VolumeStrength> {
    fun effort(candle: Candle) = (candle.high - candle.low) * candle.volume
    return candles.mapIndexed { index, candle ->
        if (index < period || candle.volume <= 0) return@mapIndexed VolumeStrength.NORMAL
        val before = candles.subList(index - period, index)
        val average = before.sumOf { it.volume.toDouble() } / period
        when {
            candle.volume >= climax * average || effort(candle) > before.maxOf(::effort) -> VolumeStrength.CLIMAX
            candle.volume >= raised * average -> VolumeStrength.RAISED
            else -> VolumeStrength.NORMAL
        }
    }
}
