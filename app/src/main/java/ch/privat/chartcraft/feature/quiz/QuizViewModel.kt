package ch.privat.chartcraft.feature.quiz

import android.database.SQLException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.privat.chartcraft.ChartCraftApplication
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.ContentRepository
import ch.privat.chartcraft.data.content.QuizQuestion
import ch.privat.chartcraft.data.user.QuizRepository
import ch.privat.chartcraft.data.user.QuizSettings
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.UiMessage
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Gehört zur Activity, damit auch die Regelkarten ein Quiz starten können. */
class QuizViewModel(
    private val content: ContentRepository,
    private val repository: QuizRepository,
    private val settings: QuizSettings,
) : ViewModel() {

    private val _state = MutableStateFlow<LoadState<QuizUiState>>(LoadState.Loading)
    val state: StateFlow<LoadState<QuizUiState>> = _state.asStateFlow()

    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    private var questions = emptyList<QuizQuestion>()
    private var active: ActiveQuiz? = null

    /** Sperrt weitere Aktionen, solange gespeichert wird. So zählt ein Doppeltipp nur einmal. */
    private var busy = false

    init {
        load()
    }

    /** Lädt die Fragen und führt einen angefangenen Durchgang weiter. */
    fun load() {
        _state.value = LoadState.Loading
        viewModelScope.launch {
            try {
                questions = content.loadQuestions()
                active = repository.resume()?.toActive(questions)
                active?.let { finishIfComplete(it) }
                showState()
            } catch (e: IOException) {
                showLoadError(e)
            } catch (e: IllegalArgumentException) {
                showLoadError(e)
            } catch (e: SQLException) {
                showLoadError(e)
            }
        }
    }

    fun toggleTopic(topic: Topic) = selectTopics(settings.topics.let { if (topic in it) it - topic else it + topic })

    fun clearTopics() = selectTopics(emptySet())

    private fun selectTopics(topics: Set<Topic>) {
        settings.topics = topics
        showState()
    }

    fun start() = start(settings.topics)

    /** Läuft bereits ein Quiz, bleibt es bestehen. */
    fun start(topics: Set<Topic>) {
        if (active?.current != null) return
        startWith { selectQuestions(questions, topics, repository.lastAnswers()) }
    }

    fun repeatMistakes() {
        val mistakes = active?.let { quiz -> quiz.questions.filter { quiz.answers[it.id]?.correct == false } }
        if (!mistakes.isNullOrEmpty()) startWith { mistakes.shuffled() }
    }

    private fun startWith(select: suspend () -> List<QuizQuestion>) = save {
        val selected = select()
        if (selected.isNotEmpty()) active = repository.start(selected.map { it.id }).toActive(questions)
    }

    fun answer(choiceId: String?) {
        val quiz = active ?: return
        val question = quiz.current ?: return
        if (question.id in quiz.answers) return
        save {
            val answer = repository.answer(quiz.sessionId, question, choiceId)
            active = quiz.copy(answers = quiz.answers + (question.id to answer))
        }
    }

    fun next() {
        val quiz = active ?: return
        if (quiz.current?.id !in quiz.answers) return
        save {
            val advanced = quiz.copy(position = quiz.position + 1)
            finishIfComplete(advanced)
            active = advanced
        }
    }

    /** Beendet den Durchgang vorzeitig. Gegebene Antworten bleiben gespeichert. */
    fun abort() {
        val quiz = active ?: return
        save {
            repository.finish(quiz.sessionId)
            active = null
        }
    }

    fun closeSummary() {
        active = null
        showState()
    }

    private suspend fun finishIfComplete(quiz: ActiveQuiz) {
        if (quiz.current == null) repository.finish(quiz.sessionId)
    }

    private fun save(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            _saveFailed.value = try {
                block()
                false
            } catch (e: SQLException) {
                Log.e("ChartCraft", "Quiz nicht gespeichert", e)
                true
            } finally {
                busy = false
            }
            showState()
        }
    }

    private fun showState() {
        val topics = settings.topics
        // Sind die Fragen noch nicht geladen, bleibt der Ladezustand oder Fehler stehen.
        if (questions.isEmpty()) return
        val available = questions.count { topics.isEmpty() || it.topic in topics }
        _state.value = LoadState.Ready(
            active?.toUiState() ?: QuizUiState.Setup(topics, length = minOf(available, QUIZ_LENGTH)),
        )
    }

    private fun showLoadError(cause: Exception) {
        _state.value = LoadState.Error(UiMessage(R.string.quiz_error), details = cause.toString())
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (checkNotNull(this[APPLICATION_KEY]) as ChartCraftApplication).container
                QuizViewModel(container.content, container.quiz, container.quizSettings)
            }
        }
    }
}
