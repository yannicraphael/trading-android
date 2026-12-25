package ch.privat.chartcraft.feature.book

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.privat.chartcraft.ChartCraftApplication
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.books.BookFiles
import ch.privat.chartcraft.data.content.Book as SourceBook
import ch.privat.chartcraft.data.content.ContentRepository
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.UiMessage
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val QUERY = "bookQuery"

/** Gehört zur Activity. Inhaltsverzeichnis, Kapitel und Anhang teilen sich dasselbe geladene Buch. */
class BookViewModel(
    private val content: ContentRepository,
    private val savedState: SavedStateHandle,
    files: BookFiles,
) : ViewModel() {

    private val _book = MutableStateFlow<LoadState<Book>>(LoadState.Loading)
    val book: StateFlow<LoadState<Book>> = _book.asStateFlow()

    /** Bücher, die es als eigenes PDF auf diesem Gerät gibt. */
    val connectedBooks: StateFlow<Set<SourceBook>> = files.connected

    /** Zuletzt gelesene gedruckte Seite der eigenen Bücher. */
    val lastPages: StateFlow<Map<SourceBook, Int>> = files.lastPrinted

    /** Text im Suchfeld. */
    val query: StateFlow<String> = savedState.getStateFlow(QUERY, "")

    init {
        load()
    }

    fun load() {
        _book.value = LoadState.Loading
        viewModelScope.launch {
            _book.value = try {
                LoadState.Ready(bookOf(content.loadCards(), content.loadQuestions()))
            } catch (e: IOException) {
                loadError(e)
            } catch (e: IllegalArgumentException) {
                loadError(e)
            }
        }
    }

    fun search(text: String) {
        savedState[QUERY] = text
    }

    private fun loadError(cause: Exception) =
        LoadState.Error(UiMessage(R.string.book_error), details = cause.toString())

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as ChartCraftApplication
                BookViewModel(app.container.content, createSavedStateHandle(), app.container.books)
            }
        }
    }
}
