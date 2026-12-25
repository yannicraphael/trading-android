package ch.privat.chartcraft.feature.book

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.privat.chartcraft.ChartCraftApplication
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.books.BookFiles
import ch.privat.chartcraft.data.books.PdfPage
import ch.privat.chartcraft.data.content.Book as SourceBook
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.UiMessage
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Zeigt eine Seite aus einem eigenen PDF. Angegeben und angezeigt wird immer die gedruckte Seitenzahl. */
class PdfViewModel(private val files: BookFiles) : ViewModel() {

    private val _page = MutableStateFlow<LoadState<PdfPage>>(LoadState.Loading)
    val page: StateFlow<LoadState<PdfPage>> = _page.asStateFlow()

    private var book: SourceBook? = null
    private var number = 1

    /** Gelesen wird vom Anfang an oder ab der letzten Seite, nicht ab einer Angabe in einem Kapitel. */
    private var isReading = false
    private var width = 0
    private var job: Job? = null

    /** Beginnt bei der gedruckten Seite [printed], mit null dort, wo zuletzt gelesen wurde. Eine Rotation behält die zuletzt gezeigte Seite. */
    fun open(book: SourceBook, printed: Int?, width: Int) {
        val isNew = this.book != book
        if (isNew) {
            isReading = printed == null
            number = printed?.let { it + files.offset(book) } ?: files.lastPage(book)
        }
        if (!isNew && width == this.width) return
        this.book = book
        this.width = width
        load()
    }

    fun printed(page: PdfPage): Int = page.number - (book?.let(files::offset) ?: 0)

    fun turn(by: Int) {
        number += by
        load()
    }

    fun goTo(printed: Int) {
        number = printed + (book?.let(files::offset) ?: 0)
        load()
    }

    /** Auf der jetzt gezeigten Seite steht [printed]. Danach stimmen auch alle anderen Sprünge, auch der zu [wanted]. */
    fun correct(printed: Int, wanted: Int?) {
        val current = book ?: return
        files.saveOffset(current, number - printed)
        goTo(wanted ?: printed)
    }

    fun load() {
        val current = book ?: return
        job?.cancel()
        job = viewModelScope.launch {
            _page.value = try {
                val loaded = files.page(current, number, width)
                number = loaded.number
                if (isReading) files.saveLastPage(current, number)
                LoadState.Ready(loaded)
            } catch (e: IOException) {
                Log.w("ChartCraft", "PDF nicht lesbar", e)
                LoadState.Error(UiMessage(R.string.pdf_error))
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                PdfViewModel((checkNotNull(this[APPLICATION_KEY]) as ChartCraftApplication).container.books)
            }
        }
    }
}
