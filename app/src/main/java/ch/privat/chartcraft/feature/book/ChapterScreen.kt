package ch.privat.chartcraft.feature.book

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.Book as SourceBook
import ch.privat.chartcraft.data.content.CardChart
import ch.privat.chartcraft.data.content.TheoryCard
import ch.privat.chartcraft.data.user.AppSettings
import ch.privat.chartcraft.data.user.Reading
import ch.privat.chartcraft.domain.ChartForm
import ch.privat.chartcraft.domain.candles
import ch.privat.chartcraft.domain.lead
import ch.privat.chartcraft.domain.pointAndFigure
import ch.privat.chartcraft.domain.valuesFor
import ch.privat.chartcraft.domain.warmUp
import ch.privat.chartcraft.ui.chart.CandleChart
import ch.privat.chartcraft.ui.chart.ChartData
import ch.privat.chartcraft.ui.chart.FigureChart
import ch.privat.chartcraft.ui.chart.chartDescription
import ch.privat.chartcraft.ui.chart.rememberChartViewport
import ch.privat.chartcraft.ui.components.EmptyState
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.ScreenHeader
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.components.map
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private val SchemaHeight = 220.dp
private val SkeletonHeights = listOf(220.dp, 120.dp, 240.dp)

/** Ein Kapitel mit seinen Nachbarn zum Weiterblättern. */
data class OpenChapter(val chapter: Chapter, val before: Chapter?, val after: Chapter?)

@Composable
fun ChapterRoot(
    chapterId: String,
    settings: AppSettings,
    onBack: () -> Unit,
    onOpenChapter: (String) -> Unit,
    onOpenPage: (SourceBook, page: Int) -> Unit,
    onConnectBooks: () -> Unit,
    viewModel: BookViewModel = viewModel(factory = BookViewModel.Factory),
) {
    val book by viewModel.book.collectAsStateWithLifecycle()
    val connected by viewModel.connectedBooks.collectAsStateWithLifecycle()
    val startScroll = remember(chapterId) { settings.reading.value?.takeIf { it.chapterId == chapterId }?.scroll ?: 0 }
    ChapterScreen(
        startScroll = startScroll,
        onLeave = { settings.setReading(Reading(chapterId, it)) },
        connected = connected,
        onOpenPage = onOpenPage,
        onConnectBooks = onConnectBooks,
        state = book.map { all -> all.chapter(chapterId)?.let { OpenChapter(it, all.before(it), all.after(it)) } },
        onBack = onBack,
        onOpenChapter = onOpenChapter,
        onRetry = viewModel::load,
    )
}

/** Der Inhalt von [state] ist null, wenn es das Kapitel nach einem App-Update nicht mehr gibt. */
@Composable
fun ChapterScreen(
    state: LoadState<OpenChapter?>,
    connected: Set<SourceBook>,
    onOpenPage: (SourceBook, page: Int) -> Unit,
    onConnectBooks: () -> Unit,
    onBack: () -> Unit,
    onOpenChapter: (String) -> Unit,
    onRetry: () -> Unit,
    startScroll: Int = 0,
    onLeave: (scroll: Int) -> Unit = {},
) {
    val chapter = (state as? LoadState.Ready)?.data?.chapter
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = chapter?.let { stringResource(R.string.chapter_title, it.number, it.card.title) }.orEmpty(),
            onBack = onBack,
        )
        StateContainer(state = state, onRetry = onRetry, skeleton = { ChapterSkeleton() }) { open ->
            if (open == null) {
                EmptyState(
                    text = stringResource(R.string.chapter_missing),
                    actionLabel = stringResource(R.string.back),
                    onAction = onBack,
                )
            } else {
                // Jedes Kapitel beginnt oben, ausser das zuletzt gelesene.
                key(open.chapter.id) {
                    val scroll = rememberScrollState(startScroll)
                    val leave by rememberUpdatedState(onLeave)
                    // Auch beim Verlassen der App, denn Android beendet sie danach ohne weitere Meldung.
                    LifecycleStartEffect(scroll) { onStopOrDispose { leave(scroll.value) } }
                    val marks = remember { SectionMarks() }
                    Column {
                        if (open.chapter.card.lesson != null) SectionBar(marks, scroll)
                        ChapterContent(open, connected, scroll, marks, onOpenPage, onConnectBooks, onOpenChapter)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterContent(
    open: OpenChapter,
    connected: Set<SourceBook>,
    scroll: ScrollState,
    marks: SectionMarks,
    onOpenPage: (SourceBook, page: Int) -> Unit,
    onConnectBooks: () -> Unit,
    onOpenChapter: (String) -> Unit,
) {
    val card = open.chapter.card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scroll)
            .onPlaced { marks.content = it }
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        BiasLabel(card.bias)
        card.chart?.takeUnless { card.lesson?.shows(it) == true }?.let { SchemaChart(it) }
        if (card.lesson != null) {
            LessonContent(card.lesson, marks)
        } else {
            Text(card.explanation, style = MaterialTheme.typography.bodyLarge)
        }
        KeyPoints(card, marks.mark(stringResource(R.string.key_points)))
        if (open.chapter.questions.isNotEmpty()) {
            Box(marks.mark(stringResource(R.string.quiz_title))) { ChapterQuiz(open.chapter.questions) }
        }
        card.lesson?.let { Sources(it.sources, connected, onOpenPage, onConnectBooks) }
        PageTurner(open, onOpenChapter)
    }
}

/** Das Wichtigste zum Nachschlagen, abgesetzt vom Lauftext. */
@Composable
private fun KeyPoints(card: TheoryCard, modifier: Modifier = Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            SectionTitle(stringResource(R.string.key_points))
            card.checklist.forEach { rule ->
                Row(
                    modifier = Modifier.semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(rule.text, style = MaterialTheme.typography.bodyLarge)
                }
            }
            KeyPoint(stringResource(R.string.card_invalidation), card.invalidation)
            KeyPoint(stringResource(R.string.card_common_mistake), card.commonMistake)
        }
    }
}

@Composable
private fun KeyPoint(title: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Führt wie in einem Buch zum nächsten und zum vorherigen Kapitel. */
@Composable
private fun PageTurner(open: OpenChapter, onOpenChapter: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        open.after?.let { next ->
            Button(
                shape = MaterialTheme.shapes.medium,
                onClick = { onOpenChapter(next.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.primaryButton),
            ) {
                Text(
                    text = stringResource(R.string.chapter_next, next.number, next.card.title),
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
            }
        }
        open.before?.let { previous ->
            TextButton(
                onClick = { onOpenChapter(previous.id) },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .heightIn(min = Sizes.touchTarget),
            ) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = null)
                Spacer(Modifier.width(Spacing.s))
                Text(
                    text = stringResource(R.string.chapter_previous, previous.number, previous.card.title),
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
}

@Composable
internal fun SchemaChart(chart: CardChart) {
    if (chart.form == ChartForm.POINT_FIGURE) {
        FigureChart(
            columns = remember(chart) { pointAndFigure(chart.path.candles().map { it.close }, chart.box, chart.reversal) },
            box = chart.box,
            drawings = chart.drawings,
            modifier = Modifier
                .fillMaxWidth()
                .height(SchemaHeight),
        )
        return
    }
    val data = remember(chart) { chart.toData() }
    var viewport by rememberChartViewport(data.total, key = chart)
    CandleChart(
        data = data,
        viewport = { viewport },
        onViewportChange = { viewport = it },
        description = chartDescription(data),
        modifier = Modifier
            .fillMaxWidth()
            .height(SchemaHeight),
    )
}

private fun CardChart.toData(): ChartData {
    val candles = path.candles()
    val warmUp = study?.warmUp ?: 0
    return ChartData(
        candles = candles.drop(warmUp),
        drawings = drawings,
        indicators = indicators,
        study = study?.valuesFor(candles)?.drop(warmUp),
        room = study?.lead ?: 0,
        form = form,
        logarithmic = logarithmic,
    )
}

@Composable
private fun ChapterSkeleton() {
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
