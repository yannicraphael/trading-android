package ch.privat.chartcraft.feature.theory

import ch.privat.chartcraft.data.content.TheoryCard
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.ui.components.LoadState

/**
 * Eine leere Auswahl [selected] bedeutet «Alle». [nextCardId] ist die erste sichtbare Karte, die noch
 * nicht verstanden ist. [progressError] steht neben den Karten, weil sie auch ohne Fortschritt nützlich sind.
 */
data class TheoryUiState(
    val selected: Set<Topic> = emptySet(),
    val groups: LoadState<List<TopicGroup>> = LoadState.Loading,
    val nextCardId: String? = null,
    /** Alle Karten sind verstanden, auch die ausgeblendeten. Dann führt der Knopf zum gemischten Quiz. */
    val allUnderstood: Boolean = false,
    val progressError: LoadState.Error? = null,
)

/** [understood] ist null, wenn der Fortschritt nicht gelesen werden konnte. */
data class TopicGroup(val topic: Topic, val understood: Int?, val cards: List<CardItem>)

data class CardItem(
    val id: String,
    val title: String,
    val summary: String,
    val bias: Direction?,
    val understood: Boolean,
)

internal fun theoryUiState(
    cards: LoadState<List<TheoryCard>>,
    selected: Set<Topic>,
    understood: LoadState<Set<String>>,
): TheoryUiState {
    // Erst anzeigen, wenn beides da ist, sonst springen Zähler und Häkchen sichtbar nach.
    if (cards !is LoadState.Ready || understood is LoadState.Loading) {
        return TheoryUiState(selected, groups = cards as? LoadState.Error ?: LoadState.Loading)
    }
    val understoodIds = (understood as? LoadState.Ready)?.data
    val groups = groupCards(cards.data, selected, understoodIds)
    return TheoryUiState(
        selected = selected,
        groups = LoadState.Ready(groups),
        nextCardId = understoodIds?.let { groups.flatMap { it.cards }.firstOrNull { card -> !card.understood }?.id },
        allUnderstood = understoodIds != null && cards.data.all { it.id in understoodIds },
        progressError = understood as? LoadState.Error,
    )
}

/** Gruppiert nach Thema. Themen ohne Karten fehlen. */
private fun groupCards(cards: List<TheoryCard>, selected: Set<Topic>, understoodIds: Set<String>?): List<TopicGroup> {
    val byTopic = cards.groupBy { it.topic }
    return Topic.entries
        .filter { selected.isEmpty() || it in selected }
        .mapNotNull { topic -> byTopic[topic]?.let { topic to it } }
        .map { (topic, group) ->
            TopicGroup(
                topic = topic,
                understood = understoodIds?.let { ids -> group.count { it.id in ids } },
                cards = group.map { CardItem(it.id, it.title, it.summary, it.bias, it.id in understoodIds.orEmpty()) },
            )
        }
}
