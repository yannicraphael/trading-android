package ch.privat.chartcraft.feature.book

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.TheoryCard
import ch.privat.chartcraft.domain.EXPANSION_RATIOS
import ch.privat.chartcraft.domain.EXTENSION_RATIOS
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.PROJECTION_RATIOS
import ch.privat.chartcraft.domain.RETRACEMENT_RATIOS
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.domain.breakEvenHitRate
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.ScreenHeader
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private const val SKELETON_ROWS = 6
private val SkeletonRowHeight = 64.dp
private val HIT_RATE_EXAMPLES = listOf(1.0, 1.5, 2.0, 3.0)

/** Kurz-Referenz aus denselben Karten wie das Buch. Jede Zeile führt zum Kapitel. */
@Composable
fun ReferenceRoot(
    onBack: () -> Unit,
    onOpenChapter: (String) -> Unit,
    viewModel: BookViewModel = viewModel(factory = BookViewModel.Factory),
) {
    val book by viewModel.book.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.reference_title), onBack = onBack)
        StateContainer(state = book, onRetry = viewModel::load, skeleton = { ReferenceSkeleton() }) {
            Reference(it, onOpenChapter)
        }
    }
}

@Composable
private fun Reference(book: Book, onOpenChapter: (String) -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.l)) {
        book.parts.forEach { part ->
            item(key = part.topic.name) {
                Column {
                    ReferenceTitle(stringResource(part.topic.labelRes))
                    if (part.topic == Topic.FIBONACCI) FibonacciLevels()
                }
            }
            items(part.chapters, key = { it.id }) { ReferenceRow(it.card, onClick = { onOpenChapter(it.id) }) }
        }
        item(key = "hit-rate") { HitRates() }
    }
}

@Composable
private fun ReferenceTitle(text: String) {
    SectionTitle(text, Modifier.padding(start = Spacing.l, top = Spacing.l, end = Spacing.l, bottom = Spacing.xs))
}

@Composable
private fun ReferenceRow(card: TheoryCard, onClick: () -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = Sizes.touchTarget)
                .padding(horizontal = Spacing.l, vertical = Spacing.s),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(card.title, style = MaterialTheme.typography.labelLarge)
                Text(
                    text = card.reference,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(Modifier.padding(horizontal = Spacing.l))
    }
}

@Composable
private fun FibonacciLevels() {
    Column(
        modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        RatioRow(stringResource(R.string.reference_retracement), RETRACEMENT_RATIOS)
        RatioRow(stringResource(R.string.reference_extension), EXTENSION_RATIOS)
        RatioRow(stringResource(R.string.reference_projection), PROJECTION_RATIOS)
        RatioRow(stringResource(R.string.reference_expansion), EXPANSION_RATIOS)
        Note(stringResource(R.string.reference_fifty))
    }
}

@Composable
private fun RatioRow(label: String, ratios: List<Double>) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
            ratios.forEach { NumberText(NumberFormat.fibLevel(it), color = ChartCraftTheme.trading.fibonacci) }
        }
    }
}

@Composable
private fun HitRates() {
    Column {
        ReferenceTitle(stringResource(R.string.reference_hit_rate))
        Column(
            modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            HIT_RATE_EXAMPLES.forEach { riskReward ->
                Row(Modifier.semantics(mergeDescendants = true) {}) {
                    NumberText(NumberFormat.riskReward(riskReward), Modifier.weight(1f))
                    NumberText(NumberFormat.percent(breakEvenHitRate(riskReward)), Modifier.weight(2f))
                }
            }
            Note(stringResource(R.string.reference_hit_rate_note))
        }
    }
}

@Composable
private fun ReferenceSkeleton() {
    Column(modifier = Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        repeat(SKELETON_ROWS) {
            SkeletonBlock(
                Modifier
                    .fillMaxWidth()
                    .height(SkeletonRowHeight),
            )
        }
    }
}
