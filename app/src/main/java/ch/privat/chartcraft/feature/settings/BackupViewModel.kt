package ch.privat.chartcraft.feature.settings

import android.content.ContentResolver
import android.database.SQLException
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.privat.chartcraft.ChartCraftApplication
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.backup.BackupChanges
import ch.privat.chartcraft.data.user.backup.BackupFolder
import ch.privat.chartcraft.data.user.backup.BackupProblem
import ch.privat.chartcraft.data.user.backup.BackupRepository
import ch.privat.chartcraft.data.user.backup.FolderLostException
import ch.privat.chartcraft.data.user.backup.InvalidBackupException
import ch.privat.chartcraft.data.user.backup.LastBackup
import ch.privat.chartcraft.data.user.backup.UserData
import ch.privat.chartcraft.domain.DateFormat
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BackupUiState(
    val lastBackupAt: Long? = null,
    /** null, solange kein Ordner gewählt ist. */
    val folder: String? = null,
    val busy: Boolean = false,
    val message: SettingsMessage? = null,
    /** Geprüfte Datei, die auf die Bestätigung wartet. */
    val pending: PendingImport? = null,
)

data class PendingImport(val data: UserData, val changes: BackupChanges)

class BackupViewModel(
    private val repository: BackupRepository,
    private val lastBackup: LastBackup,
    private val folder: BackupFolder,
    private val files: ContentResolver,
) : ViewModel() {

    private val _state = MutableStateFlow(BackupUiState(lastBackupAt = lastBackup.at, folder = folder.name))
    val state: StateFlow<BackupUiState> = _state.asStateFlow()

    /** Der erste gewählte Ordner gehört zum Tipp auf «Jetzt sichern», darum folgt die Sicherung gleich. */
    fun useFolder(uri: Uri) {
        val isFirst = _state.value.folder == null
        runTask(errorRes = R.string.backup_folder_error) {
            folder.use(uri)
            _state.update { it.copy(folder = folder.name) }
            if (isFirst) save()
        }
    }

    fun export() = runTask(errorRes = R.string.backup_export_error) { save() }

    private suspend fun save() {
        val day = DateFormat.fileDay(System.currentTimeMillis())
        val createdAt = folder.create("chartcraft-sicherung-$day.json") { file ->
            repository.export({ files.openOutputStream(file, "wt") }, { files.openInputStream(file) })
        }
        lastBackup.at = createdAt
        _state.update { it.copy(lastBackupAt = createdAt, message = SettingsMessage(R.string.backup_saved, false)) }
    }

    fun check(file: Uri) = runTask(errorRes = R.string.backup_import_error) {
        val data = repository.read { files.openInputStream(file) }
        val changes = repository.preview(data)
        _state.update {
            if (changes.isEmpty) {
                it.copy(message = SettingsMessage(R.string.backup_nothing_new, isError = false))
            } else {
                it.copy(pending = PendingImport(data, changes))
            }
        }
    }

    fun confirmImport() {
        val pending = _state.value.pending ?: return
        _state.update { it.copy(pending = null) }
        runTask(errorRes = R.string.backup_import_error) {
            repository.import(pending.data)
            _state.update { it.copy(message = SettingsMessage(R.string.backup_imported, isError = false)) }
        }
    }

    fun cancelImport() = _state.update { it.copy(pending = null) }

    fun showNoFilePicker() =
        _state.update { it.copy(message = SettingsMessage(R.string.backup_no_picker, isError = true)) }

    private fun runTask(@StringRes errorRes: Int, block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: InvalidBackupException) {
                fail(e.problem.textRes, e)
            } catch (e: FolderLostException) {
                folder.forget()
                _state.update { it.copy(folder = null) }
                fail(R.string.backup_folder_lost, e)
            } catch (e: IOException) {
                fail(errorRes, e)
            } catch (e: SQLException) {
                fail(errorRes, e)
            } catch (e: SecurityException) {
                fail(errorRes, e)
            } catch (e: IllegalArgumentException) {
                // Manche Datei-Apps melden so, dass es die Datei nicht mehr gibt.
                fail(errorRes, e)
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    private fun fail(@StringRes textRes: Int, cause: Exception) {
        Log.e("ChartCraft", "Sicherung fehlgeschlagen", cause)
        _state.update { it.copy(message = SettingsMessage(textRes, isError = true)) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as ChartCraftApplication
                BackupViewModel(app.container.backup, app.container.lastBackup, app.container.backupFolder, app.contentResolver)
            }
        }
    }
}

private val BackupProblem.textRes: Int
    @StringRes get() = when (this) {
        BackupProblem.NOT_A_BACKUP -> R.string.backup_not_a_backup
        BackupProblem.NEWER_APP_VERSION -> R.string.backup_newer_version
    }
