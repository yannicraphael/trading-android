package ch.privat.chartcraft.feature.theory

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.ui.components.EmptyState
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private const val SKELETON_CARDS = 6
private val SkeletonCardHeight = 80.dp

@Composable
fun TheoryRoot(
    onOpenCard: (String) -> Unit,
    viewModel: TheoryViewModel = viewModel(factory = TheoryViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TheoryScreen(
        state = state,
        onToggleTopic = viewModel::toggleTopic,
        onClearFilter = viewModel::clearFilter,
        onOpenCard = onOpenCard,
        onRetry = viewModel::load,
        onRetryProgress = viewModel::loadProgress,
    )
}

@Composable
fun TheoryScreen(
    state: TheoryUiState,
    onToggleTopic: (Topic) -> Unit,
    onClearFilter: () -> Unit,
    onOpenCard: (String) -> Unit,
    onRetry: () -> Unit,
    onRetryProgress: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        CardList(state, onToggleTopic, onClearFilter, onOpenCard, onRetry, onRetryProgress)
        if (state.nextCardId != null) {
            ExtendedFloatingActionButton(
                onClick = { onOpenCard(state.nextCardId) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(Spacing.l),
            ) {
                Icon(painterResource(R.drawable.ic_play), contentDescription = null)
                Spacer(Modifier.width(Spacing.s))
                Text(stringResource(R.string.continue_learning))
            }
        }
    }
}

@Composable
private fun CardList(
    state: TheoryUiState,
    onToggleTopic: (Topic) -> Unit,
    onClearFilter: () -> Unit,
    onOpenCard: (String) -> Unit,
    onRetry: () -> Unit,
    onRetryProgress: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = if (state.nextCardId != null) Sizes.fabListPadding else Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        item(key = "title") {
            Text(
                text = stringResource(R.string.tab_theory),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier
                    .padding(start = Spacing.l, top = Spacing.l, end = Spacing.l)
                    .semantics { heading() },
            )
        }
        // Der Titel scrollt weg, der Filter bleibt oben stehen.
        stickyHeader(key = "filter") { TopicFilter(state.selected, onToggleTopic, onClearFilter) }

        if (state.progressError != null) {
            item(key = "progress-error") {
                StateContainer(state = state.progressError, onRetry = onRetryProgress, skeleton = {}) {}
            }
        }
        when (val groups = state.groups) {
            is LoadState.Ready -> cardGroups(groups.data, onClearFilter, onOpenCard)
            else -> item(key = "state") {
                StateContainer(state = groups, onRetry = onRetry, skeleton = { CardSkeletons() }) {}
            }
        }
    }
}

private fun LazyListScope.cardGroups(
    groups: List<TopicGroup>,
    onClearFilter: () -> Unit,
    onOpenCard: (String) -> Unit,
) {
    if (groups.isEmpty()) {
        item(key = "empty") {
            EmptyState(
                text = stringResource(R.string.theory_empty),
                actionLabel = stringResource(R.string.filter_reset),
                onAction = onClearFilter,
            )
        }
    }
    groups.forEach { group ->
        item(key = group.topic.name) { GroupHeader(group) }
        items(group.cards, key = { it.id }) { card -> CardRow(card, onClick = { onOpenCard(card.id) }) }
    }
}

@Composable
private fun TopicFilter(selected: Set<Topic>, onToggle: (Topic) -> Unit, onClear: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        TopicChip(stringResource(R.string.filter_all), selected.isEmpty(), onClear)
        Topic.entries.forEach { topic ->
            TopicChip(stringResource(topic.labelRes), topic in selected) { onToggle(topic) }
        }
    }
}

/** Das Häkchen zeigt die Auswahl auch ohne Farbe. */
@Composable
private fun TopicChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) {
            {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            }
        } else {
            null
        },
    )
}

@Composable
private fun GroupHeader(group: TopicGroup) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Spacing.l, top = Spacing.s, end = Spacing.l)
            .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(group.topic.labelRes), style = MaterialTheme.typography.titleMedium)
        Text(
            text = if (group.understood == null) {
                pluralStringResource(R.plurals.card_count, group.cards.size, group.cards.size)
            } else {
                stringResource(R.string.understood_count, group.understood, group.cards.size)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CardRow(card: CardItem, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.l),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            // Fehlt der Platz, rückt die Richtung unter den Titel.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BiasLabel(card.bias)
                    if (card.understood) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = stringResource(R.string.understood),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Text(
                text = card.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CardSkeletons() {
    Column(
        modifier = Modifier.padding(horizontal = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        repeat(SKELETON_CARDS) {
            SkeletonBlock(
                Modifier
                    .fillMaxWidth()
                    .height(SkeletonCardHeight),
            )
        }
    }
}
