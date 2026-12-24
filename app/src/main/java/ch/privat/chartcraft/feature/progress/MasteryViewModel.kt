package ch.privat.chartcraft.feature.progress

import android.database.SQLException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.privat.chartcraft.ChartCraftApplication
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.QuizRepository
import ch.privat.chartcraft.domain.MasteryLevel
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.domain.masteryOf
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.UiMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** [fraction] ist der Anteil richtiger Antworten oder null, solange es zu wenige sind. */
data class TopicMastery(val topic: Topic, val level: MasteryLevel, val fraction: Double?, val answers: Int)

internal fun topicMastery(topic: Topic, recent: List<Boolean>): TopicMastery {
    val correct = recent.count { it }
    val level = masteryOf(correct, recent.size)
    val fraction = if (level == MasteryLevel.NEW) null else correct.toDouble() / recent.size
    return TopicMastery(topic, level, fraction, recent.size)
}

class MasteryViewModel(private val quiz: QuizRepository) : ViewModel() {

    private val _state = MutableStateFlow<LoadState<List<TopicMastery>>>(LoadState.Loading)
    val state: StateFlow<LoadState<List<TopicMastery>>> = _state.asStateFlow()

    private var job: Job? = null

    init {
        load()
    }

    fun load() {
        job?.cancel()
        _state.value = LoadState.Loading
        job = viewModelScope.launch {
            try {
                quiz.recentAnswers.collect { recent ->
                    _state.value = LoadState.Ready(recent.map { (topic, answers) -> topicMastery(topic, answers) })
                }
            } catch (e: SQLException) {
                _state.value = LoadState.Error(UiMessage(R.string.progress_error), details = e.toString())
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                MasteryViewModel((checkNotNull(this[APPLICATION_KEY]) as ChartCraftApplication).container.quiz)
            }
        }
    }
}
