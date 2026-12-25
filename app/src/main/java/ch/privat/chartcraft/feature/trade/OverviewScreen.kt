package ch.privat.chartcraft.feature.trade

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.AppSettings
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.resultAt
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.DateFormat
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.feature.book.BookViewModel
import ch.privat.chartcraft.feature.book.Chapter
import ch.privat.chartcraft.ui.components.DirectionLabel
import ch.privat.chartcraft.ui.components.LabeledValue
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.MoneyChange
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.ScreenHeader
import ch.privat.chartcraft.ui.components.SettingsButton
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.components.TonalButton
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing
import java.time.ZoneOffset

/** Mehr offene Positionen stehen im Konto. */
private const val SHOWN_POSITIONS = 3
private val SparklineWidth = 112.dp
private val SparklineHeight = 44.dp
private val SkeletonHeight = 160.dp

/** Alles, was die Übersicht auslösen kann. */
class OverviewActions(
    val onOpenAccount: (AccountKind) -> Unit,
    val onOpenChart: (AccountKind) -> Unit,
    val onOpenChapter: (chapterId: String) -> Unit,
    val onRetryLedgers: () -> Unit,
    val onRetryPrice: () -> Unit,
    val onRetryMood: () -> Unit,
    val onDismissNotice: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onOpenBackup: () -> Unit,
    val onBackupLater: () -> Unit,
)

@Composable
fun OverviewRoot(
    settings: AppSettings,
    onOpenAccount: () -> Unit,
    onOpenChart: () -> Unit,
    onOpenChapter: (chapterId: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBackup: () -> Unit,
    tradeViewModel: TradeViewModel,
    bookViewModel: BookViewModel = viewModel(factory = BookViewModel.Factory),
) {
    val state by tradeViewModel.state.collectAsStateWithLifecycle()
    val book by bookViewModel.book.collectAsStateWithLifecycle()
    val reading by settings.reading.collectAsStateWithLifecycle()
    LaunchedEffect(tradeViewModel) {
        tradeViewModel.prepareReplay()
        tradeViewModel.checkBackup()
        tradeViewModel.loadMood()
    }
    LifecycleStartEffect(tradeViewModel) {
        tradeViewModel.watch()
        onStopOrDispose { tradeViewModel.unwatch() }
    }
    DisposableEffect(tradeViewModel) { onDispose(tradeViewModel::dismissNotice) }
    OverviewScreen(
        state = state,
        // Nach einem Update kann es das Kapitel nicht mehr geben.
        chapter = reading?.let { last -> (book as? LoadState.Ready)?.data?.chapter(last.chapterId) },
        actions = OverviewActions(
            onOpenAccount = {
                tradeViewModel.selectMode(it)
                onOpenAccount()
            },
            onOpenChart = {
                tradeViewModel.selectMode(it)
                onOpenChart()
            },
            onOpenChapter = onOpenChapter,
            onRetryLedgers = tradeViewModel::loadLedgers,
            onRetryPrice = tradeViewModel::retryPrice,
            onRetryMood = tradeViewModel::loadMood,
            onDismissNotice = tradeViewModel::dismissNotice,
            onOpenSettings = onOpenSettings,
            onOpenBackup = onOpenBackup,
            onBackupLater = tradeViewModel::remindOfBackupLater,
        ),
    )
}

/** Der Kurs, beide Konten und das letzte Kapitel. Der Knopf auf jeder Fläche führt dort weiter, wo man war. */
@Composable
fun OverviewScreen(state: TradeUiState, chapter: Chapter?, actions: OverviewActions) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.tab_overview)) { SettingsButton(actions.onOpenSettings) }
        state.notice?.let { NoticeRow(it, actions.onDismissNotice) }
        state.live.problem?.let { ProblemRow(stringResource(it.textRes), actions.onRetryPrice) }
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.l, vertical = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            if (state.needsBackup) BackupReminder(actions)
            PriceCard(state.live) { actions.onOpenChart(AccountKind.LIVE) }
            StateContainer(
                state = state.ledgers,
                onRetry = actions.onRetryLedgers,
                skeleton = {
                    SkeletonBlock(
                        Modifier
                            .fillMaxWidth()
                            .height(SkeletonHeight),
                    )
                },
            ) { ledgers ->
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    listOf(AccountKind.REPLAY, AccountKind.LIVE).forEach { kind ->
                        AccountCard(kind, ledgers.getValue(kind), state, actions)
                    }
                }
            }
            Card { MoodRows(state.mood, actions.onRetryMood, actions.onOpenChapter) }
            Card { EventRows(remember { System.currentTimeMillis() }) }
            if (chapter != null) {
                Card {
                    CardText(stringResource(R.string.overview_chapter))
                    Text(
                        text = stringResource(R.string.chapter_title, chapter.number, chapter.card.title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TonalButton(stringResource(R.string.overview_read_on), { actions.onOpenChapter(chapter.id) })
                }
            }
        }
    }
}

/** Die Trades liegen nur auf diesem Handy. Mit dem Kreuz kommt der Hinweis erst in 30 Tagen wieder. */
@Composable
private fun BackupReminder(actions: OverviewActions) = Card {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.backup_due),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        IconButton(onClick = actions.onBackupLater) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.dismiss))
        }
    }
    TonalButton(stringResource(R.string.backup_export), actions.onOpenBackup)
}

/** Der Kurs, wie ihn der Live-Chart zuletzt gezeigt hat, mit seinem Verlauf. */
@Composable
private fun PriceCard(live: LiveState, onClick: () -> Unit) = Card(
    Modifier.clickable(role = Role.Button, onClick = onClick),
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            CardText(stringResource(R.string.market_pair))
            LimitedFontScale { NumberText(NumberFormat.price(live.price?.price), style = ChartCraftTheme.numbers.large) }
            live.change?.let { Change(it) }
        }
        val candles = (live.series as? LoadState.Ready)?.data?.candles.orEmpty().takeLast(SPARKLINE_CANDLES)
        if (candles.size > 1) Sparkline(candles.map { it.close })
    }
}

private const val SPARKLINE_CANDLES = 120

/** Verlauf ohne Achsen. Er zeigt nur die Form, die Zahlen stehen daneben. */
@Composable
private fun Sparkline(closes: List<Double>) {
    val trading = ChartCraftTheme.trading
    val color = if (closes.last() >= closes.first()) trading.bullish else trading.bearish
    Canvas(Modifier.size(SparklineWidth, SparklineHeight)) {
        val low = closes.min()
        val span = (closes.max() - low).takeIf { it > 0 } ?: 1.0
        val stroke = 2.dp.toPx()
        val path = Path()
        closes.forEachIndexed { index, close ->
            val x = size.width * index / closes.lastIndex
            val y = stroke + (size.height - 2 * stroke) * (1 - (close - low) / span).toFloat()
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun AccountCard(kind: AccountKind, ledger: Ledger, state: TradeUiState, actions: OverviewActions) {
    val isLive = kind == AccountKind.LIVE
    val price = state.priceOf(kind)
    // Ohne Kurs lassen sich nur Konten ohne offene Position bewerten.
    val equity = ledger.equity(price)
    Card {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable(role = Role.Button) { actions.onOpenAccount(kind) }
                .heightIn(min = Sizes.touchTarget),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CardText(stringResource(if (isLive) R.string.overview_live else R.string.overview_replay_account))
            NumberText(
                text = NumberFormat.money(equity, ledger.currency),
                modifier = Modifier.weight(1f),
                style = ChartCraftTheme.numbers.medium.copy(textAlign = TextAlign.End),
            )
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ledger.open.take(SHOWN_POSITIONS).forEach { PositionLine(it, price, ledger.currency) }
        val hidden = ledger.open.size - SHOWN_POSITIONS
        if (hidden > 0) CardText(stringResource(R.string.overview_more_positions, hidden))
        val change = equity - ledger.capital
        if (change != 0.0) {
            LabeledValue(stringResource(R.string.overview_result), Modifier.fillMaxWidth()) {
                MoneyChange(change, ledger.currency)
            }
        }
        val waiting = ledger.pending.size
        val facts = listOfNotNull(
            stringResource(R.string.overview_no_position).takeIf { ledger.open.isEmpty() },
            if (waiting > 0) pluralStringResource(R.plurals.order_count, waiting, waiting) else null,
            if (isLive) null else state.replay.place(),
        )
        if (facts.isNotEmpty()) CardText(facts.joinToString(" · "))
        val action = when {
            isLive -> R.string.overview_open_live
            state.replay.series != null -> R.string.overview_continue
            else -> R.string.overview_begin
        }
        TonalButton(stringResource(action), { actions.onOpenChart(kind) })
    }
}

/** Wo das Replay steht. null, solange keines läuft. */
@Composable
private fun ReplayState.place(): String? {
    val at = time ?: return null
    if (isHidden) return stringResource(R.string.overview_date_hidden)
    return stringResource(R.string.overview_at, DateFormat.minute(at, ZoneOffset.UTC))
}

@Composable
private fun PositionLine(position: Position, price: Double?, currency: Currency) = Row(
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    verticalAlignment = Alignment.CenterVertically,
) {
    DirectionLabel(position.direction)
    Text(
        text = stringResource(R.string.leverage_value, position.leverage),
        style = ChartCraftTheme.numbers.compact,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.weight(1f),
    )
    MoneyChange(price?.let(position::resultAt), currency)
}

@Composable
private fun CardText(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor = MaterialTheme.colorScheme.onSurface,
) {
    Column(
        modifier = modifier.padding(horizontal = Spacing.l, vertical = Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
        content = content,
    )
}
