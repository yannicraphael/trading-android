package ch.privat.chartcraft.data.content

import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.ChartPath
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.candles
import kotlinx.serialization.Serializable

/**
 * Eine Übung im Simulator, entweder mit künstlichen Kursen aus [path] oder mit echten aus [history].
 * Nach der Veröffentlichung ändern [id], [path] und [history] nie,
 * sonst passen gespeicherte Trades nicht mehr zu den Kerzen.
 */
@Serializable
data class Scenario(
    val id: String,
    /** Erscheint als «Übung 04» oder «Bitcoin 04». Der Name verrät das Muster nie. */
    val number: Int,
    val path: ChartPath? = null,
    val history: PriceHistory? = null,
    /** Zu Beginn sichtbare Kerzen. */
    val start: Int,
    val trends: List<TrendPhase>,
    /** Erst in der Auswertung sichtbar. */
    val solution: ScenarioSolution,
) {
    init {
        require((path == null) != (history == null)) { "$id braucht entweder künstliche oder echte Kurse" }
    }

    fun candles(): List<Candle> = history?.candles() ?: path?.candles().orEmpty()
}

/** Gilt ab Kerze [from] bis zur nächsten Phase. [direction] ist null, wenn es seitwärts läuft. */
@Serializable
data class TrendPhase(val from: Int, val direction: Direction?)

@Serializable
data class ScenarioSolution(
    val title: String,
    val text: String,
    val cardIds: List<String>,
    val drawings: List<Drawing>,
)

fun Scenario.trendAt(index: Int): Direction? = trends.lastOrNull { it.from <= index }?.direction
