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
import androidx.compose.ui.Alignment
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
import ch.privat.chartcraft.feature.trade.TradeViewModel
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.PrimaryButton
import ch.privat.chartcraft.ui.components.ScreenHeader
import ch.privat.chartcraft.ui.components.SecondaryButton
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

/** Das Menü oder die Seite [page] dahinter. */
@Composable
fun SettingsRoot(
    page: SettingsPage?,
    onOpen: (SettingsPage) -> Unit,
    onBack: () -> Unit,
    tradeViewModel: TradeViewModel,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
    backupViewModel: BackupViewModel = viewModel(factory = BackupViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val options by viewModel.options.collectAsStateWithLifecycle()
    val defaults by viewModel.defaults.collectAsStateWithLifecycle()
    val source by viewModel.source.collectAsStateWithLifecycle()
    val keyLost by viewModel.keyLost.collectAsStateWithLifecycle()
    val connectedBooks by viewModel.connectedBooks.collectAsStateWithLifecycle()
    val backup by backupViewModel.state.collectAsStateWithLifecycle()
    // Magnet und Zeichenleiste ändert auch der Chart, darum gehören sie ihm.
    val trade by tradeViewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(page?.titleRes ?: R.string.settings), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            when (page) {
                null -> SettingsMenu(
                    values = SettingsValues(
                        options = options,
                        defaults = defaults,
                        magnet = trade.magnet,
                        bar = trade.bar,
                        source = source,
                        connectedBooks = connectedBooks.size,
                        lastBackupAt = backup.lastBackupAt,
                        version = BuildConfig.VERSION_NAME,
                    ),
                    actions = SettingsActions(
                        onOptions = viewModel::setOptions,
                        onDefaults = viewModel::setDefaults,
                        onMagnet = tradeViewModel::setMagnet,
                        onOpen = onOpen,
                    ),
                )
                SettingsPage.TOOLBAR -> ToolbarPage(trade.bar, tradeViewModel::changeBar)
                SettingsPage.PRICES ->
                    PriceSource(source, keyLost, state, onSave = viewModel::saveKey, onRemove = viewModel::removeKey)
                SettingsPage.BOOKS -> OwnBooks(connectedBooks, state.bookMessage, viewModel)
                SettingsPage.BACKUP -> BackupSection(backup, rememberBackupActions(backupViewModel))
                SettingsPage.ABOUT -> AboutApp()
            }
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
    var isRemoving by rememberSaveable { mutableStateOf(false) }
    if (isRemoving) {
        RemoveKeyDialog(
            onConfirm = {
                isRemoving = false
                onRemove()
            },
            onDismiss = { isRemoving = false },
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        if (source == MarketSource.BITPANDA) {
            Text(stringResource(R.string.key_active), style = MaterialTheme.typography.bodyLarge)
            state.keyMessage?.let { MessageRow(it) }
            SecondaryButton(
                onClick = { isRemoving = true },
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

/** Der Schlüssel ist danach weg und muss für Bitpanda neu eingegeben werden. */
@Composable
private fun RemoveKeyDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.key_remove_title)) },
    text = { Text(stringResource(R.string.key_remove_text)) },
    confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.key_remove)) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
)

@Composable
internal fun MessageRow(message: SettingsMessage) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(if (message.isError) R.drawable.ic_warning else R.drawable.ic_check),
            contentDescription = null,
            tint = if (message.isError) MaterialTheme.colorScheme.error else ChartCraftTheme.trading.bullish,
        )
        Text(stringResource(message.textRes), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AboutApp() {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Note(stringResource(R.string.version_label, BuildConfig.VERSION_NAME))
        Note(stringResource(R.string.disclaimer))
        Note(stringResource(R.string.live_price_source))
        Note(stringResource(R.string.price_source))
        Note(stringResource(R.string.font_source))
    }
}
