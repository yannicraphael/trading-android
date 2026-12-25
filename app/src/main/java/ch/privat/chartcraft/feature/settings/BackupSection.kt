package ch.privat.chartcraft.feature.settings

import android.content.ActivityNotFoundException
import android.provider.DocumentsContract
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.annotation.PluralsRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.backup.BackupChanges
import ch.privat.chartcraft.data.user.backup.Changes
import ch.privat.chartcraft.domain.DateFormat
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.PrimaryButton
import ch.privat.chartcraft.ui.components.SecondaryButton
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

/** Vorschlag für die erste Auswahl. Fehlt der Ordner, beginnt Android am zuletzt benutzten Ort. */
private val DocumentsFolder =
    DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents")

/** Öffnet die Ordner- und Dateiauswahl von Android. Ein Abbruch dort ist kein Fehler und bleibt ohne Meldung. */
class BackupActions(val onExport: () -> Unit, val onChooseFolder: () -> Unit, val onImport: () -> Unit)

@Composable
fun rememberBackupActions(viewModel: BackupViewModel): BackupActions {
    val folderLauncher = rememberLauncherForActivityResult(OpenDocumentTree()) { folder ->
        if (folder != null) viewModel.useFolder(folder)
    }
    val importLauncher = rememberLauncherForActivityResult(OpenDocument()) { file ->
        if (file != null) viewModel.check(file)
    }
    return remember(viewModel, folderLauncher, importLauncher) {
        val chooseFolder = { folderLauncher.launchOrElse(DocumentsFolder, viewModel::showNoFilePicker) }
        BackupActions(
            onExport = { if (viewModel.state.value.folder == null) chooseFolder() else viewModel.export() },
            onChooseFolder = chooseFolder,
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
fun BackupSection(state: BackupUiState, actions: BackupActions) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Text(
            text = state.lastBackupAt?.let { stringResource(R.string.backup_last, DateFormat.minute(it)) }
                ?: stringResource(R.string.backup_never),
            style = MaterialTheme.typography.bodyLarge,
        )
        FolderCard(state.folder, onChoose = actions.onChooseFolder, enabled = !state.busy)
        PrimaryButton(
            label = stringResource(if (state.busy) R.string.backup_busy else R.string.backup_export),
            onClick = actions.onExport,
            enabled = !state.busy,
        )
        state.message?.let { MessageRow(it) }
        SecondaryButton(
            onClick = actions.onImport,
            enabled = !state.busy,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Sizes.touchTarget),
        ) { Text(stringResource(R.string.backup_import)) }
        Note(stringResource(R.string.backup_unencrypted))
    }
}

@Composable
private fun FolderCard(folder: String?, onChoose: () -> Unit, enabled: Boolean) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.padding(start = Spacing.l, end = Spacing.xs, top = Spacing.s, bottom = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.backup_folder),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = folder ?: stringResource(R.string.backup_folder_none),
                style = MaterialTheme.typography.titleSmall,
            )
        }
        TextButton(onClick = onChoose, enabled = enabled, modifier = Modifier.heightIn(min = Sizes.touchTarget)) {
            Text(stringResource(if (folder == null) R.string.backup_folder_choose else R.string.backup_folder_change))
        }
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
                ChangesLine(R.plurals.account_count, changes.accounts)
                ChangesLine(R.plurals.deposit_count, changes.deposits)
                ChangesLine(R.plurals.replay_count, changes.replays)
                ChangesLine(R.plurals.order_count, changes.orders)
                ChangesLine(R.plurals.position_count, changes.positions)
                ChangesLine(R.plurals.chart_drawing_count, changes.drawings)
                ChangesLine(R.plurals.note_count, changes.notes)
                ChangesLine(R.plurals.alert_count, changes.alerts)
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
