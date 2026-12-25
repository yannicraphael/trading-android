package ch.privat.chartcraft.feature.demo

import androidx.annotation.StringRes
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.market.ChartRange
import ch.privat.chartcraft.data.market.MarketSource
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.isExercise
import ch.privat.chartcraft.data.user.result
import ch.privat.chartcraft.data.user.resultAt
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.DateFormat
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.TradePlan
import ch.privat.chartcraft.feature.simulator.IndicatorSheet
import ch.privat.chartcraft.feature.simulator.TradeSheet
import ch.privat.chartcraft.feature.simulator.TradeStake
import ch.privat.chartcraft.feature.simulator.labelRes
import ch.privat.chartcraft.ui.chart.CandleChart
import ch.privat.chartcraft.ui.chart.ChartData
import ch.privat.chartcraft.ui.chart.PriceLine
import ch.privat.chartcraft.ui.chart.PriceLineKind
import ch.privat.chartcraft.ui.chart.chartDescription
import ch.privat.chartcraft.ui.chart.rememberChartViewport
import ch.privat.chartcraft.ui.components.DirectionLabel
import ch.privat.chartcraft.ui.components.LabeledValue
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.MoneyChange
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.ScreenHeader
import ch.privat.chartcraft.ui.components.SecondaryButton
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SettingsButton
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private val LiveChartHeight = 320.dp
private val SidePadding = Modifier.padding(horizontal = Spacing.l)

/** Alles, was das Demokonto auslösen kann. */
class DemoActions(
    val onSelectRange: (ChartRange) -> Unit,
    val onToggleIndicator: (Indicator) -> Unit,
    val onSelectRisk: (Double) -> Unit,
    val onOpen: (TradePlan) -> Unit,
    val onClose: (tradeId: String) -> Unit,
    val onRetryMarket: () -> Unit,
    val onRetryLedger: () -> Unit,
    val onDismissNotice: () -> Unit,
    val onOpenSettings: () -> Unit,
)

@Composable
fun DemoRoot(onOpenSettings: () -> Unit, viewModel: DemoViewModel = viewModel(factory = DemoViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.watch()
        onStopOrDispose { viewModel.pause() }
    }
    DemoScreen(
        state = state,
        actions = DemoActions(
            onSelectRange = viewModel::selectRange,
            onToggleIndicator = viewModel::toggleIndicator,
            onSelectRisk = viewModel::selectRisk,
            onOpen = viewModel::open,
            onClose = viewModel::close,
            onRetryMarket = viewModel::retry,
            onRetryLedger = viewModel::loadLedger,
            onDismissNotice = viewModel::dismissNotice,
            onOpenSettings = onOpenSettings,
        ),
    )
}

@Composable
fun DemoScreen(state: DemoUiState, actions: DemoActions) {
    var planning by rememberSaveable { mutableStateOf<Direction?>(null) }
    val ledger = (state.ledger as? LoadState.Ready)?.data
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        item(key = "title") {
            ScreenHeader(stringResource(R.string.demo_title)) { SettingsButton(actions.onOpenSettings) }
        }
        item(key = "balance") {
            StateContainer(state.ledger, actions.onRetryLedger, skeleton = { BlockSkeleton(Sizes.fabListPadding) }) {
                Balance(it, state.equity ?: it.balance)
            }
        }
        state.notice?.let { item(key = "notice") { NoticeRow(it, actions.onDismissNotice) } }
        item(key = "market") { Market(state, ledger, actions) }
        if (ledger != null) {
            item(key = "order") {
                OrderButtons(enabled = state.price != null && state.problem == null, onPlan = { planning = it })
            }
            positions(ledger, state.price?.price, actions.onClose)
            ledger.stats?.let { item(key = "stats") { AccountStats(it, ledger.currency, SidePadding) } }
            state.replay?.stats?.let { item(key = "replay-stats") { AccountStats(it, Currency.USD, SidePadding) } }
            history(ledger, R.string.demo_history)
            state.replay?.let { history(it, R.string.replay_history) }
            item(key = "note") { Note(stringResource(R.string.demo_note), SidePadding) }
        }
    }
    val direction = planning
    val price = state.price?.price
    val candles = (state.candles as? LoadState.Ready)?.data
    if (direction != null && price != null && ledger != null) {
        TradeSheet(
            direction = direction,
            // Ohne Chart gibt es keinen Vorschlag aus der Schwankung, der Kurs allein genügt aber.
            visible = candles.orEmpty() + Candle(price, price, price, price, volume = 0),
            stake = TradeStake(ledger.balance, ledger.available, state.riskShare, actions.onSelectRisk, isLive = true),
            onOrder = { plan, _ ->
                planning = null
                actions.onOpen(plan)
            },
            onDismiss = { planning = null },
        )
    }
}

@Composable
private fun Balance(ledger: Ledger, equity: Double) {
    Column(SidePadding, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        NumberText(NumberFormat.money(equity, ledger.currency), style = ChartCraftTheme.numbers.large)
        LabeledValue(stringResource(R.string.demo_total)) {
            MoneyChange(equity - ledger.capital, ledger.currency)
        }
        if (ledger.open.isNotEmpty()) {
            LabeledValue(stringResource(R.string.demo_available)) {
                NumberText(NumberFormat.money(ledger.available, ledger.currency))
            }
        }
    }
}

@Composable
private fun NoticeRow(@StringRes textRes: Int, onDismiss: () -> Unit) {
    Surface(
        modifier = SidePadding
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(Modifier.padding(start = Spacing.l), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(textRes), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            IconButton(onClick = onDismiss) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.dismiss))
            }
        }
    }
}

@Composable
private fun Market(state: DemoUiState, ledger: Ledger?, actions: DemoActions) {
    var showIndicators by rememberSaveable { mutableStateOf(false) }
    Column(SidePadding, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionTitle(stringResource(R.string.demo_market))
                NumberText(NumberFormat.money(state.price?.price, Currency.CHF), style = ChartCraftTheme.numbers.large)
            }
            IconButton(onClick = { showIndicators = true }) {
                Icon(painterResource(R.drawable.ic_indicator), stringResource(R.string.indicators))
            }
        }
        state.price?.let {
            val label = when (state.source) {
                MarketSource.COINGECKO -> R.string.demo_price_time
                MarketSource.BITPANDA -> R.string.demo_price_asked
            }
            Note(stringResource(label, DateFormat.minute(it.time)))
        }
        state.problem?.let { problem ->
            Text(
                text = stringResource(problem.textRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            TextButton(onClick = actions.onRetryMarket, Modifier.heightIn(min = Sizes.touchTarget)) {
                Text(stringResource(R.string.retry))
            }
        }
        RangeSwitch(state.range, actions.onSelectRange)
        // Der Fehler zum Kurs steht schon darüber.
        if (state.candles !is LoadState.Error || state.problem == null) {
            StateContainer(state.candles, actions.onRetryMarket, skeleton = { BlockSkeleton(LiveChartHeight) }) {
                LiveChart(it, state, ledger?.open.orEmpty())
            }
        }
        Text(
            text = stringResource(
                when (state.source) {
                    MarketSource.COINGECKO -> R.string.source_coingecko
                    MarketSource.BITPANDA -> R.string.source_bitpanda
                },
            ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.keyLost) Note(stringResource(R.string.key_lost))
    }
    if (showIndicators) {
        IndicatorSheet(state.indicators, actions.onToggleIndicator, onDismiss = { showIndicators = false })
    }
}

@get:StringRes
private val ChartRange.labelRes: Int
    get() = when (this) {
        ChartRange.DAY -> R.string.range_day
        ChartRange.WEEK -> R.string.range_week
        ChartRange.MONTH -> R.string.range_month
        ChartRange.YEAR -> R.string.range_year
    }

@Composable
private fun RangeSwitch(selected: ChartRange, onSelect: (ChartRange) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        ChartRange.entries.forEachIndexed { index, range ->
            SegmentedButton(
                selected = range == selected,
                onClick = { onSelect(range) },
                shape = SegmentedButtonDefaults.itemShape(index, ChartRange.entries.size),
                modifier = Modifier.heightIn(min = Sizes.touchTarget),
                icon = {},
                label = { LimitedFontScale { Text(stringResource(range.labelRes), maxLines = 1) } },
            )
        }
    }
}

/** SL und TP erscheinen nur bei einer einzigen offenen Position, sonst wären die Linien nicht zuzuordnen. */
@Composable
private fun LiveChart(candles: List<Candle>, state: DemoUiState, open: List<Position>) {
    val lines = open.singleOrNull()?.let { listOfNotNull(
            it.stopLoss?.let { price -> PriceLine(PriceLineKind.STOP_LOSS, price) },
            it.takeProfit?.let { price -> PriceLine(PriceLineKind.TAKE_PROFIT, price) },
            PriceLine(PriceLineKind.ENTRY, it.entry),
        ) }.orEmpty()
    val data = remember(candles, state.indicators, lines) {
        ChartData(candles, indicators = state.indicators, lines = lines)
    }
    var viewport by rememberChartViewport(candles.size, key = state.range)
    CandleChart(
        data = data,
        viewport = viewport,
        onViewportChange = { viewport = it },
        description = chartDescription(data),
        modifier = Modifier
            .fillMaxWidth()
            .height(LiveChartHeight),
    )
}

@Composable
private fun OrderButtons(enabled: Boolean, onPlan: (Direction) -> Unit) {
    Row(SidePadding, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Direction.entries.forEach { direction ->
            SecondaryButton(
                onClick = { onPlan(direction) },
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = Sizes.primaryButton),
            ) { DirectionLabel(direction) }
        }
    }
}

private fun LazyListScope.positions(ledger: Ledger, price: Double?, onClose: (String) -> Unit) {
    item(key = "positions") {
        Column(SidePadding) {
            SectionTitle(stringResource(R.string.demo_positions))
            if (ledger.open.isEmpty()) Note(stringResource(R.string.demo_no_positions))
        }
    }
    items(ledger.open, key = { it.id }) { OpenPosition(it, price, onClose = { onClose(it.id) }) }
}

@Composable
private fun OpenPosition(trade: Position, price: Double?, onClose: () -> Unit) {
    Surface(
        modifier = SidePadding.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                DirectionLabel(trade.direction)
                NumberText(NumberFormat.bitcoin(trade.quantity))
                MoneyChange(price?.let(trade::resultAt), Currency.CHF)
            }
            PriceRow(R.string.trade_entry, trade.entry)
            PriceRow(R.string.stop_loss, trade.stopLoss)
            PriceRow(R.string.take_profit, trade.takeProfit)
            SecondaryButton(
                onClick = onClose,
                enabled = price != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.touchTarget),
            ) { Text(stringResource(R.string.demo_close)) }
        }
    }
}

@Composable
private fun PriceRow(@StringRes labelRes: Int, price: Double?) {
    LabeledValue(stringResource(labelRes), Modifier.fillMaxWidth()) { NumberText(NumberFormat.price(price)) }
}

private fun LazyListScope.history(ledger: Ledger, @StringRes titleRes: Int) {
    val closed = ledger.closed.asReversed()
    if (closed.isEmpty()) return
    item(key = titleRes) { SectionTitle(stringResource(titleRes), SidePadding) }
    items(closed, key = { it.id }) { trade ->
        Row(
            modifier = SidePadding
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                DirectionLabel(trade.direction)
                Note(
                    listOfNotNull(
                        stringResource(
                            if (trade.isExercise) R.string.tab_simulator else R.string.source_live,
                        ),
                        trade.exitReason?.let { stringResource(it.labelRes) },
                        trade.closedAt?.let { DateFormat.minute(it) },
                    ).joinToString(" · "),
                )
            }
            MoneyChange(trade.result, ledger.currency)
        }
    }
}

@Composable
private fun BlockSkeleton(height: Dp) {
    SkeletonBlock(
        Modifier
            .fillMaxWidth()
            .height(height),
    )
}
