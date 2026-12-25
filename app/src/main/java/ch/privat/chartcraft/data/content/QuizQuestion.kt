package ch.privat.chartcraft.data.content

import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.ChartPath
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.domain.candles
import kotlinx.serialization.Serializable

enum class QuestionType { PATTERN, BREAKOUT, FIB_LEVEL, FIB_CLUSTER, ELLIOTT_RULE }

/** Eine Quizfrage. Die [id] ändert nie, weil gespeicherte Antworten daran hängen. */
@Serializable
data class QuizQuestion(
    val id: String,
    val type: QuestionType,
    val topic: Topic,
    /** Regelkarte zum Nachlesen. */
    val cardId: String,
    val prompt: String,
    /** Ergänzt die vorgelesene Beschreibung des Charts, ohne die Lösung zu verraten. */
    val spoken: String? = null,
    val chart: QuestionChart,
    val choices: List<AnswerOption>,
    val correctId: String,
    /** Begründung der richtigen Antwort. */
    val rule: String,
)

/**
 * Künstliche Kurse aus [path] oder echte aus [history]. Bis zur Antwort sind nur die ersten [visible] Kerzen
 * und [drawings] zu sehen, danach alles.
 */
@Serializable
data class QuestionChart(
    val path: ChartPath? = null,
    val history: PriceHistory? = null,
    val visible: Int,
    val drawings: List<Drawing> = emptyList(),
    val solution: List<Drawing> = emptyList(),
    val indicators: List<Indicator> = emptyList(),
    /** Höhe eines Kästchens. Ist sie gesetzt, erscheint die Frage als Point-&-Figure-Chart mit Umkehr nach drei Kästchen. */
    val box: Double? = null,
) {
    init {
        require((path == null) != (history == null)) { "Der Chart braucht entweder künstliche oder echte Kurse" }
    }

    fun candles(): List<Candle> = history?.candles() ?: path?.candles().orEmpty()
}

/** [whyNot] fehlt nur bei der richtigen Antwort. */
@Serializable
data class AnswerOption(val id: String, val label: String, val whyNot: String? = null)
