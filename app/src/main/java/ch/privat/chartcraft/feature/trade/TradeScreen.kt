package ch.privat.chartcraft.feature.trade

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.market.ChartRange
import ch.privat.chartcraft.data.market.MarketSource
import ch.privat.chartcraft.data.user.SavedDrawing
import ch.privat.chartcraft.data.user.resultAt
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.DateFormat
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.Magnet
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.domain.currency
import ch.privat.chartcraft.feature.simulator.IndicatorSheet
import ch.privat.chartcraft.feature.simulator.Sketch
import ch.privat.chartcraft.feature.simulator.ToolSheet
import ch.privat.chartcraft.feature.simulator.hints
import ch.privat.chartcraft.feature.simulator.labelRes
import ch.privat.chartcraft.ui.chart.CandleChart
import ch.privat.chartcraft.ui.chart.ChartViewport
import ch.privat.chartcraft.ui.chart.DrawingEditor
import ch.privat.chartcraft.ui.chart.PriceLineKind
import ch.privat.chartcraft.ui.chart.ViewportSaver
import ch.privat.chartcraft.ui.chart.chartDescription
import ch.privat.chartcraft.ui.components.DirectionButton
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.MoneyChange
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.RowDivider
import ch.privat.chartcraft.ui.components.SettingsButton
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.components.TextTabs
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

/** So viele Kerzen zeigt der Chart zu Beginn. */
private const val START_CANDLES = 80f

/** Ab dieser Breite steht der Chart im Querformat neben der Bedienung. */
private val SideBySideWidth = 560.dp
private val SidePanelWidth = 320.dp

/** Ist die Tastatur offen, bleibt darunter kein Platz für Chart und Auftragsblatt zugleich. */
private val MinHeightForBoth = 440.dp
private const val SHEET_SHARE = 0.52f

/** Platz für das längste Wort unter dem Magnet. */
private val MagnetWidth = 64.dp

/** Alles, was der Chart auslösen kann. */
class TradeActions(
    val onSelectMode: (AccountKind) -> Unit,
    val onSelectRange: (ChartRange) -> Unit,
    val onSelectZoom: (Timeframe) -> Unit,
    val onToggleIndicator: (Indicator) -> Unit,
    val onSelectTool: (DrawingTool?) -> Unit,
    val onNextMagnet: () -> Unit,
    val onPlacePoint: (Anchor) -> Unit,
    val onRemoveLastPoint: () -> Unit,
    val onSelectDrawing: (id: String?) -> Unit,
    val onMoveDrawing: (id: String, points: List<Anchor>) -> Unit,
    val onDeleteDrawing: (id: String) -> Unit,
    val onUndoDrawing: () -> Unit,
    val onRedoDrawing: () -> Unit,
    val onDragLine: (PriceLineKind, Double) -> Unit,
    val onStartReplay: (time: Long?) -> Unit,
    val onToggleHidden: () -> Unit,
    val onNextSpeed: () -> Unit,
    val onTogglePlaying: () -> Unit,
    val onStep: () -> Unit,
    val onOpenTicket: (Direction) -> Unit,
    val onChangeTicket: (Ticket) -> Unit,
    val onSubmit: () -> Unit,
    val onChangeEdit: (PositionEdit) -> Unit,
    val onSaveEdit: () -> Unit,
    val onCloseSheet: () -> Unit,
    val onDismissNotice: () -> Unit,
    val onRetry: () -> Unit,
    val onRetryLedgers: () -> Unit,
    val onOpenChapter: (chapterId: String) -> Unit,
    val onOpenAccount: () -> Unit,
    val onOpenSettings: () -> Unit,
)

@Composable
fun TradeRoot(
    onOpenChapter: (chapterId: String) -> Unit,
    onOpenAccount: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: TradeViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.watch()
        onStopOrDispose { viewModel.unwatch() }
    }
    // Eine Meldung gehört zu ihrem Bereich und soll im nächsten keinen Platz mehr brauchen.
    DisposableEffect(viewModel) { onDispose(viewModel::dismissNotice) }
    val actions = remember(viewModel, onOpenChapter, onOpenAccount, onOpenSettings) {
        TradeActions(
            onSelectMode = viewModel::selectMode,
            onSelectRange = viewModel::selectRange,
            onSelectZoom = viewModel::selectZoom,
            onToggleIndicator = viewModel::toggleIndicator,
            onSelectTool = viewModel::selectTool,
            onNextMagnet = viewModel::nextMagnet,
            onPlacePoint = viewModel::placePoint,
            onRemoveLastPoint = viewModel::removeLastPoint,
            onSelectDrawing = viewModel::selectDrawing,
            onMoveDrawing = viewModel::moveDrawing,
            onDeleteDrawing = viewModel::deleteDrawing,
            onUndoDrawing = viewModel::undoDrawing,
            onRedoDrawing = viewModel::redoDrawing,
            onDragLine = viewModel::dragLine,
            onStartReplay = viewModel::startReplay,
            onToggleHidden = viewModel::toggleHidden,
            onNextSpeed = viewModel::nextSpeed,
            onTogglePlaying = viewModel::togglePlaying,
            onStep = viewModel::step,
            onOpenTicket = viewModel::openTicket,
            onChangeTicket = viewModel::changeTicket,
            onSubmit = viewModel::submit,
            onChangeEdit = viewModel::changeEdit,
            onSaveEdit = viewModel::saveEdit,
            onCloseSheet = viewModel::closeSheet,
            onDismissNotice = viewModel::dismissNotice,
            onRetry = viewModel::retry,
            onRetryLedgers = viewModel::loadLedgers,
            onOpenChapter = onOpenChapter,
            onOpenAccount = onOpenAccount,
            onOpenSettings = onOpenSettings,
        )
    }
    BackHandler(enabled = state.isSheetOpen) { viewModel.closeSheet() }
    BackHandler(enabled = state.selectedDrawing != null) { viewModel.selectDrawing(null) }
    BackHandler(enabled = state.sketch != null) { viewModel.selectTool(null) }
    TradeScreen(state, actions)
}

@Composable
fun TradeScreen(state: TradeUiState, actions: TradeActions) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight && maxWidth >= SideBySideWidth) {
            Row {
                ChartArea(
                    state,
                    actions,
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                Column(Modifier.width(SidePanelWidth)) {
                    if (state.isSheetOpen) {
                        SheetArea(state, actions, Modifier.fillMaxHeight())
                    } else {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Header(state, actions)
                            Toolbar(state, actions)
                            Messages(state, actions)
                            Controls(state, actions)
                        }
                    }
                }
            }
        } else {
            val showsBoth = maxHeight >= MinHeightForBoth
            val sheetHeight = if (showsBoth) maxHeight * SHEET_SHARE else maxHeight
            Column {
                if (!state.isSheetOpen || showsBoth) {
                    Header(state, actions)
                    if (!state.isSheetOpen) Toolbar(state, actions)
                    ChartArea(
                        state,
                        actions,
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }
                if (state.isSheetOpen) {
                    Messages(state, actions)
                    SheetArea(state, actions, Modifier.heightIn(max = sheetHeight))
                } else {
                    Messages(state, actions)
                    Controls(state, actions)
                }
            }
        }
    }
}

internal val TradeUiState.isSheetOpen: Boolean get() = ticket != null || edit != null

@get:StringRes
internal val AccountKind.labelRes: Int
    get() = if (this == AccountKind.LIVE) R.string.mode_live else R.string.mode_replay

@get:StringRes
private val ChartRange.labelRes: Int
    get() = when (this) {
        ChartRange.DAY -> R.string.range_day
        ChartRange.WEEK -> R.string.range_week
        ChartRange.MONTH -> R.string.range_month
        ChartRange.YEAR -> R.string.range_year
    }

/** Markt, Kurs und Umschalter für Live und Replay. */
@Composable
private fun Header(state: TradeUiState, actions: TradeActions) {
    Row(Modifier.padding(start = Spacing.l, end = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.market_pair, state.mode.currency.name),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            NumberText(NumberFormat.price(state.price), style = ChartCraftTheme.numbers.medium)
        }
        ModeTabs(state.mode, actions.onSelectMode)
        SettingsButton(actions.onOpenSettings)
    }
}

@Composable
internal fun ModeTabs(selected: AccountKind, onSelect: (AccountKind) -> Unit) =
    TextTabs(AccountKind.entries, selected, onSelect, label = { stringResource(it.labelRes) })

@Composable
private fun Toolbar(state: TradeUiState, actions: TradeActions) {
    var showTools by rememberSaveable { mutableStateOf(false) }
    var showIndicators by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.padding(horizontal = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            when (state.mode) {
                AccountKind.LIVE ->
                    TextTabs(ChartRange.entries, state.live.range, actions.onSelectRange, { stringResource(it.labelRes) })
                AccountKind.REPLAY ->
                    TextTabs(Timeframe.entries, state.replay.zoom, actions.onSelectZoom, { it.label })
            }
        }
        IconButton(onClick = { showIndicators = true }) {
            Icon(painterResource(R.drawable.ic_indicator), stringResource(R.string.indicators))
        }
        IconButton(onClick = { showTools = true }, enabled = state.series != null) {
            Icon(painterResource(R.drawable.ic_draw), stringResource(R.string.draw))
        }
    }
    if (showIndicators) {
        IndicatorSheet(
            selected = state.indicators,
            onToggle = actions.onToggleIndicator,
            onDismiss = { showIndicators = false },
            onRead = {
                showIndicators = false
                actions.onOpenChapter(it.chapterId)
            },
        )
    }
    if (showTools) {
        ToolSheet(
            onSelect = {
                showTools = false
                actions.onSelectTool(it)
            },
            onDismiss = { showTools = false },
            onRead = {
                showTools = false
                actions.onOpenChapter(it.chapterId)
            },
        )
    }
}

@Composable
private fun ChartArea(state: TradeUiState, actions: TradeActions, modifier: Modifier) {
    when (state.mode) {
        AccountKind.LIVE -> StateContainer(state.live.series, actions.onRetry, { ChartSkeleton() }, modifier) {
            Chart(it, state, actions, key = "live-${state.live.source}-${state.live.range}")
        }
        AccountKind.REPLAY -> StateContainer(state.replay.status, actions.onRetry, { ChartSkeleton() }, modifier) {
            val series = state.replay.series
            if (series == null) {
                ReplayStart(state.replay.startTimes, actions.onStartReplay, Modifier.fillMaxSize())
            } else {
                Chart(series, state, actions, key = "${state.replay.id}-${state.replay.zoom}")
            }
        }
    }
}

@Composable
private fun ChartSkeleton() = SkeletonBlock(
    Modifier
        .fillMaxSize()
        .padding(Spacing.l),
)

@Composable
private fun Chart(series: PriceSeries, state: TradeUiState, actions: TradeActions, key: String) {
    // Der Live-Kurs ändert sich öfter als der Chart, darum zählen nur die Teile, die man sieht.
    val lines = state.priceLines()
    val data = remember(series, state.drawings, state.indicators, state.replay.isHidden, lines) {
        state.chart(series)
    }
    var viewport by rememberSaveable(key, saver = ViewportSaver) {
        mutableStateOf(ChartViewport.latest(data.total, START_CANDLES))
    }
    var shown by remember(key) { mutableStateOf(series) }
    if (shown !== series) {
        viewport = viewport.follow(shown, series, data.total)
        shown = series
    }
    val editor = DrawingEditor(
        tool = state.sketch?.tool,
        points = state.sketch?.points.orEmpty(),
        selectedId = state.selectedDrawing,
        magnet = state.magnet,
        onPoint = actions.onPlacePoint,
        onSelect = actions.onSelectDrawing,
        onChange = actions.onMoveDrawing,
    ).takeUnless { state.isSheetOpen }
    val current = viewport.panBy(0f, data.total)
    Column {
        Box(Modifier.weight(1f)) {
            CandleChart(
                data = data,
                viewport = current,
                onViewportChange = { viewport = it },
                description = chartDescription(data),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = Spacing.s),
                editor = editor,
                onDragLine = actions.onDragLine.takeIf { state.isSheetOpen },
                scaleKey = key,
            )
            // Schwebt über dem Chart. Daneben würde jede Auswahl den Chart stauchen und die Linie verschieben.
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = Spacing.s)
                    .padding(bottom = Spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    if (current.lastIndex < series.candles.size) {
                        ChartButton(R.drawable.ic_fit, R.string.chart_latest) { viewport = current.toLatest(data.total) }
                    }
                    if (editor != null) HistoryButtons(state.history, actions)
                }
                state.drawings.find { it.id == state.selectedDrawing }?.let { SelectionBar(it, actions) }
            }
        }
    }
}

/** Beide Knöpfe erscheinen mit der ersten Änderung, damit sie danach nicht die Plätze tauschen. */
@Composable
private fun HistoryButtons(history: DrawingHistory, actions: TradeActions) {
    if (history.done.isEmpty() && history.undone.isEmpty()) return
    ChartButton(R.drawable.ic_undo, R.string.undo, history.done.isNotEmpty(), actions.onUndoDrawing)
    ChartButton(R.drawable.ic_redo, R.string.redo, history.undone.isNotEmpty(), actions.onRedoDrawing)
}

@Composable
private fun ChartButton(
    @DrawableRes iconRes: Int,
    @StringRes labelRes: Int,
    enabled: Boolean = true,
    onClick: () -> Unit,
) = FilledTonalIconButton(onClick, enabled = enabled, shape = MaterialTheme.shapes.medium) {
    Icon(painterResource(iconRes), stringResource(labelRes))
}

/** Was sich mit der gewählten Zeichnung tun lässt. */
@Composable
private fun SelectionBar(drawing: SavedDrawing, actions: TradeActions) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val name = DrawingTool.entries.find { it.name == drawing.tool }?.let { stringResource(it.labelRes) }.orEmpty()
    Row(Modifier.padding(start = Spacing.m), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        IconButton(onClick = { actions.onDeleteDrawing(drawing.id) }) {
            Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.draw_delete))
        }
        IconButton(onClick = { actions.onSelectDrawing(null) }) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.draw_deselect))
        }
    }
}

@get:StringRes
private val Magnet.labelRes: Int
    get() = when (this) {
        Magnet.OFF -> R.string.magnet_off
        Magnet.WEAK -> R.string.magnet_weak
        Magnet.STRONG -> R.string.magnet_strong
    }

/** Sagt, welcher Punkt als Nächstes anzutippen ist. */
@Composable
private fun SketchBar(sketch: Sketch, magnet: Magnet, actions: TradeActions, modifier: Modifier) = Surface(modifier) {
    Row(Modifier.padding(start = Spacing.l, end = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(
                R.string.draw_next_point,
                stringResource(sketch.tool.labelRes),
                stringResource(sketch.tool.hints[sketch.points.size]),
            ),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        MagnetButton(magnet, actions.onNextMagnet)
        IconButton(onClick = actions.onRemoveLastPoint, enabled = sketch.points.isNotEmpty()) {
            Icon(painterResource(R.drawable.ic_undo), stringResource(R.string.draw_undo_point))
        }
        IconButton(onClick = { actions.onSelectTool(null) }) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.draw_cancel))
        }
    }
}

/** Jeder Tipp schaltet eine Stufe weiter. */
@Composable
private fun MagnetButton(magnet: Magnet, onNext: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.magnet)
    Column(
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onNext)
            .heightIn(min = Sizes.touchTarget)
            .width(MagnetWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_magnet),
            contentDescription = description,
            tint = if (magnet == Magnet.OFF) colors.onSurfaceVariant else colors.primary,
        )
        LimitedFontScale { Text(stringResource(magnet.labelRes), style = MaterialTheme.typography.labelMedium, maxLines = 1) }
    }
}

/** Quelle und Alter des Kurses, Fehler und das, was gerade passiert ist. */
@Composable
private fun Messages(state: TradeUiState, actions: TradeActions) {
    state.notice?.let { NoticeRow(it.text(), actions.onDismissNotice) }
    if (state.ledgers is LoadState.Error) {
        ProblemRow(stringResource(R.string.account_error), actions.onRetryLedgers)
    }
    if (state.mode == AccountKind.LIVE) {
        state.live.problem?.let { ProblemRow(stringResource(it.textRes), actions.onRetry) }
        if (state.live.keyLost) ProblemRow(stringResource(R.string.key_lost), onRetry = null)
        Text(
            text = listOfNotNull(
                stringResource(
                    when (state.live.source) {
                        MarketSource.COINGECKO -> R.string.source_coingecko
                        MarketSource.BITPANDA -> R.string.source_bitpanda
                    },
                ),
                state.live.price?.let { stringResource(R.string.price_time, DateFormat.minute(it.time)) },
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xs),
        )
    }
}

@Composable
internal fun NoticeRow(text: String, onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(Modifier.padding(start = Spacing.l), verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            IconButton(onClick = onDismiss) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.dismiss))
            }
        }
    }
}

@Composable
internal fun ProblemRow(text: String, onRetry: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .padding(horizontal = Spacing.l)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
        )
        if (onRetry != null) TextButton(onClick = onRetry) { Text(stringResource(R.string.retry_short)) }
    }
}

/** Replay-Leiste, offene Positionen und die beiden Knöpfe für neue Aufträge. */
@Composable
private fun Controls(state: TradeUiState, actions: TradeActions) {
    if (state.series == null) return
    Box {
        TradeControls(state, actions)
        // Deckt die Bedienung ab statt sie zu entfernen, sonst wächst der Chart beim Zeichnen und springt danach zurück.
        state.sketch?.let { SketchBar(it, state.magnet, actions, Modifier.matchParentSize()) }
    }
}

@Composable
private fun TradeControls(state: TradeUiState, actions: TradeActions) = Column {
    var showNew by rememberSaveable { mutableStateOf(false) }
    RowDivider()
    if (state.mode == AccountKind.REPLAY) ReplayBar(state.replay, actions, onNew = { showNew = true })
    PositionsRow(state, actions.onOpenAccount)
    Row(
        modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        listOf(Direction.SHORT, Direction.LONG).forEach { direction ->
            DirectionButton(
                direction = direction,
                onClick = { actions.onOpenTicket(direction) },
                enabled = state.canTrade,
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (showNew) {
        val ledger = state.ledger
        NewReplayDialog(
            hasOpenTrades = ledger != null && (ledger.open.isNotEmpty() || ledger.pending.isNotEmpty()),
            startTimes = state.replay.startTimes,
            onStart = {
                showNew = false
                actions.onStartReplay(it)
            },
            onDismiss = { showNew = false },
        )
    }
}

/** Führt zum Konto, wo sich Positionen und Aufträge bearbeiten lassen. */
@Composable
private fun PositionsRow(state: TradeUiState, onOpen: () -> Unit) {
    val ledger = state.ledger ?: return
    if (ledger.open.isEmpty() && ledger.pending.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = Sizes.touchTarget)
            .padding(horizontal = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = listOfNotNull(
                ledger.open.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.position_count, it, it) },
                ledger.pending.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.order_count, it, it) },
            ).joinToString(", "),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        val price = state.price
        if (ledger.open.isNotEmpty() && price != null) {
            MoneyChange(ledger.open.sumOf { it.resultAt(price) }, ledger.currency, style = ChartCraftTheme.numbers.compact)
        }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
    }
}

@Composable
private fun SheetArea(state: TradeUiState, actions: TradeActions, modifier: Modifier) {
    val ledger = state.ledger ?: return
    val price = state.price
    if (state.ticket != null && price != null) {
        OrderSheet(
            ticket = state.ticket,
            ledger = ledger,
            price = price,
            canUseLeverage = state.canUseLeverage,
            onChange = actions.onChangeTicket,
            onOpenChapter = actions.onOpenChapter,
            onSubmit = actions.onSubmit,
            onClose = actions.onCloseSheet,
            modifier = modifier,
        )
    } else if (state.edit != null) {
        EditSheet(
            edit = state.edit,
            ledger = ledger,
            price = price,
            onChange = actions.onChangeEdit,
            onSave = actions.onSaveEdit,
            onClose = actions.onCloseSheet,
            modifier = modifier,
        )
    }
}
