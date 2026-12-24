package ch.privat.chartcraft.feature.progress

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.BuildConfig
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.TheoryCard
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
    viewModel: TheoryViewModel = viewModel(factory = TheoryViewModel.Factory),
) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    var section by rememberSaveable { mutableStateOf(ProgressSection.MASTERY) }
    ProgressScreen(
        section = section,
        cards = cards,
        onSelectSection = { section = it },
        onOpenCard = onOpenCard,
        onRetry = viewModel::load,
    )
}

@Composable
fun ProgressScreen(
    section: ProgressSection,
    cards: LoadState<List<TheoryCard>>,
    onSelectSection: (ProgressSection) -> Unit,
    onOpenCard: (String) -> Unit,
    onRetry: () -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.l)) {
        item(key = "title") {
            Text(
                text = stringResource(R.string.tab_progress),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier
                    .padding(start = Spacing.l, top = Spacing.l, end = Spacing.l)
                    .semantics { heading() },
            )
        }
        stickyHeader(key = "sections") { SectionSwitch(section, onSelectSection) }

        when (section) {
            ProgressSection.MASTERY -> item(key = "mastery") { MasteryPlaceholder() }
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

/** Der Lernstand folgt mit dem Quiz, bis dahin steht hier ein Hinweis. */
@Composable
private fun MasteryPlaceholder() {
    Column(
        modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Text(stringResource(R.string.progress_placeholder), style = MaterialTheme.typography.bodyLarge)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            listOf(
                stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
                stringResource(R.string.disclaimer),
            ).forEach {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
