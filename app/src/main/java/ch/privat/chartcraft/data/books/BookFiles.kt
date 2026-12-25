package ch.privat.chartcraft.data.books

import android.content.ContentResolver
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import ch.privat.chartcraft.data.content.Book
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * So viele Seiten stehen in der PDF-Ausgabe vor der Buchseite 1, verglichen mit den gedruckten Seitenzahlen der ganzen
 * Bücher. Für andere Ausgaben lässt es sich in der App korrigieren.
 */
internal val Book.usualOffset: Int
    get() = when (this) {
        Book.MURPHY -> 1
        Book.SALOMON, Book.ROLLER -> 2
    }

/** Eine gezeichnete Seite. [number] zählt ab 1 in der Datei, nicht im gedruckten Buch. */
class PdfPage(val image: Bitmap, val number: Int, val count: Int)

/**
 * Eigene PDF-Dateien. Die App liest sie nur zur Anzeige und kopiert nichts. Gespeichert sind einzig der Verweis und
 * die Seitenverschiebung, beides nur auf diesem Gerät und nicht in der Sicherung.
 */
class BookFiles(private val files: ContentResolver, private val preferences: SharedPreferences) {

    private val _connected = MutableStateFlow(Book.entries.filter { uriOf(it) != null }.toSet())
    val connected: StateFlow<Set<Book>> = _connected.asStateFlow()

    private val _lastPrinted = MutableStateFlow(lastPrinted())

    /** Zuletzt gelesene gedruckte Seite der verbundenen Bücher. Sprünge aus einem Kapitel zählen nicht. */
    val lastPrinted: StateFlow<Map<Book, Int>> = _lastPrinted.asStateFlow()

    private fun lastPrinted(): Map<Book, Int> =
        _connected.value.associateWith { lastPage(it) - offset(it) }

    /** Seite in der Datei, 1 vor dem ersten Lesen. */
    fun lastPage(book: Book): Int = preferences.getInt("page-${book.name}", 1)

    fun saveLastPage(book: Book, number: Int) {
        preferences.edit().putInt("page-${book.name}", number).apply()
        _lastPrinted.value = lastPrinted()
    }

    private fun uriOf(book: Book): Uri? = preferences.getString("pdf-${book.name}", null)?.let(Uri::parse)

    /** Merkt sich die Datei, falls sie sich als PDF öffnen lässt. */
    suspend fun connect(book: Book, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val isReadable = try {
            files.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            open(uri) { it.pageCount > 0 }
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
        if (isReadable) {
            release(uriOf(book).takeIf { it != uri })
            preferences.edit().putString("pdf-${book.name}", uri.toString()).remove("offset-${book.name}").apply()
            _connected.update { it + book }
            saveLastPage(book, 1)
        }
        isReadable
    }

    fun disconnect(book: Book) {
        release(uriOf(book))
        preferences.edit().remove("pdf-${book.name}").remove("offset-${book.name}").apply()
        _connected.update { it - book }
        _lastPrinted.value = lastPrinted()
    }

    private fun release(uri: Uri?) {
        if (uri == null) return
        try {
            files.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Die Erlaubnis gab es schon nicht mehr.
        }
    }

    fun offset(book: Book): Int = preferences.getInt("offset-${book.name}", book.usualOffset)

    fun saveOffset(book: Book, offset: Int) {
        preferences.edit().putInt("offset-${book.name}", offset).apply()
        _lastPrinted.value = lastPrinted()
    }

    /** Zeichnet eine Seite in der gewünschten Breite. Ausserhalb der Datei gilt die nächste vorhandene Seite. */
    suspend fun page(book: Book, number: Int, width: Int): PdfPage = withContext(Dispatchers.IO) {
        val uri = uriOf(book) ?: throw FileNotFoundException(book.name)
        try {
            open(uri) { pdf ->
                val index = (number - 1).coerceIn(0, pdf.pageCount - 1)
                pdf.openPage(index).use { page ->
                    val image = Bitmap.createBitmap(width, width * page.height / page.width, Bitmap.Config.ARGB_8888)
                    // Ohne weissen Grund wäre die Schrift im Dark Mode nicht zu lesen.
                    image.eraseColor(Color.WHITE)
                    page.render(image, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    PdfPage(image, index + 1, pdf.pageCount)
                }
            }
        } catch (e: SecurityException) {
            throw IOException(e)
        }
    }

    private fun <T> open(uri: Uri, read: (PdfRenderer) -> T): T {
        val file = files.openFileDescriptor(uri, "r") ?: throw FileNotFoundException(uri.toString())
        return file.use { PdfRenderer(it).use(read) }
    }
}

/** Erste Seiten der Bereiche in «68-72, 97». */
fun startPages(pages: String): List<Pair<String, Int>> =
    pages.split(", ").mapNotNull { range -> range.substringBefore('-').toIntOrNull()?.let { range to it } }
