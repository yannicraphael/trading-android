package ch.privat.chartcraft.feature.progress

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.TheoryCard
import ch.privat.chartcraft.domain.EXPANSION_RATIOS
import ch.privat.chartcraft.domain.EXTENSION_RATIOS
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.PROJECTION_RATIOS
import ch.privat.chartcraft.domain.RETRACEMENT_RATIOS
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.domain.breakEvenHitRate
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.components.labelRes
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private const val SKELETON_ROWS = 6
private val SkeletonRowHeight = 64.dp
private val HIT_RATE_EXAMPLES = listOf(1.0, 1.5, 2.0, 3.0)

/** Kurz-Referenz aus denselben Karten wie die Theorie. Jede Zeile führt zur Regelkarte. */
internal fun LazyListScope.reference(
    cards: LoadState<List<TheoryCard>>,
    onOpenCard: (String) -> Unit,
    onRetry: () -> Unit,
) {
    if (cards !is LoadState.Ready) {
        item(key = "state") {
            StateContainer(state = cards, onRetry = onRetry, skeleton = { ReferenceSkeleton() }) {}
        }
        return
    }
    val byTopic = cards.data.groupBy { it.topic }
    topic(Topic.FIBONACCI, byTopic, onOpenCard) { FibonacciLevels() }
    topic(Topic.ELLIOTT, byTopic, onOpenCard)
    topic(Topic.RISK, byTopic, onOpenCard)
    item(key = "hit-rate") { HitRates() }
    topic(Topic.FORMATIONS, byTopic, onOpenCard)
    topic(Topic.CANDLESTICKS, byTopic, onOpenCard)
    topic(Topic.TREND_VOLUME, byTopic, onOpenCard)
    topic(Topic.INDICATORS, byTopic, onOpenCard)
}

private fun LazyListScope.topic(
    topic: Topic,
    cards: Map<Topic, List<TheoryCard>>,
    onOpenCard: (String) -> Unit,
    intro: @Composable () -> Unit = {},
) {
    item(key = topic.name) {
        Column {
            ReferenceTitle(stringResource(topic.labelRes))
            intro()
        }
    }
    items(cards[topic].orEmpty(), key = { it.id }) { card ->
        ReferenceRow(card, onClick = { onOpenCard(card.id) })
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
private fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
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
