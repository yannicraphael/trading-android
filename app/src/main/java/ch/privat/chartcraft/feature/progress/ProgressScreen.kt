package ch.privat.chartcraft.feature.progress

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.BuildConfig
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.TheoryCard
import ch.privat.chartcraft.domain.TradeStats
import ch.privat.chartcraft.feature.theory.TheoryViewModel
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

enum class ProgressSection(@StringRes val labelRes: Int) {
    MASTERY(R.string.section_mastery),
    REFERENCE(R.string.section_reference),
}

@Composable
fun ProgressRoot(
    onOpenCard: (String) -> Unit,
    onStartQuiz: () -> Unit,
    viewModel: TheoryViewModel = viewModel(factory = TheoryViewModel.Factory),
    masteryViewModel: MasteryViewModel = viewModel(factory = MasteryViewModel.Factory),
    simulatorViewModel: SimulatorStatsViewModel = viewModel(factory = SimulatorStatsViewModel.Factory),
    backupViewModel: BackupViewModel = viewModel(factory = BackupViewModel.Factory),
) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val mastery by masteryViewModel.state.collectAsStateWithLifecycle()
    val simulator by simulatorViewModel.state.collectAsStateWithLifecycle()
    val backup by backupViewModel.state.collectAsStateWithLifecycle()
    val backupActions = rememberBackupActions(backupViewModel)
    var section by rememberSaveable { mutableStateOf(ProgressSection.MASTERY) }
    ProgressScreen(
        section = section,
        cards = cards,
        mastery = mastery,
        simulator = simulator,
        backup = backup,
        onSelectSection = { section = it },
        onExport = backupActions.onExport,
        onImport = {
            // Dort erscheint nachher die Meldung zum Import.
            section = ProgressSection.MASTERY
            backupActions.onImport()
        },
        onOpenCard = onOpenCard,
        onRetry = viewModel::load,
        onRetryMastery = masteryViewModel::load,
        onStartQuiz = onStartQuiz,
    )
    backup.pending?.let {
        ImportDialog(it.changes, onConfirm = backupViewModel::confirmImport, onDismiss = backupViewModel::cancelImport)
    }
}

@Composable
fun ProgressScreen(
    section: ProgressSection,
    cards: LoadState<List<TheoryCard>>,
    mastery: LoadState<List<TopicMastery>>,
    simulator: LoadState<TradeStats?>,
    backup: BackupUiState,
    onSelectSection: (ProgressSection) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onOpenCard: (String) -> Unit,
    onRetry: () -> Unit,
    onRetryMastery: () -> Unit,
    onStartQuiz: () -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.l)) {
        item(key = "title") {
            Row(
                modifier = Modifier.padding(start = Spacing.l, top = Spacing.s, end = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.tab_progress),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                BackupMenu(enabled = !backup.busy, onImport = onImport)
            }
        }
        stickyHeader(key = "sections") { SectionSwitch(section, onSelectSection) }

        when (section) {
            ProgressSection.MASTERY -> {
                item(key = "mastery") { MasterySection(mastery, onRetryMastery, onStartQuiz) }
                item(key = "simulator") {
                    SimulatorSection(simulator, Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m))
                }
                item(key = "backup") {
                    BackupSection(backup, onExport, Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m))
                }
                item(key = "about") { AboutApp() }
            }
            ProgressSection.REFERENCE -> reference(cards, onOpenCard, onRetry)
        }
    }
}

@Composable
private fun SectionSwitch(selected: ProgressSection, onSelect: (ProgressSection) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = Spacing.l, vertical = Spacing.s),
    ) {
        ProgressSection.entries.forEachIndexed { index, section ->
            SegmentedButton(
                selected = section == selected,
                onClick = { onSelect(section) },
                shape = SegmentedButtonDefaults.itemShape(index, ProgressSection.entries.size),
                modifier = Modifier.heightIn(min = Sizes.touchTarget),
                label = { LimitedFontScale { Text(stringResource(section.labelRes)) } },
            )
        }
    }
}

@Composable
private fun AboutApp() {
    Column(
        modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        listOf(
            stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
            stringResource(R.string.disclaimer),
            stringResource(R.string.price_source),
        ).forEach {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
