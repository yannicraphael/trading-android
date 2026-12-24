package ch.privat.chartcraft.feature.theory

import android.database.SQLException
import android.util.Log
import androidx.annotation.StringRes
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
import ch.privat.chartcraft.data.user.ProgressRepository
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.UiMessage
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val SELECTED_TOPICS = "selectedTopics"

/** Gehört zur Activity. Liste und Kartenansicht teilen sich darum dieselben geladenen Karten. */
class TheoryViewModel(
    private val content: ContentRepository,
    private val progress: ProgressRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val _cards = MutableStateFlow<LoadState<List<TheoryCard>>>(LoadState.Loading)
    val cards: StateFlow<LoadState<List<TheoryCard>>> = _cards.asStateFlow()

    /** IDs der verstandenen Karten. */
    private val _understood = MutableStateFlow<LoadState<Set<String>>>(LoadState.Loading)
    val understood: StateFlow<LoadState<Set<String>>> = _understood.asStateFlow()

    /** Karte, bei der das letzte Speichern fehlgeschlagen ist. */
    private val _saveFailedFor = MutableStateFlow<String?>(null)
    val saveFailedFor: StateFlow<String?> = _saveFailedFor.asStateFlow()

    private var progressJob: Job? = null

    /** Namen statt Enums, weil Android nur einfache Werte über das App-Ende hinweg aufbewahrt. */
    private val selectedNames = savedState.getStateFlow(SELECTED_TOPICS, ArrayList<String>())

    val state: StateFlow<TheoryUiState> = combine(cards, selectedNames, understood) { cards, names, understood ->
        theoryUiState(cards, names.toTopics(), understood)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, TheoryUiState())

    init {
        load()
        loadProgress()
    }

    fun load() {
        _cards.value = LoadState.Loading
        viewModelScope.launch {
            _cards.value = try {
                LoadState.Ready(content.loadCards())
            } catch (e: IOException) {
                loadError(R.string.theory_error, e)
            } catch (e: IllegalArgumentException) {
                loadError(R.string.theory_error, e)
            }
        }
    }

    fun loadProgress() {
        progressJob?.cancel()
        _understood.value = LoadState.Loading
        progressJob = viewModelScope.launch {
            try {
                progress.understoodCardIds.collect { _understood.value = LoadState.Ready(it) }
            } catch (e: SQLException) {
                _understood.value = loadError(R.string.progress_error, e)
            }
        }
    }

    fun setUnderstood(cardId: String, understood: Boolean) {
        viewModelScope.launch {
            _saveFailedFor.value = try {
                progress.setUnderstood(cardId, understood)
                null
            } catch (e: SQLException) {
                Log.e("ChartCraft", "Fortschritt nicht gespeichert", e)
                cardId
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

    private fun loadError(@StringRes textRes: Int, cause: Exception) =
        LoadState.Error(UiMessage(textRes), details = cause.toString())

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (checkNotNull(this[APPLICATION_KEY]) as ChartCraftApplication).container
                TheoryViewModel(container.content, container.progress, createSavedStateHandle())
            }
        }
    }
}

private fun List<String>.toTopics(): Set<Topic> = Topic.entries.filter { it.name in this }.toSet()
