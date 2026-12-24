package ch.privat.chartcraft.data.content

import ch.privat.chartcraft.domain.Candle
import kotlin.math.roundToLong
import kotlinx.serialization.Serializable

/**
 * Echte Tageskerzen von Bitcoin. Die Kurse sind umgerechnet, damit der erste Schluss immer 100 ist.
 * Sonst verrät ein bekanntes Hoch, wie es weitergeht. Quelle und Lizenz: docs/quellen.md.
 */
@Serializable
data class PriceHistory(
    /** Erst in der Auswertung sichtbar. */
    val period: String,
    /** Erster Schlusskurs in Dollar, er entspricht im Chart 100 Punkten. */
    val firstDollars: Double,
    /** Letzter Schlusskurs in Dollar. */
    val lastDollars: Double,
    /** Je Kerze Eröffnung, Hoch, Tief, Schluss und Volumen. */
    private val candles: List<List<Double>>,
) {
    init {
        require(candles.isNotEmpty() && candles.all { it.size == 5 }) { "Jede Kerze braucht fünf Werte" }
    }

    fun candles(): List<Candle> = candles.map { (open, high, low, close, volume) ->
        Candle(open, high, low, close, volume.roundToLong())
    }
}
