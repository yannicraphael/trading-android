package ch.privat.chartcraft.data.content

import ch.privat.chartcraft.domain.ChartPath
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Drawing
import kotlinx.serialization.Serializable

/**
 * Eine Übung im Simulator. Nach der Veröffentlichung ändern [id] und [path] nie,
 * sonst passen gespeicherte Trades nicht mehr zu den Kerzen.
 */
@Serializable
data class Scenario(
    val id: String,
    /** Erscheint als «Übung 04». Der Name verrät das Muster nie. */
    val number: Int,
    val path: ChartPath,
    /** Zu Beginn sichtbare Kerzen. */
    val start: Int,
    val trends: List<TrendPhase>,
    /** Erst in der Auswertung sichtbar. */
    val solution: ScenarioSolution,
)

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
