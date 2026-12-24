package ch.privat.chartcraft.feature.theory

import ch.privat.chartcraft.data.content.TheoryCard
import ch.privat.chartcraft.domain.Topic
import org.junit.Assert.assertEquals
import org.junit.Test

class GroupCardsTest {
    private val cards = listOf(
        card("wave", Topic.ELLIOTT),
        card("top", Topic.FORMATIONS),
        card("trend", Topic.TREND_VOLUME),
        card("bottom", Topic.FORMATIONS),
    )

    @Test
    fun ohneFilterErscheinenAlleThemenInFesterReihenfolge() {
        val expected = listOf(
            Topic.FORMATIONS to listOf("top", "bottom"),
            Topic.TREND_VOLUME to listOf("trend"),
            Topic.ELLIOTT to listOf("wave"),
        )
        assertEquals(expected, idsByTopic(emptySet()))
    }

    @Test
    fun mehrereThemenLassenSichKombinieren() {
        val expected = listOf(Topic.TREND_VOLUME to listOf("trend"), Topic.ELLIOTT to listOf("wave"))
        assertEquals(expected, idsByTopic(setOf(Topic.ELLIOTT, Topic.TREND_VOLUME)))
    }

    @Test
    fun filterOhneTrefferErgibtLeereListe() {
        assertEquals(emptyList<TopicGroup>(), groupCards(cards, setOf(Topic.FIBONACCI)))
        assertEquals(emptyList<TopicGroup>(), groupCards(emptyList(), emptySet()))
    }

    private fun idsByTopic(selected: Set<Topic>) =
        groupCards(cards, selected).map { group -> group.topic to group.cards.map { it.id } }

    private fun card(id: String, topic: Topic) = TheoryCard(
        id = id, topic = topic, title = id, summary = "", bias = null, explanation = "",
        checklist = emptyList(), invalidation = "", commonMistake = "", reference = "",
    )
}
