package ch.privat.chartcraft.data.content

import ch.privat.chartcraft.domain.ChartForm
import ch.privat.chartcraft.domain.ChartPath
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.Study
import ch.privat.chartcraft.domain.Topic
import kotlinx.serialization.Serializable

/** Eine Regelkarte. Die [id] ändert nie, weil später der Fortschritt daran hängt. */
@Serializable
data class TheoryCard(
    val id: String,
    val topic: Topic,
    val title: String,
    val summary: String,
    /** null, wenn das Muster in beide Richtungen auftritt. */
    val bias: Direction?,
    val explanation: String,
    val checklist: List<CheckRule>,
    val invalidation: String,
    val commonMistake: String,
    val reference: String,
    /** Schema des Musters. Fehlt bei Themen, die der Chart nicht zeigen kann, zum Beispiel beim RSI. */
    val chart: CardChart? = null,
    /** Fehlt, solange die Karte nur eine Kurzfassung hat. */
    val lesson: Lesson? = null,
)

@Serializable
data class CardChart(
    val path: ChartPath,
    val drawings: List<Drawing> = emptyList(),
    val indicators: List<Indicator> = emptyList(),
    /** Werkzeug, das es nur in Kapiteln gibt. [drawings] zählen dann ab der ersten Kerze mit vollständigen Linien. */
    val study: Study? = null,
    val form: ChartForm = ChartForm.CANDLES,
    /** Gleiche Prozente ergeben gleiche Abstände, statt gleiche Beträge. */
    val logarithmic: Boolean = false,
    /** Höhe eines Kästchens, nur für [ChartForm.POINT_FIGURE]. Die Zeichnungen zählen dann Säulen statt Kerzen. */
    val box: Double = 1.0,
    /** Nötige Gegenbewegung in Kästchen, nur für [ChartForm.POINT_FIGURE]. */
    val reversal: Int = 3,
)

@Serializable
data class CheckRule(val id: String, val text: String)
