package ch.privat.chartcraft.data.content

import ch.privat.chartcraft.domain.CandleShape
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Ausführlicher Text zu einer Regelkarte, in eigenen Worten. [sources] nennt die Buchseiten zum Nachlesen und ist leer,
 * wenn keines der drei Bücher das Thema behandelt.
 */
@Serializable
data class Lesson(val sections: List<LessonSection>, val sources: List<BookSource>) {
    /** Zeigt der Text denselben Kursverlauf schon selbst? Dann steht er nicht zweimal im Kapitel. */
    fun shows(chart: CardChart): Boolean =
        sections.any { section -> section.blocks.any { it is LessonBlock.Chart && it.chart.path == chart.path } }
}

@Serializable
data class LessonSection(val title: String, val blocks: List<LessonBlock>)

/** Die Namen stehen so in `cards.json`. */
@Serializable
sealed interface LessonBlock {
    @Serializable
    @SerialName("TEXT")
    data class Paragraph(val text: String) : LessonBlock

    /** [ordered] nummeriert die Punkte, wenn die Reihenfolge zählt. */
    @Serializable
    @SerialName("LIST")
    data class Points(val items: List<String>, val ordered: Boolean = false) : LessonBlock

    /** Jede Zeile hat gleich viele Zellen wie [header]. Die erste Spalte beschriftet die Zeile. */
    @Serializable
    @SerialName("TABLE")
    data class Table(val header: List<String>, val rows: List<List<String>>) : LessonBlock

    @Serializable
    @SerialName("CHART")
    data class Chart(val chart: CardChart, val caption: String) : LessonBlock

    /** Ein Kerzenmuster als kleines Bild neben seiner Beschreibung. */
    @Serializable
    @SerialName("PATTERN")
    data class Pattern(val name: String, val candles: List<CandleShape>, val text: String) : LessonBlock
}

@Serializable
data class BookSource(val book: Book, val pages: String)

enum class Book { SALOMON, MURPHY, ROLLER }
