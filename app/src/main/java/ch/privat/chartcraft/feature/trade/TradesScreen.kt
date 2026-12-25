package ch.privat.chartcraft.feature.trade

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.TradeGroup
import ch.privat.chartcraft.data.user.riskMultiple
import ch.privat.chartcraft.data.user.sum
import ch.privat.chartcraft.data.user.tradeId
import ch.privat.chartcraft.feature.book.BookViewModel
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.MoneyChange
import ch.privat.chartcraft.ui.components.RiskAverage
import ch.privat.chartcraft.ui.components.ScreenHeader
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.TonalButton
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Spacing

@get:StringRes
private val TradeGroup.labelRes: Int
    get() = when (this) {
        is TradeGroup.ByMistake -> mistake.labelRes
        is TradeGroup.BySetup -> setup.labelRes
        is TradeGroup.InReplay -> R.string.review_group
    }

/** Alle Trades mit demselben Fehler oder Setup oder aus einem Replay, dazu das Kapitel, das weiterhilft. */
@Composable
fun TradesRoot(
    group: TradeGroup,
    onBack: () -> Unit,
    onOpenJournal: (positionId: String) -> Unit,
    onOpenChapter: (chapterId: String) -> Unit,
    viewModel: TradeViewModel,
    bookViewModel: BookViewModel = viewModel(factory = BookViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val book by bookViewModel.book.collectAsStateWithLifecycle()
    TradesScreen(
        state = state,
        group = group,
        chapter = group.chapterId?.let { (book as? LoadState.Ready)?.data?.chapter(it)?.card?.title },
        onBack = onBack,
        onOpenJournal = onOpenJournal,
        onOpenChapter = onOpenChapter,
    )
}

/** [chapter] ist der Titel des Kapitels. */
@Composable
fun TradesScreen(
    state: TradeUiState,
    group: TradeGroup,
    chapter: String?,
    onBack: () -> Unit,
    onOpenJournal: (positionId: String) -> Unit,
    onOpenChapter: (chapterId: String) -> Unit,
) {
    val ledger = state.ledger
    val trades = remember(ledger, group) { ledger?.tradesIn(group).orEmpty() }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(group.labelRes), onBack = onBack)
        // Nach dem Beenden durch Android ist das Konto kurz noch nicht geladen.
        if (ledger == null) return
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = Spacing.s)) {
            item(key = "sum") {
                val style = ChartCraftTheme.numbers.compact
                ValueGrid(
                    { Value(R.string.trades) { Compact("${trades.size}") } },
                    {
                        Value(R.string.trade_result) {
                            MoneyChange(trades.sumOf { it.sum }, ledger.currency, style = style)
                        }
                    },
                    {
                        // Ohne Trades mit Stop-Loss gibt es keinen Schnitt.
                        val average = trades.mapNotNull { it.riskMultiple }.average().takeIf { it.isFinite() }
                        Value(R.string.trades_average) { RiskAverage(average, style = style) }
                    },
                    modifier = SidePadding,
                )
            }
            val chapterId = group.chapterId
            if (chapter != null && chapterId != null) {
                item(key = "chapter") {
                    ChapterCard(group is TradeGroup.ByMistake, chapter) { onOpenChapter(chapterId) }
                }
            }
            item(key = "title") {
                SectionTitle(stringResource(R.string.trades_these), SidePadding.padding(top = Spacing.l, bottom = Spacing.s))
            }
            items(trades, key = { it.last().id }) { parts ->
                val last = parts.last()
                TradeRow(
                    position = last,
                    result = parts.sum,
                    currency = ledger.currency,
                    hideDate = state.hidesDate(last),
                    onOpen = { onOpenJournal(last.tradeId) },
                )
            }
        }
    }
}

@Composable
private fun ChapterCard(isMistake: Boolean, title: String, onOpen: () -> Unit) = Surface(
    modifier = SidePadding
        .padding(top = Spacing.l)
        .fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor = MaterialTheme.colorScheme.onSurface,
) {
    Column(
        Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Text(
            text = stringResource(if (isMistake) R.string.chapter_for_mistake else R.string.chapter_for_setup),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(title, style = MaterialTheme.typography.titleMedium)
        TonalButton(stringResource(R.string.chapter_read), onOpen)
    }
}
