package ch.privat.chartcraft.feature.book

import androidx.annotation.StringRes
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.LessonBlock
import ch.privat.chartcraft.data.content.QuizQuestion
import ch.privat.chartcraft.data.content.TheoryCard
import ch.privat.chartcraft.domain.Topic

/** Der ganze Theorieteil: Teile mit nummerierten Kapiteln. */
data class Book(val parts: List<BookPart>) {
    val chapters: List<Chapter> = parts.flatMap { it.chapters }

    fun chapter(id: String): Chapter? = chapters.find { it.id == id }

    fun before(chapter: Chapter): Chapter? = chapters.getOrNull(chapters.indexOf(chapter) - 1)

    fun after(chapter: Chapter): Chapter? = chapters.getOrNull(chapters.indexOf(chapter) + 1)

    /** Teile und Kapitel, in denen jedes Wort aus [query] vorkommt. Ohne Suchwort ist es das ganze Buch. */
    fun search(query: String): List<BookPart> {
        val words = query.split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return parts
        return parts.mapNotNull { part ->
            val found = part.chapters.filter { chapter -> words.all { it.lowercase() in chapter.searchText } }
            if (found.isEmpty()) null else part.copy(chapters = found)
        }
    }
}

data class BookPart(val topic: Topic, val number: Int, val chapters: List<Chapter>)

/** [number] ist zum Beispiel `2.3`. [questions] stehen am Ende des Kapitels. */
data class Chapter(val number: String, val card: TheoryCard, val questions: List<QuizQuestion>) {
    val id: String get() = card.id

    internal val searchText: String by lazy {
        val lesson = card.lesson?.sections.orEmpty().flatMap { section ->
            listOf(section.title) + section.blocks.flatMap { it.texts() }
        }
        (listOf(card.title, card.summary) + lesson).joinToString(" ").lowercase()
    }
}

private fun LessonBlock.texts(): List<String> = when (this) {
    is LessonBlock.Paragraph -> listOf(text)
    is LessonBlock.Points -> items
    is LessonBlock.Table -> header + rows.flatten()
    is LessonBlock.Chart -> listOf(caption)
    is LessonBlock.Pattern -> listOf(name, text)
}

/** Teile ohne Kapitel fehlen, die Nummern bleiben lückenlos. */
internal fun bookOf(cards: List<TheoryCard>, questions: List<QuizQuestion>): Book {
    val cardsByTopic = cards.groupBy { it.topic }
    val questionsByCard = questions.groupBy { it.cardId }
    val parts = Topic.entries.filter { it in cardsByTopic }.mapIndexed { partIndex, topic ->
        val chapters = cardsByTopic.getValue(topic).mapIndexed { index, card ->
            Chapter("${partIndex + 1}.${index + 1}", card, questionsByCard[card.id].orEmpty())
        }
        BookPart(topic, partIndex + 1, chapters)
    }
    return Book(parts)
}

@get:StringRes
val Topic.labelRes: Int
    get() = when (this) {
        Topic.BASICS -> R.string.topic_basics
        Topic.TREND_VOLUME -> R.string.topic_trend_volume
        Topic.FORMATIONS -> R.string.topic_formations
        Topic.CANDLESTICKS -> R.string.topic_candlesticks
        Topic.INDICATORS -> R.string.topic_indicators
        Topic.FIBONACCI -> R.string.topic_fibonacci
        Topic.ELLIOTT -> R.string.topic_elliott
        Topic.MARKET -> R.string.topic_market
        Topic.RISK -> R.string.topic_risk
    }
