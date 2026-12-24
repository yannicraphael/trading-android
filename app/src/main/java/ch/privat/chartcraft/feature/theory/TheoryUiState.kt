package ch.privat.chartcraft.feature.theory

import ch.privat.chartcraft.data.content.TheoryCard
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.ui.components.LoadState

/** Eine leere Auswahl [selected] bedeutet «Alle». */
data class TheoryUiState(
    val selected: Set<Topic> = emptySet(),
    val groups: LoadState<List<TopicGroup>> = LoadState.Loading,
)

data class TopicGroup(val topic: Topic, val cards: List<CardItem>)

data class CardItem(val id: String, val title: String, val summary: String, val bias: Direction?)

/** Gruppiert nach Thema. Themen ohne Karten fehlen. */
internal fun groupCards(cards: List<TheoryCard>, selected: Set<Topic>): List<TopicGroup> {
    val byTopic = cards.groupBy { it.topic }
    return Topic.entries
        .filter { selected.isEmpty() || it in selected }
        .mapNotNull { topic ->
            byTopic[topic]?.let { group ->
                TopicGroup(topic, group.map { CardItem(it.id, it.title, it.summary, it.bias) })
            }
        }
}
