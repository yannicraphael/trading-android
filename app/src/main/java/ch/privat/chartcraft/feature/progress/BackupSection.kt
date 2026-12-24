package ch.privat.chartcraft.feature.progress

import android.content.ActivityNotFoundException
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.annotation.PluralsRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.backup.BackupChanges
import ch.privat.chartcraft.data.user.backup.Changes
import ch.privat.chartcraft.domain.DateFormat
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

/** Öffnet die Dateiauswahl von Android. Ein Abbruch dort ist kein Fehler und bleibt ohne Meldung. */
class BackupActions(val onExport: () -> Unit, val onImport: () -> Unit)

@Composable
fun rememberBackupActions(viewModel: BackupViewModel): BackupActions {
    val exportLauncher = rememberLauncherForActivityResult(CreateDocument("application/json")) { file ->
        if (file != null) viewModel.export(file)
    }
    val importLauncher = rememberLauncherForActivityResult(OpenDocument()) { file ->
        if (file != null) viewModel.check(file)
    }
    return remember(viewModel, exportLauncher, importLauncher) {
        BackupActions(
            onExport = {
                val day = DateFormat.fileDay(System.currentTimeMillis())
                exportLauncher.launchOrElse("chartcraft-sicherung-$day.json", viewModel::showNoFilePicker)
            },
            // Alle Dateitypen, weil manche Apps JSON-Dateien nicht als solche erkennen. Geprüft wird der Inhalt.
            onImport = { importLauncher.launchOrElse(arrayOf("*/*"), viewModel::showNoFilePicker) },
        )
    }
}

private fun <I> ManagedActivityResultLauncher<I, *>.launchOrElse(input: I, onMissingApp: () -> Unit) {
    try {
        launch(input)
    } catch (_: ActivityNotFoundException) {
        onMissingApp()
    }
}

@Composable
fun BackupMenu(enabled: Boolean, onImport: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.more_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.backup_import)) },
                enabled = enabled,
                onClick = {
                    expanded = false
                    onImport()
                },
            )
        }
    }
}

@Composable
fun BackupSection(state: BackupUiState, onExport: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        SectionTitle(stringResource(R.string.backup_title))
        Text(
            text = state.lastBackupAt?.let { stringResource(R.string.backup_last, DateFormat.day(it)) }
                ?: stringResource(R.string.backup_never),
            style = MaterialTheme.typography.bodyLarge,
        )
        Button(
            onClick = onExport,
            enabled = !state.busy,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Sizes.primaryButton),
        ) {
            Text(stringResource(if (state.busy) R.string.backup_busy else R.string.backup_export))
        }
        state.message?.let { BackupMessageRow(it) }
        Text(
            text = stringResource(R.string.backup_unencrypted),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BackupMessageRow(message: BackupMessage) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Icon(
            painter = painterResource(if (message.isError) R.drawable.ic_warning else R.drawable.ic_check),
            contentDescription = null,
            tint = if (message.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
        Text(stringResource(message.textRes), style = MaterialTheme.typography.bodyLarge)
    }
}

/** Vorschau: Erst die Bestätigung hier ändert Daten. */
@Composable
fun ImportDialog(changes: BackupChanges, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_preview_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                ChangesLine(R.plurals.card_count, changes.cards)
                ChangesLine(R.plurals.quiz_session_count, changes.quizSessions)
                ChangesLine(R.plurals.quiz_answer_count, changes.quizAnswers)
                ChangesLine(R.plurals.sim_session_count, changes.simSessions)
                ChangesLine(R.plurals.sim_trade_count, changes.simTrades)
                ChangesLine(R.plurals.sim_drawing_count, changes.simDrawings)
                Text(stringResource(R.string.backup_preview_note), Modifier.padding(top = Spacing.s))
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.backup_preview_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ChangesLine(@PluralsRes nameRes: Int, changes: Changes<*>) {
    if (changes.total == 0) return
    val name = pluralStringResource(nameRes, changes.total, changes.total)
    Text(
        if (changes.updated.isEmpty()) {
            stringResource(R.string.backup_preview_new, name, changes.added.size)
        } else {
            stringResource(R.string.backup_preview_new_updated, name, changes.added.size, changes.updated.size)
        },
    )
}
