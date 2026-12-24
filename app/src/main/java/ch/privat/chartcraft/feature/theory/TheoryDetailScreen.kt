package ch.privat.chartcraft.feature.theory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.CardChart
import ch.privat.chartcraft.data.content.TheoryCard
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.domain.candles
import ch.privat.chartcraft.ui.chart.CandleChart
import ch.privat.chartcraft.ui.chart.ChartData
import ch.privat.chartcraft.ui.chart.chartDescription
import ch.privat.chartcraft.ui.chart.rememberChartViewport
import ch.privat.chartcraft.ui.components.ChecklistItem
import ch.privat.chartcraft.ui.components.EmptyState
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.RuleChecklist
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.components.labelRes
import ch.privat.chartcraft.ui.components.map
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private val SchemaHeight = 220.dp
private val CompactHeight = 360.dp
private val SkeletonHeights = listOf(24.dp, 120.dp, 240.dp, 80.dp)

@Composable
fun TheoryDetailRoot(
    cardId: String,
    onBack: () -> Unit,
    onPractice: (Topic) -> Unit,
    viewModel: TheoryViewModel = viewModel(factory = TheoryViewModel.Factory),
) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val understood by viewModel.understood.collectAsStateWithLifecycle()
    val saveFailedFor by viewModel.saveFailedFor.collectAsStateWithLifecycle()
    TheoryDetailScreen(
        card = cards.map { all -> all.find { it.id == cardId } },
        understood = understood.map { cardId in it },
        saveFailed = saveFailedFor == cardId,
        onBack = onBack,
        onRetry = viewModel::load,
        onRetryProgress = viewModel::loadProgress,
        onPractice = onPractice,
        onSetUnderstood = { viewModel.setUnderstood(cardId, it) },
    )
}

/** Der Inhalt von [card] ist null, wenn es die Karte nach einem App-Update nicht mehr gibt. */
@Composable
fun TheoryDetailScreen(
    card: LoadState<TheoryCard?>,
    understood: LoadState<Boolean>,
    saveFailed: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRetryProgress: () -> Unit,
    onPractice: (Topic) -> Unit,
    onSetUnderstood: (Boolean) -> Unit,
) {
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
                CardContent(loaded, onPractice = { onPractice(loaded.topic) }) {
                    StateContainer(state = understood, onRetry = onRetryProgress, skeleton = {}) {
                        UnderstoodBar(understood = it, saveFailed = saveFailed, onSetUnderstood = onSetUnderstood)
                    }
                }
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

/** Im Querformat scrollen Umschalter und [bottomBar] mit, sonst bliebe kaum Platz zum Lesen. */
@Composable
private fun CardContent(card: TheoryCard, onPractice: () -> Unit, bottomBar: @Composable () -> Unit) {
    // Häkchen gelten nur, solange die Karte offen ist. Rotation und App-Ende durch Android überstehen sie.
    var checkedIds by rememberSaveable(card.id) { mutableStateOf(emptyList<String>()) }
    var showLesson by rememberSaveable(card.id) { mutableStateOf(card.lesson != null) }
    // Jede Ansicht merkt sich ihre Leseposition.
    val lessonScroll = rememberScrollState()
    val summaryScroll = rememberScrollState()

    val viewSwitch: @Composable (Modifier) -> Unit = { modifier ->
        if (card.lesson != null) {
            ViewSwitch(showLesson = showLesson, onChange = { showLesson = it }, modifier = modifier)
        }
    }

    BoxWithConstraints {
        val compact = maxHeight < CompactHeight
        Column {
            if (!compact) viewSwitch(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xs))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(if (showLesson) lessonScroll else summaryScroll)
                    .padding(Spacing.l),
                verticalArrangement = Arrangement.spacedBy(Spacing.xl),
            ) {
                if (compact) viewSwitch(Modifier)
                CardLabels(card)
                card.chart?.let { SchemaChart(it) }
                if (showLesson && card.lesson != null) {
                    LessonContent(card.lesson)
                } else {
                    CardSummary(
                        card = card,
                        checkedIds = checkedIds,
                        onToggle = { id -> checkedIds = if (id in checkedIds) checkedIds - id else checkedIds + id },
                    )
                }
                OutlinedButton(
                    onClick = onPractice,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.touchTarget),
                ) { Text(stringResource(R.string.practice_topic)) }
                if (compact) bottomBar()
            }
            if (!compact) bottomBar()
        }
    }
}

@Composable
private fun ViewSwitch(showLesson: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        val views = listOf(true to R.string.view_lesson, false to R.string.view_summary)
        views.forEachIndexed { index, (lesson, label) ->
            SegmentedButton(
                selected = showLesson == lesson,
                onClick = { onChange(lesson) },
                shape = SegmentedButtonDefaults.itemShape(index, views.size),
                modifier = Modifier.heightIn(min = Sizes.touchTarget),
            ) { Text(stringResource(label)) }
        }
    }
}

@Composable
private fun CardLabels(card: TheoryCard) {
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
}

@Composable
private fun CardSummary(card: TheoryCard, checkedIds: List<String>, onToggle: (String) -> Unit) {
    TextSection(stringResource(R.string.card_explanation), card.explanation)
    Column {
        ChecklistHeader(checked = checkedIds.size, total = card.checklist.size)
        RuleChecklist(
            items = card.checklist.map { ChecklistItem(it.id, it.text, checked = it.id in checkedIds) },
            onToggle = onToggle,
        )
    }
    TextSection(stringResource(R.string.card_invalidation), card.invalidation)
    TextSection(stringResource(R.string.card_common_mistake), card.commonMistake)
}

@Composable
internal fun SchemaChart(chart: CardChart) {
    val data = remember(chart) { ChartData(chart.path.candles(), chart.drawings, chart.indicators) }
    var viewport by rememberChartViewport(data.candles.size, key = chart)
    CandleChart(
        data = data,
        viewport = viewport,
        onViewportChange = { viewport = it },
        description = chartDescription(data),
        modifier = Modifier
            .fillMaxWidth()
            .height(SchemaHeight),
    )
}

/** Bleibt unten stehen, damit der Knopf mit dem Daumen erreichbar ist. */
@Composable
private fun UnderstoodBar(understood: Boolean, saveFailed: Boolean, onSetUnderstood: (Boolean) -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        if (saveFailed) {
            Text(
                text = stringResource(R.string.save_error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        val buttonModifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.primaryButton)
        if (understood) {
            OutlinedButton(onClick = { onSetUnderstood(false) }, modifier = buttonModifier) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                Spacer(Modifier.width(Spacing.s))
                Text(stringResource(R.string.understood_undo))
            }
        } else {
            Button(onClick = { onSetUnderstood(true) }, modifier = buttonModifier) {
                Text(stringResource(R.string.understood_mark))
            }
        }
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
