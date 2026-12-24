package ch.privat.chartcraft.feature.theory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.privat.chartcraft.ChartCraftApplication
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.ContentRepository
import ch.privat.chartcraft.data.content.TheoryCard
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.UiMessage
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val SELECTED_TOPICS = "selectedTopics"

class TheoryViewModel(
    private val content: ContentRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val cards = MutableStateFlow<LoadState<List<TheoryCard>>>(LoadState.Loading)

    /** Namen statt Enums, weil Android nur einfache Werte über das App-Ende hinweg aufbewahrt. */
    private val selectedNames = savedState.getStateFlow(SELECTED_TOPICS, ArrayList<String>())

    val state: StateFlow<TheoryUiState> = combine(cards, selectedNames) { cards, names ->
        val selected = names.toTopics()
        TheoryUiState(
            selected = selected,
            groups = when (cards) {
                LoadState.Loading -> LoadState.Loading
                is LoadState.Error -> cards
                is LoadState.Ready -> LoadState.Ready(groupCards(cards.data, selected))
            },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, TheoryUiState())

    init {
        load()
    }

    fun load() {
        cards.value = LoadState.Loading
        viewModelScope.launch {
            cards.value = try {
                LoadState.Ready(content.loadCards())
            } catch (e: IOException) {
                loadError(e)
            } catch (e: IllegalArgumentException) {
                loadError(e)
            }
        }
    }

    fun toggleTopic(topic: Topic) {
        val selected = selectedNames.value.toTopics()
        select(if (topic in selected) selected - topic else selected + topic)
    }

    fun clearFilter() = select(emptySet())

    private fun select(topics: Set<Topic>) {
        savedState[SELECTED_TOPICS] = ArrayList(topics.map { it.name })
    }

    private fun loadError(cause: Exception) =
        LoadState.Error(UiMessage(R.string.theory_error), details = cause.toString())

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[APPLICATION_KEY]) as ChartCraftApplication
                TheoryViewModel(application.container.content, createSavedStateHandle())
            }
        }
    }
}

private fun List<String>.toTopics(): Set<Topic> = Topic.entries.filter { it.name in this }.toSet()
