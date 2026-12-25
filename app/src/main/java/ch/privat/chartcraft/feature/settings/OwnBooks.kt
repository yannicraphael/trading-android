package ch.privat.chartcraft.feature.settings

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.Book
import ch.privat.chartcraft.feature.book.titleRes
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

/** Verknüpft eigene PDFs mit den Seitenangaben der Kapitel. */
@Composable
internal fun OwnBooks(connected: Set<Book>, message: SettingsMessage?, viewModel: SettingsViewModel) {
    // Die Auswahl läuft in einer anderen App. Bis zur Antwort muss klar bleiben, für welches Buch sie ist.
    var choosing by rememberSaveable { mutableStateOf<Book?>(null) }
    val launcher = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        val book = choosing
        if (uri != null && book != null) viewModel.connectBook(book, uri)
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        SectionTitle(stringResource(R.string.own_books))
        Note(stringResource(R.string.own_books_note))
        Book.entries.forEach { book ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(book.titleRes), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                TextButton(
                    onClick = {
                        if (book in connected) {
                            viewModel.disconnectBook(book)
                        } else {
                            choosing = book
                            try {
                                launcher.launch(arrayOf("application/pdf"))
                            } catch (_: ActivityNotFoundException) {
                                viewModel.showNoFilePicker()
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.touchTarget),
                ) { Text(stringResource(if (book in connected) R.string.pdf_remove else R.string.pdf_choose)) }
            }
        }
        message?.let { MessageRow(it) }
    }
}
