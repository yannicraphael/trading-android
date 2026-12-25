package ch.privat.chartcraft.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.BuildConfig
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.market.MarketSource
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.PrimaryButton
import ch.privat.chartcraft.ui.components.ScreenHeader
import ch.privat.chartcraft.ui.components.SecondaryButton
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

@Composable
fun SettingsRoot(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
    backupViewModel: BackupViewModel = viewModel(factory = BackupViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val source by viewModel.source.collectAsStateWithLifecycle()
    val keyLost by viewModel.keyLost.collectAsStateWithLifecycle()
    val backup by backupViewModel.state.collectAsStateWithLifecycle()
    val backupActions = rememberBackupActions(backupViewModel)
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.settings), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            PriceSource(source, keyLost, state, onSave = viewModel::saveKey, onRemove = viewModel::removeKey)
            BackupSection(backup, backupActions)
            RestartAccount(state.accountMessage, onRestart = viewModel::restartAccount)
            AboutApp()
        }
    }
    backup.pending?.let {
        ImportDialog(it.changes, onConfirm = backupViewModel::confirmImport, onDismiss = backupViewModel::cancelImport)
    }
}

@Composable
private fun PriceSource(
    source: MarketSource,
    keyLost: Boolean,
    state: SettingsUiState,
    onSave: (String) -> Unit,
    onRemove: () -> Unit,
) {
    // Absichtlich nicht über das Ende der App hinaus gemerkt.
    var text by remember(source) { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        SectionTitle(stringResource(R.string.price_source_title))
        if (source == MarketSource.BITPANDA) {
            Text(stringResource(R.string.key_active), style = MaterialTheme.typography.bodyLarge)
            state.keyMessage?.let { MessageRow(it) }
            SecondaryButton(
                onClick = onRemove,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.touchTarget),
            ) { Text(stringResource(R.string.key_remove)) }
        } else {
            if (keyLost) MessageRow(SettingsMessage(R.string.key_lost, isError = true))
            Text(stringResource(R.string.key_intro), style = MaterialTheme.typography.bodyLarge)
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.key_label)) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                singleLine = true,
            )
            state.keyMessage?.let { MessageRow(it) }
            PrimaryButton(
                label = stringResource(if (state.checkingKey) R.string.key_checking else R.string.key_save),
                onClick = { onSave(text) },
                enabled = text.isNotBlank() && !state.checkingKey,
            )
            Note(stringResource(R.string.key_note))
        }
    }
}

@Composable
private fun RestartAccount(message: SettingsMessage?, onRestart: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        SectionTitle(stringResource(R.string.demo_title))
        message?.let { MessageRow(it) }
        SecondaryButton(
            onClick = { confirm = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Sizes.touchTarget),
        ) { Text(stringResource(R.string.restart_account)) }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.restart_title)) },
            text = { Text(stringResource(R.string.restart_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirm = false
                        onRestart()
                    },
                ) { Text(stringResource(R.string.restart_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
internal fun MessageRow(message: SettingsMessage) {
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

@Composable
private fun AboutApp() {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        SectionTitle(stringResource(R.string.about))
        Note(stringResource(R.string.version_label, BuildConfig.VERSION_NAME))
        Note(stringResource(R.string.disclaimer))
        Note(stringResource(R.string.live_price_source))
        Note(stringResource(R.string.price_source))
    }
}
