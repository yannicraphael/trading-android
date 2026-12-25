package ch.privat.chartcraft.feature.trade

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.AppSettings
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.DateFormat
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.currency
import ch.privat.chartcraft.feature.book.BookViewModel
import ch.privat.chartcraft.feature.book.Chapter
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.MoneyChange
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.ScreenHeader
import ch.privat.chartcraft.ui.components.SettingsButton
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Spacing
import java.time.ZoneOffset

private val SkeletonHeight = 160.dp

/** Alles, was die Übersicht auslösen kann. */
class OverviewActions(
    val onOpenAccount: (AccountKind) -> Unit,
    val onOpenReplay: () -> Unit,
    val onOpenChapter: (chapterId: String) -> Unit,
    val onRetryLedgers: () -> Unit,
    val onRetryPrice: () -> Unit,
    val onDismissNotice: () -> Unit,
    val onOpenSettings: () -> Unit,
)

@Composable
fun OverviewRoot(
    settings: AppSettings,
    onOpenAccount: () -> Unit,
    onOpenChart: () -> Unit,
    onOpenChapter: (chapterId: String) -> Unit,
    onOpenSettings: () -> Unit,
    tradeViewModel: TradeViewModel,
    bookViewModel: BookViewModel = viewModel(factory = BookViewModel.Factory),
) {
    val state by tradeViewModel.state.collectAsStateWithLifecycle()
    val book by bookViewModel.book.collectAsStateWithLifecycle()
    val reading by settings.reading.collectAsStateWithLifecycle()
    LaunchedEffect(tradeViewModel) { tradeViewModel.prepareReplay() }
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
            onOpenReplay = {
                tradeViewModel.selectMode(AccountKind.REPLAY)
                onOpenChart()
            },
            onOpenChapter = onOpenChapter,
            onRetryLedgers = tradeViewModel::loadLedgers,
            onRetryPrice = tradeViewModel::retryPrice,
            onDismissNotice = tradeViewModel::dismissNotice,
            onOpenSettings = onOpenSettings,
        ),
    )
}

/** Beide Konten, das laufende Replay und das letzte Kapitel. Jede Fläche führt an ihren Ort. */
@Composable
fun OverviewScreen(state: TradeUiState, chapter: Chapter?, actions: OverviewActions) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.tab_overview)) { SettingsButton(actions.onOpenSettings) }
        state.notice?.let { NoticeRow(it.text(), actions.onDismissNotice) }
        state.live.problem?.let { ProblemRow(stringResource(it.textRes), actions.onRetryPrice) }
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.l, vertical = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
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
                    AccountKind.entries.forEach { kind ->
                        AccountCard(kind, ledgers.getValue(kind), state.priceOf(kind)) { actions.onOpenAccount(kind) }
                    }
                }
            }
            if (state.replay.series != null) ReplayCard(state, actions.onOpenReplay)
            if (chapter != null) {
                Card(stringResource(R.string.overview_chapter), onClick = { actions.onOpenChapter(chapter.id) }) {
                    CardTitle(stringResource(R.string.chapter_title, chapter.number, chapter.card.title))
                    CardText(chapter.card.summary)
                }
            }
        }
    }
}

@Composable
private fun AccountCard(kind: AccountKind, ledger: Ledger, price: Double?, onClick: () -> Unit) {
    val titleRes = if (kind == AccountKind.LIVE) R.string.overview_live else R.string.overview_replay_account
    Card(stringResource(titleRes), onClick) {
        // Ohne Kurs lassen sich nur Konten ohne offene Position bewerten.
        val equity = ledger.equity(price)
        LimitedFontScale { NumberText(NumberFormat.money(equity, ledger.currency), style = ChartCraftTheme.numbers.large) }
        MoneyChange(equity - ledger.capital, ledger.currency)
        ledger.openTrades().takeIf { it.isNotEmpty() }?.let { CardText(it) }
    }
}

@Composable
private fun ReplayCard(state: TradeUiState, onClick: () -> Unit) {
    val replay = state.replay
    Card(stringResource(R.string.overview_replay), onClick) {
        CardTitle(
            replay.time?.takeUnless { replay.isHidden }?.let { DateFormat.minute(it, ZoneOffset.UTC) }
                ?: stringResource(R.string.overview_date_hidden),
        )
        val price = NumberFormat.money(state.priceOf(AccountKind.REPLAY), AccountKind.REPLAY.currency)
        CardText(stringResource(R.string.overview_price, price))
    }
}

@Composable
private fun CardTitle(text: String) = Text(text, style = MaterialTheme.typography.titleMedium)

@Composable
private fun CardText(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** Fläche, die als Ganzes antippbar ist. Der Pfeil zeigt, dass es dahinter weitergeht. */
@Composable
private fun Card(title: String, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .padding(Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = Spacing.xs),
            )
            content()
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
