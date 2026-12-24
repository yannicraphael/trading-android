package ch.privat.chartcraft.feature.theory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.TheoryCard
import ch.privat.chartcraft.ui.components.ChecklistItem
import ch.privat.chartcraft.ui.components.EmptyState
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.RuleChecklist
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.components.map
import ch.privat.chartcraft.ui.theme.Spacing

private val SkeletonHeights = listOf(24.dp, 120.dp, 240.dp, 80.dp)

@Composable
fun TheoryDetailRoot(
    cardId: String,
    onBack: () -> Unit,
    viewModel: TheoryViewModel = viewModel(factory = TheoryViewModel.Factory),
) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    TheoryDetailScreen(
        card = cards.map { all -> all.find { it.id == cardId } },
        onBack = onBack,
        onRetry = viewModel::load,
    )
}

/** Der Inhalt von [card] ist null, wenn es die Karte nach einem App-Update nicht mehr gibt. */
@Composable
fun TheoryDetailScreen(card: LoadState<TheoryCard?>, onBack: () -> Unit, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        DetailHeader(title = (card as? LoadState.Ready)?.data?.title.orEmpty(), onBack = onBack)
        StateContainer(state = card, onRetry = onRetry, skeleton = { DetailSkeleton() }) { loaded ->
            if (loaded == null) {
                EmptyState(
                    text = stringResource(R.string.card_missing),
                    actionLabel = stringResource(R.string.card_missing_action),
                    onAction = onBack,
                )
            } else {
                CardContent(loaded)
            }
        }
    }
}

@Composable
private fun DetailHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Spacing.xs, top = Spacing.s, end = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun CardContent(card: TheoryCard) {
    // Häkchen gelten nur, solange die Karte offen ist. Rotation und App-Ende durch Android überstehen sie.
    var checkedIds by rememberSaveable(card.id) { mutableStateOf(emptyList<String>()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(card.topic.labelRes),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BiasLabel(card.bias)
        }
        TextSection(stringResource(R.string.card_explanation), card.explanation)
        Column {
            ChecklistHeader(checked = checkedIds.size, total = card.checklist.size)
            RuleChecklist(
                items = card.checklist.map { ChecklistItem(it.id, it.text, checked = it.id in checkedIds) },
                onToggle = { id -> checkedIds = if (id in checkedIds) checkedIds - id else checkedIds + id },
            )
        }
        TextSection(stringResource(R.string.card_invalidation), card.invalidation)
        TextSection(stringResource(R.string.card_common_mistake), card.commonMistake)
    }
}

@Composable
private fun ChecklistHeader(checked: Int, total: Int) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        SectionTitle(stringResource(R.string.card_checklist))
        NumberText(
            text = stringResource(R.string.checklist_count, checked, total),
            contentDescription = stringResource(R.string.checklist_count_spoken, checked, total),
        )
    }
}

@Composable
private fun TextSection(title: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SectionTitle(title)
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun DetailSkeleton() {
    Column(
        modifier = Modifier.padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        SkeletonHeights.forEach { height ->
            SkeletonBlock(
                Modifier
                    .fillMaxWidth()
                    .height(height),
            )
        }
    }
}
