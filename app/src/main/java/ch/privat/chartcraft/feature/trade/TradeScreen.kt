package ch.privat.chartcraft.feature.trade

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.privat.chartcraft.R
import ch.privat.chartcraft.alert.rememberNotificationAccess
import ch.privat.chartcraft.data.market.LiveInterval
import ch.privat.chartcraft.data.market.MarketSource
import ch.privat.chartcraft.data.user.AppSettings
import ch.privat.chartcraft.data.user.DrawingBar
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.data.user.SavedDrawing
import ch.privat.chartcraft.data.user.resultAt
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.DateFormat
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingLook
import ch.privat.chartcraft.domain.DrawingStyle
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.IndicatorSettings
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.PriceChange
import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.domain.points
import ch.privat.chartcraft.domain.withPrice
import ch.privat.chartcraft.feature.simulator.IndicatorSheet
import ch.privat.chartcraft.feature.simulator.labelRes
import ch.privat.chartcraft.ui.chart.CandleChart
import ch.privat.chartcraft.ui.chart.ChartCamera
import ch.privat.chartcraft.ui.chart.ChartViewport
import ch.privat.chartcraft.ui.chart.DrawingEditor
import ch.privat.chartcraft.ui.chart.PriceLineKind
import ch.privat.chartcraft.ui.chart.ViewportSaver
import ch.privat.chartcraft.ui.chart.chartDescription
import ch.privat.chartcraft.ui.components.DirectionButton
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.MoneyChange
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.RowDivider
import ch.privat.chartcraft.ui.components.SettingsButton
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.components.TextTab
import ch.privat.chartcraft.ui.components.TextTabs
import ch.privat.chartcraft.ui.components.signColor
import ch.privat.chartcraft.ui.components.spokenNumber
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing
import kotlinx.coroutines.delay

/** So lange steht eine Erfolgsmeldung da. */
private val ChangeIconSize = 12.dp
private const val NOTICE_MS = 8_000L

/** So viele Kerzen zeigt der Chart zu Beginn. */
private const val START_CANDLES = 80f

/** So viele Kerzen vor dem linken Rand holt der Live-Chart ältere, damit sie beim Weiterwischen schon da sind. */
private const val OLDER_AHEAD = 200f

/** So viele Reiter stehen vor der gewählten Kerzenlänge. */
private const val INTERVALS_BEFORE = 2

/** Dauer der Bewegungen in Millisekunden. */
private const val NEW_CANDLE_MS = 120
private const val TO_LATEST_MS = 300
private const val RESET_MS = 200
private const val FLASH_MS = 400
private const val FLASH_ALPHA = 0.25f

/** Ab dieser Breite steht der Chart im Querformat neben der Bedienung. */
private val SideBySideWidth = 560.dp
private val SidePanelWidth = 320.dp

/** Das Auftragsblatt fährt von unten hoch und wieder hinunter. */
private const val SHEET_MS = 250
internal val SheetEnter = expandVertically(tween(SHEET_MS), expandFrom = Alignment.Top)
internal val SheetExit = shrinkVertically(tween(SHEET_MS), shrinkTowards = Alignment.Top)

/** Platz für das breiteste Schild einer Linie am linken Rand, «Einstieg». */
private val LineTagWidth = 56.dp

/** Ist die Tastatur offen, bleibt darunter kein Platz für Chart und Auftragsblatt zugleich. */
private val MinHeightForBoth = 440.dp
private const val SHEET_SHARE = 0.6f
private const val LARGE_FONT = 1.3f

/** Unter den Kurswerten und dem Knopf für den Massstab. */

/** Alles, was der Chart auslösen kann. */
class TradeActions(
    val onSelectMode: (AccountKind) -> Unit,
    val onSelectInterval: (LiveInterval) -> Unit,
    val onLoadOlder: () -> Unit,
    val onSelectZoom: (Timeframe) -> Unit,
    val onToggleIndicator: (Indicator) -> Unit,
    val onChangeIndicator: (Indicator, IndicatorSettings) -> Unit,
    val onSelectTool: (DrawingTool?) -> Unit,
    val onNextMagnet: () -> Unit,
    val onPlacePoint: (Anchor) -> Unit,
    val onRemoveLastPoint: () -> Unit,
    val onSelectDrawing: (id: String?) -> Unit,
    val onMoveDrawing: (id: String, points: List<Anchor>) -> Unit,
    val onDeleteDrawing: (id: String) -> Unit,
    val onDuplicateDrawing: (id: String) -> Unit,
    val onOpenPlan: (id: String) -> Unit,
    val onChangeDrawing: (SavedDrawing) -> Unit,
    /** Merkt sich das Aussehen für neue Zeichnungen. null gilt wieder die Vorgabe der App. */
    val onSetStandard: (DrawingTool, DrawingStyle?) -> Unit,
    val onHideDrawings: (Boolean) -> Unit,
    val onChangeBar: (DrawingBar) -> Unit,
    val onUndoDrawing: () -> Unit,
    val onRedoDrawing: () -> Unit,
    val onDragLine: (PriceLineKind, Double) -> Unit,
    val onEditPosition: (positionId: String) -> Unit,
    val onStartReplay: (time: Long?) -> Unit,
    val onToggleHidden: () -> Unit,
    val onSelectSpeed: (ReplaySpeed) -> Unit,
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
    val onOpenList: (TradeList) -> Unit,
    val onEditOrder: (orderId: String) -> Unit,
    val onCancelOrders: (orderIds: List<String>) -> Unit,
    val onRestoreOrders: () -> Unit,
    val onChangeOrderEdit: (OrderEdit) -> Unit,
    val onSaveOrderEdit: () -> Unit,
    val onOpenJournal: (positionId: String) -> Unit,
    val onOpenSettings: () -> Unit,
    val onFullscreen: (Boolean) -> Unit,
    /** Ohne ID entsteht ein neuer Alarm. */
    val onSaveAlert: (id: String?, price: Double) -> Unit,
    val onRemoveAlert: (id: String) -> Unit,
    val onAddLine: (price: Double) -> Unit,
    /** Schliesst den Anteil der Position, 1 ist alles. */
    val onClosePosition: (positionId: String, share: Double) -> Unit,
    val onOpenReview: () -> Unit,
    /** Ohne Rückfrage schliesst schon der erste Tipp. */
    val asksToClose: Boolean = true,
)

@Composable
fun TradeRoot(
    settings: AppSettings,
    onOpenChapter: (chapterId: String) -> Unit,
    onOpenJournal: (positionId: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenReview: () -> Unit,
    viewModel: TradeViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val options by settings.options.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.watch()
        onStopOrDispose { viewModel.unwatch() }
    }
    // Eine Meldung gehört zu ihrem Bereich und soll im nächsten keinen Platz mehr brauchen.
    DisposableEffect(viewModel) { onDispose(viewModel::dismissNotice) }
    val keys = arrayOf(onOpenChapter, onOpenJournal, onOpenSettings, onOpenReview, options.asksToClose)
    val actions = remember(viewModel, *keys) {
        TradeActions(
            onSelectMode = viewModel::selectMode,
            onSelectInterval = viewModel::selectInterval,
            onLoadOlder = viewModel::loadOlder,
            onSelectZoom = viewModel::selectZoom,
            onToggleIndicator = viewModel::toggleIndicator,
            onChangeIndicator = viewModel::changeIndicator,
            onSelectTool = viewModel::selectTool,
            onNextMagnet = viewModel::nextMagnet,
            onPlacePoint = viewModel::placePoint,
            onRemoveLastPoint = viewModel::removeLastPoint,
            onSelectDrawing = viewModel::selectDrawing,
            onMoveDrawing = viewModel::moveDrawing,
            onDeleteDrawing = viewModel::deleteDrawing,
            onDuplicateDrawing = viewModel::duplicateDrawing,
            onOpenPlan = viewModel::openPlan,
            onChangeDrawing = viewModel::changeDrawing,
            onSetStandard = viewModel::setStandard,
            onHideDrawings = viewModel::hideDrawings,
            onChangeBar = viewModel::changeBar,
            onUndoDrawing = viewModel::undoDrawing,
            onRedoDrawing = viewModel::redoDrawing,
            onDragLine = viewModel::dragLine,
            onEditPosition = { viewModel.editPosition(viewModel.state.value.mode, it) },
            onStartReplay = viewModel::startReplay,
            onToggleHidden = viewModel::toggleHidden,
            onSelectSpeed = viewModel::selectSpeed,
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
            onOpenList = viewModel::openList,
            onEditOrder = { viewModel.editOrder(viewModel.state.value.mode, it) },
            onCancelOrders = { viewModel.cancelOrders(viewModel.state.value.mode, it) },
            onRestoreOrders = viewModel::restoreOrders,
            onChangeOrderEdit = viewModel::changeOrderEdit,
            onSaveOrderEdit = viewModel::saveOrderEdit,
            onOpenJournal = onOpenJournal,
            onOpenSettings = onOpenSettings,
            onFullscreen = viewModel::setFullscreen,
            onSaveAlert = viewModel::saveAlert,
            onRemoveAlert = viewModel::removeAlert,
            onAddLine = viewModel::addLine,
            onClosePosition = { id, share -> viewModel.closePosition(viewModel.state.value.mode, id, share) },
            onOpenReview = onOpenReview,
            asksToClose = options.asksToClose,
        )
    }
    BackHandler(enabled = state.isSheetOpen) { viewModel.closeSheet() }
    BackHandler(enabled = state.selectedDrawing != null) { viewModel.selectDrawing(null) }
    BackHandler(enabled = state.sketch != null) { viewModel.selectTool(null) }
    TradeScreen(state, actions)
}

@Composable
fun TradeScreen(state: TradeUiState, actions: TradeActions) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state.notice) { state.notice?.haptic?.let(haptics::performHapticFeedback) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight && maxWidth >= SideBySideWidth) {
            Row {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    ChartArea(state, actions, Modifier.fillMaxSize())
                    if (state.series != null && !state.isSheetOpen) {
                        // Liegt die Zeichenleiste unten, rückt der Knopf darüber.
                        val bar = if (state.bar.isShown && !state.bar.isOnTop) Sizes.touchTarget + Spacing.l else 0.dp
                        FullscreenButton(
                            isFullscreen = state.isFullscreen,
                            onChange = actions.onFullscreen,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(bottom = bar),
                        )
                    }
                }
                // Ein Auftragsblatt braucht immer seinen Platz.
                if (!state.isFullscreen || state.isSheetOpen) {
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
            }
        } else {
            val showsBoth = maxHeight >= MinHeightForBoth
            val sheetHeight = if (showsBoth) maxHeight * SHEET_SHARE else maxHeight
            Column {
                if (!state.isSheetOpen || showsBoth) {
                    Header(state, actions)
                    AnimatedVisibility(!state.isSheetOpen, enter = SheetEnter, exit = SheetExit) {
                        Toolbar(state, actions)
                    }
                    ChartArea(
                        state,
                        actions,
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }
                Messages(state, actions)
                // Das Blatt wächst, während die Bedienung schrumpft. Der Chart darüber folgt der Summe.
                AnimatedVisibility(!state.isSheetOpen, enter = SheetEnter, exit = SheetExit) { Controls(state, actions) }
                // Beim Schliessen ist der Auftrag schon weg, das Blatt fährt aber noch hinunter.
                val shown = remember { mutableStateOf(state) }
                if (state.isSheetOpen) shown.value = state
                AnimatedVisibility(state.isSheetOpen, enter = SheetEnter, exit = SheetExit) {
                    SheetArea(shown.value, actions, Modifier.heightIn(max = sheetHeight))
                }
            }
        }
    }
}

/** Liegt in der Ecke zwischen Zeitachse und Preisspalte, wo nichts gezeichnet wird. */
@Composable
private fun FullscreenButton(isFullscreen: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier) {
    // Die Zurück-Taste beendet zuerst das Vollbild.
    BackHandler(enabled = isFullscreen) { onChange(false) }
    IconButton(onClick = { onChange(!isFullscreen) }, modifier) {
        Icon(
            painter = painterResource(if (isFullscreen) R.drawable.ic_shrink else R.drawable.ic_expand),
            contentDescription = stringResource(if (isFullscreen) R.string.fullscreen_off else R.string.fullscreen),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal val TradeUiState.isSheetOpen: Boolean get() = ticket != null || edit != null || orderEdit != null || (list != null && hasOpenTrades)

@get:StringRes
internal val AccountKind.labelRes: Int
    get() = if (this == AccountKind.LIVE) R.string.mode_live else R.string.mode_replay

/** Markt, Kurs und Umschalter für Live und Replay. */
@Composable
private fun Header(state: TradeUiState, actions: TradeActions) {
    Row(Modifier.padding(start = Spacing.l, end = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.market_pair),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            NumberText(NumberFormat.price(state.price), priceFlash(state), ChartCraftTheme.numbers.large)
            state.change?.let { Change(it) }
        }
        ModeTabs(state.mode, actions.onSelectMode)
        SettingsButton(actions.onOpenSettings)
    }
}

/** Der Grund leuchtet bei einem neuen Kurs kurz auf. Die Zahl selbst springt sofort, sie darf nie nachlaufen. */
@Composable
private fun priceFlash(state: TradeUiState): Modifier {
    val flash = remember { Animatable(0f) }
    var color by remember { mutableStateOf(Color.Transparent) }
    val trading = ChartCraftTheme.trading
    val chart = state.mode to state.replay.id
    var last by remember(chart) { mutableStateOf(state.price) }
    val price = state.price
    LaunchedEffect(chart, price) {
        val before = last
        last = price
        flash.snapTo(0f)
        if (before == null || price == null || before == price || state.replay.isFast) return@LaunchedEffect
        color = if (price > before) trading.bullish else trading.bearish
        flash.snapTo(FLASH_ALPHA)
        flash.animateTo(0f, tween(FLASH_MS))
    }
    return Modifier.drawBehind {
        if (flash.value > 0f) drawRoundRect(color.copy(alpha = flash.value), cornerRadius = CornerRadius(4.dp.toPx()))
    }
}

/**
 * Richtung und Prozent seit dem Schluss des Vortags. Der Betrag in der Währung steht nur im vorgelesenen Text.
 */
@Composable
internal fun Change(change: PriceChange) {
    val text = NumberFormat.signedPercent(change.share)
    val spoken = "${NumberFormat.signedPrice(change.amount)}  $text"
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        val color = signColor(text)
        if (change.amount != 0.0) {
            Icon(
                painter = painterResource(if (change.amount > 0) R.drawable.ic_rising else R.drawable.ic_falling),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(ChangeIconSize),
            )
        }
        NumberText(
            text = text,
            style = ChartCraftTheme.numbers.compact,
            color = color,
            contentDescription = stringResource(
                R.string.change_replay,
                spokenNumber(spoken),
            ),
        )
        Text(
            text = stringResource(R.string.change_day),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

@Composable
internal fun ModeTabs(selected: AccountKind, onSelect: (AccountKind) -> Unit) =
    TextTabs(AccountKind.entries, selected, onSelect, label = { stringResource(it.labelRes) }, hasTrack = true)

@Composable
private fun Toolbar(state: TradeUiState, actions: TradeActions) {
    var showIndicators by rememberSaveable { mutableStateOf(false) }
    var showAlerts by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.padding(horizontal = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            when (state.mode) {
                AccountKind.LIVE ->
                    Intervals(state.live.interval, actions.onSelectInterval)
                AccountKind.REPLAY ->
                    TextTabs(Timeframe.entries, state.replay.zoom, actions.onSelectZoom, { it.label })
            }
        }
        if (state.mode == AccountKind.LIVE) {
            val isWaiting = state.alerts.any { it.firedAt == null }
            IconButton(onClick = { showAlerts = true }) {
                Icon(
                    painter = painterResource(if (isWaiting) R.drawable.ic_bell_filled else R.drawable.ic_bell),
                    contentDescription = stringResource(R.string.alerts),
                )
            }
        }
        IconButton(onClick = { showIndicators = true }) {
            Icon(painterResource(R.drawable.ic_indicator), stringResource(R.string.indicators))
        }
        IconToggleButton(
            checked = state.bar.isShown,
            onCheckedChange = { actions.onChangeBar(state.bar.copy(isShown = it)) },
            enabled = state.series != null,
        ) { Icon(painterResource(R.drawable.ic_draw), stringResource(R.string.draw)) }
    }
    if (showAlerts) AlertSheet(state, actions, onDismiss = { showAlerts = false })
    if (showIndicators) {
        IndicatorSheet(
            selected = state.indicators,
            settings = state.indicatorSettings,
            onChange = actions.onChangeIndicator,
            onToggle = actions.onToggleIndicator,
            onDismiss = { showIndicators = false },
            onRead = {
                showIndicators = false
                actions.onOpenChapter(it.chapterId)
            },
        )
    }
}

/** Mehr Kerzenlängen, als nebeneinander Platz haben. Die gewählte ist immer zu sehen. */
@Composable
private fun Intervals(selected: LiveInterval, onSelect: (LiveInterval) -> Unit) {
    val list = rememberLazyListState(maxOf(0, selected.ordinal - INTERVALS_BEFORE))
    LazyRow(Modifier.selectableGroup(), list) {
        items(LiveInterval.entries) { interval ->
            TextTab(interval.label, interval == selected, onClick = { onSelect(interval) })
        }
    }
}

@Composable
private fun ChartArea(state: TradeUiState, actions: TradeActions, modifier: Modifier) {
    when (state.mode) {
        AccountKind.LIVE -> StateContainer(state.live.series, actions.onRetry, { ChartSkeleton() }, modifier) {
            val price = state.live.price
            val series = remember(it, price) { if (price == null) it else it.withPrice(price.price, price.time) }
            Chart(series, state, actions, key = "live-${state.live.interval}")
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
    // Der Zustand ändert sich öfter als der Chart, darum zählen nur die Teile, die man sieht.
    val lines = state.priceLines()
    val data = remember(
        series,
        state.drawings,
        state.hidesDrawings,
        state.indicators,
        state.indicatorSettings,
        state.replay.isHidden,
        state.keyLevels(series.stepMs),
        lines,
    ) {
        state.chart(series)
    }
    val saved = rememberSaveable(key, saver = ViewportSaver) {
        mutableStateOf(ChartViewport.latest(data.total, START_CANDLES))
    }
    val scope = rememberCoroutineScope()
    val camera = remember(saved) { ChartCamera(saved, scope) }
    var shown by remember(key) { mutableStateOf(series) }
    if (shown !== series) {
        val old = shown
        val to = camera.destination.follow(old, series, data.total)
        val isEmpty = old.times.isEmpty() || series.times.isEmpty()
        val from = if (isEmpty) to else camera.destination.stay(old, series, data.total)
        camera.jumpTo(if (state.mode == AccountKind.REPLAY && state.replay.glides(from, to)) from else to)
        if (camera.viewport != to) camera.moveTo(to, NEW_CANDLE_MS, LinearEasing)
        shown = series
    }
    val editor = DrawingEditor(
        tool = state.sketch?.tool,
        points = state.sketch?.points.orEmpty(),
        look = DrawingLook(state.sketchStyle),
        selectedId = state.selectedDrawing,
        isLocked = state.selected?.locked == true,
        magnet = state.magnet,
        onPoint = actions.onPlacePoint,
        onSelect = actions.onSelectDrawing,
        onChange = actions.onMoveDrawing,
    ).takeUnless { state.isSheetOpen }
    val access = rememberNotificationAccess()
    val addAlert = { price: Double ->
        actions.onSaveAlert(null, price)
        access.ask()
    }
    // Beim Zeichnen gehört der Platz am Rand der Auswahl.
    val canAddAlert = state.mode == AccountKind.LIVE && editor != null && state.selectedDrawing == null
    val total by rememberUpdatedState(data.total)
    if (state.mode == AccountKind.LIVE && state.live.hasOlder) {
        val isNearStart by remember(camera, series) { derivedStateOf { camera.viewport.firstIndex < OLDER_AHEAD } }
        // Gescheiterte Abrufe wiederholen sich, wenn der Kurs das nächste Mal auffrischt.
        LaunchedEffect(isNearStart, series) { if (isNearStart) actions.onLoadOlder() }
    }
    val isBehind by remember(camera, series) { derivedStateOf { camera.destination.lastIndex < series.candles.size } }
    // Mit der Auswahl schliesst auch das Blatt, sonst öffnete es sich bei der nächsten Zeichnung von selbst.
    var sheet by rememberSaveable(state.selectedDrawing) { mutableStateOf<DrawingSheet?>(null) }
    val showsBar = state.bar.isShown && editor != null
    if (editor != null) {
        DrawingSheets(sheet, state, actions, onDismiss = { sheet = null }) { id ->
            // Eine waagrechte Linie ist überall, dafür muss sich der Chart nicht bewegen.
            data.drawings.find { it.id == id && it !is Drawing.HorizontalLine }?.let { drawing ->
                val middle = drawing.points.map { it.index }.average().toFloat()
                camera.moveTo(camera.viewport.centeredOn(middle, data.total), TO_LATEST_MS)
            }
        }
    }
    Column {
        if (showsBar && state.bar.isOnTop) FavoritesBar(state, actions, onOpen = { sheet = it })
        Box(Modifier.weight(1f)) {
            CandleChart(
                data = data,
                viewport = { camera.viewport.panBy(0f, total) },
                onViewportChange = camera::jumpTo,
                description = chartDescription(data) + state.spokenDrawings(),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = Spacing.s),
                editor = editor,
                onDragLine = actions.onDragLine.takeIf { state.isSheetOpen },
                onTapPosition = { id ->
                    if (state.ledger?.pending?.any { it.id == id } == true) actions.onEditOrder(id) else actions.onEditPosition(id)
                },
                onResetTime = { camera.moveTo(ChartViewport.latest(total, START_CANDLES), RESET_MS) },
                scaleKey = key,
                // Bei grosser Schrift bliebe neben dem Auftragsblatt sonst kein Platz für die Kerzen.
                showsLegend = !state.isSheetOpen || LocalDensity.current.fontScale <= LARGE_FONT,
                onAddAlert = addAlert.takeIf { canAddAlert },
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = Spacing.s)
                    .padding(bottom = Spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                if (state.floatsNotice) Notice(state, actions, MaterialTheme.shapes.medium)
                // Rechts neben den Schildern von Einstieg, Stop-Loss und Take-Profit.
                Row(Modifier.padding(start = LineTagWidth), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    if (isBehind) {
                        ChartButton(R.drawable.ic_fit, R.string.chart_latest) {
                            camera.moveTo(camera.viewport.toLatest(data.total), TO_LATEST_MS)
                        }
                    }
                    if (editor != null) HistoryButtons(state.history, actions)
                }
            }
            val selected = state.selected
            if (selected != null && editor != null) {
                // Schwebt über dem Chart. Daneben würde jede Auswahl ihn stauchen und die Linie verschieben.
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(horizontal = Spacing.m),
                ) { SelectionBar(selected, actions, onMore = { sheet = DrawingSheet.STYLE }) }
            }
        }
        if (showsBar && !state.bar.isOnTop) FavoritesBar(state, actions, onOpen = { sheet = it })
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

/**
 * Meldungen schweben über dem Chart. In einer eigenen Zeile stauchten sie ihn, und die Knöpfe rutschten unter dem
 * Finger weg. Neben einem offenen Blatt fehlt dafür der Platz.
 */
private val TradeUiState.floatsNotice: Boolean get() = series != null && !isSheetOpen

@Composable
private fun Notice(state: TradeUiState, actions: TradeActions, shape: Shape = RectangleShape) {
    state.notice?.let { NoticeRow(it, actions.onDismissNotice, actions.onOpenJournal, actions.onRestoreOrders, shape) }
}

/** Quelle und Alter des Kurses, Fehler und das, was gerade passiert ist. */
@Composable
private fun Messages(state: TradeUiState, actions: TradeActions) {
    if (!state.floatsNotice) Notice(state, actions)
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
                        MarketSource.BITPANDA -> if (state.live.price?.isConverted == true) {
                            R.string.source_bitpanda_converted
                        } else {
                            R.string.source_bitpanda
                        }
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
internal fun NoticeRow(
    notice: TradeNotice,
    onDismiss: () -> Unit,
    onOpenJournal: ((positionId: String) -> Unit)? = null,
    onUndo: (() -> Unit)? = null,
    shape: Shape = RectangleShape,
) {
    val accessibility = LocalAccessibilityManager.current
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(notice) {
        if (notice !is TradeNotice.Done && notice !is TradeNotice.Cancelled) return@LaunchedEffect
        // Wer mit Hilfen bedient, kann in den Einstellungen des Handys mehr Zeit verlangen.
        delay(accessibility?.calculateRecommendedTimeoutMillis(NOTICE_MS, containsControls = true) ?: NOTICE_MS)
        dismiss()
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (shape == RectangleShape) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.padding(start = Spacing.l), verticalAlignment = Alignment.CenterVertically) {
            Text(notice.text(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            val positionId = notice.positionId
            if (positionId != null && onOpenJournal != null) {
                TextButton(onClick = { onOpenJournal(positionId) }) { Text(stringResource(R.string.journal_open)) }
            }
            if (notice is TradeNotice.Cancelled && onUndo != null) {
                TextButton(onClick = onUndo) { Text(stringResource(R.string.undo)) }
            }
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
    if (state.mode == AccountKind.REPLAY) {
        // Nach einem Replay mit Trades kommt zuerst seine Bilanz.
        ReplayBar(state.replay, actions, onNew = { if (state.hasReplayTrades) actions.onOpenReview() else showNew = true })
    }
    PositionsRow(state, actions)
    val isHalted = state.isHalted(System.currentTimeMillis())
    if (isHalted) {
        Note(
            text = pluralStringResource(R.plurals.loss_halt, state.lossLimit, state.lossLimit),
            modifier = Modifier.padding(horizontal = Spacing.l),
        )
    }
    Row(
        modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        listOf(Direction.SHORT, Direction.LONG).forEach { direction ->
            DirectionButton(
                direction = direction,
                onClick = { actions.onOpenTicket(direction) },
                enabled = state.canTrade && !isHalted,
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (showNew) {
        NewReplayDialog(
            hasOpenTrades = state.hasOpenTrades,
            startTimes = state.replay.startTimes,
            onStart = {
                showNew = false
                actions.onStartReplay(it)
            },
            onDismiss = { showNew = false },
        )
    }
}

/** Zum Beispiel «2 Positionen, 1 Auftrag», leer ohne offene Trades. */
@Composable
internal fun Ledger.openTrades(): String = listOfNotNull(
    running.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.position_count, it, it) },
    pending.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.order_count, it, it) },
).joinToString(", ")

/** Öffnet die Liste der Positionen oder, ohne solche, die der Aufträge. */
@Composable
private fun PositionsRow(state: TradeUiState, actions: TradeActions) {
    val ledger = state.ledger ?: return
    if (ledger.open.isEmpty() && ledger.pending.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) {
                actions.onOpenList(if (ledger.open.isEmpty()) TradeList.ORDERS else TradeList.POSITIONS)
            }
            .heightIn(min = Sizes.touchTarget)
            .padding(horizontal = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = ledger.openTrades(),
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
            rate = state.rate,
            canUseLeverage = state.canUseLeverage,
            usualRange = remember(state.series, state.mode) { state.usualRange() },
            levels = state.scaledLevels(state.ticket.direction),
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
            canTrade = state.canTrade,
            asksToClose = actions.asksToClose,
            onChange = actions.onChangeEdit,
            onSave = actions.onSaveEdit,
            onClosePosition = { actions.onClosePosition(state.edit.positionId, it) },
            onClose = actions.onCloseSheet,
            modifier = modifier,
        )
    } else if (state.orderEdit != null && price != null) {
        OrderEditSheet(
            edit = state.orderEdit,
            ledger = ledger,
            price = price,
            rate = state.rate,
            onChange = actions.onChangeOrderEdit,
            onSave = actions.onSaveOrderEdit,
            onDelete = { actions.onCancelOrders(listOf(state.orderEdit.orderId)) },
            onClose = actions.onCloseSheet,
            modifier = modifier,
        )
    } else if (state.list != null) {
        TradeListSheet(state.list, ledger, price, state.canTrade, actions, modifier)
    }
}
