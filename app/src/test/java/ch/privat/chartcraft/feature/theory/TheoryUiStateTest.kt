package ch.privat.chartcraft.feature.theory

import ch.privat.chartcraft.data.content.TheoryCard
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.UiMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TheoryUiStateTest {
    private val cards = listOf(
        card("wave", Topic.ELLIOTT),
        card("top", Topic.FORMATIONS),
        card("trend", Topic.TREND_VOLUME),
        card("bottom", Topic.FORMATIONS),
    )
    private val error = LoadState.Error(UiMessage(0))

    @Test
    fun ohneFilterErscheinenAlleThemenInFesterReihenfolge() {
        val expected = listOf(
            Topic.FORMATIONS to listOf("top", "bottom"),
            Topic.TREND_VOLUME to listOf("trend"),
            Topic.ELLIOTT to listOf("wave"),
        )
        assertEquals(expected, state().idsByTopic())
    }

    @Test
    fun mehrereThemenLassenSichKombinieren() {
        val expected = listOf(Topic.TREND_VOLUME to listOf("trend"), Topic.ELLIOTT to listOf("wave"))
        assertEquals(expected, state(selected = setOf(Topic.ELLIOTT, Topic.TREND_VOLUME)).idsByTopic())
    }

    @Test
    fun filterOhneTrefferErgibtLeereListe() {
        val state = state(selected = setOf(Topic.FIBONACCI))
        assertEquals(emptyList<TopicGroup>(), state.readyGroups())
        assertNull(state.nextCardId)
    }

    @Test
    fun zaehlerUndWeiterlernenFolgenDemFortschritt() {
        // «removed» gibt es nach einem Update nicht mehr und zählt darum nicht mit.
        val state = state(understood = LoadState.Ready(setOf("top", "wave", "removed")))
        assertEquals(listOf(1, 0, 1), state.readyGroups().map { it.understood })
        assertEquals("bottom", state.nextCardId)
        assertNull(state(understood = LoadState.Ready(cards.map { it.id }.toSet())).nextCardId)
    }

    @Test
    fun weiterlernenBleibtImGewaehltenThema() {
        assertEquals("wave", state(selected = setOf(Topic.ELLIOTT)).nextCardId)
    }

    @Test
    fun kartenErscheinenAuchOhneLesbarenFortschritt() {
        val state = state(understood = error)
        assertEquals(listOf(null, null, null), state.readyGroups().map { it.understood })
        assertNull(state.nextCardId)
        assertEquals(error, state.progressError)
    }

    @Test
    fun ladenUndFehlerDerKartenHabenVorrang() {
        assertEquals(LoadState.Loading, state(understood = LoadState.Loading).groups)
        assertEquals(error, theoryUiState(error, emptySet(), LoadState.Loading).groups)
    }

    private fun state(
        selected: Set<Topic> = emptySet(),
        understood: LoadState<Set<String>> = LoadState.Ready(emptySet()),
    ) = theoryUiState(LoadState.Ready(cards), selected, understood)

    private fun TheoryUiState.readyGroups() = (groups as LoadState.Ready).data

    private fun TheoryUiState.idsByTopic() = readyGroups().map { group -> group.topic to group.cards.map { it.id } }

    private fun card(id: String, topic: Topic) = TheoryCard(
        id = id, topic = topic, title = id, summary = "", bias = null, explanation = "",
        checklist = emptyList(), invalidation = "", commonMistake = "", reference = "",
    )
}
