package ch.privat.chartcraft.feature.simulator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.TradePlan
import ch.privat.chartcraft.domain.clusterZones
import ch.privat.chartcraft.ui.chart.CandleChart
import ch.privat.chartcraft.ui.chart.ChartData
import ch.privat.chartcraft.ui.chart.ChartViewport
import ch.privat.chartcraft.ui.chart.PriceLine
import ch.privat.chartcraft.ui.chart.PriceLineKind
import ch.privat.chartcraft.ui.chart.ViewportSaver
import ch.privat.chartcraft.ui.chart.chartDescription
import ch.privat.chartcraft.ui.components.DirectionLabel
import ch.privat.chartcraft.ui.components.LabeledValue
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.PrimaryButton
import ch.privat.chartcraft.ui.components.SecondaryButton
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

/** So viele Kerzen zeigt der Chart zu Beginn und nach dem Zurücksetzen. */
private const val START_CANDLES = 60f

/** Der häufigste Knopf ist der grösste. */
private const val NEXT_CANDLE_WEIGHT = 1.6f

/** Ab dieser Breite steht der Chart im Querformat neben der Bedienung. */
private val SideBySideWidth = 560.dp

@Composable
internal fun RunningExercise(exercise: SimulatorUiState.Running, stake: Stake?, actions: SimulatorActions) {
    val total = exercise.visible.size
    var viewport by rememberSaveable(exercise.sessionId, saver = ViewportSaver) {
        mutableStateOf(ChartViewport.latest(total, START_CANDLES))
    }
    var snap by rememberSaveable { mutableStateOf(true) }
    var showTools by rememberSaveable { mutableStateOf(false) }
    var showIndicators by rememberSaveable { mutableStateOf(false) }
    var planning by rememberSaveable { mutableStateOf<Direction?>(null) }
    // Jede neue Kerze soll zu sehen sein, auch wenn man vorher zurückgeblättert hat.
    LaunchedEffect(total) { viewport = viewport.toLatest(total) }

    val tap: ((Anchor) -> Unit)? = if (exercise.sketch == null) null else { { actions.onTapChart(it, snap) } }
    val chart = remember(exercise) { exercise.chart() }
    val chartContent: @Composable (Modifier) -> Unit = { modifier ->
        CandleChart(
            data = chart,
            viewport = viewport,
            onViewportChange = { viewport = it },
            description = chartDescription(chart),
            modifier = modifier,
            onTap = tap,
        )
    }
    val tools: @Composable () -> Unit = {
        if (exercise.sketch != null) {
            SketchBar(exercise.sketch, snap, onToggleSnap = { snap = !snap }, actions)
        } else {
            ToolRow(
                canUndo = exercise.drawings.isNotEmpty(),
                hasIndicators = exercise.indicators.isNotEmpty(),
                onDraw = { showTools = true },
                onIndicators = { showIndicators = true },
                onUndo = actions.onUndo,
                onResetView = { viewport = ChartViewport.latest(total, START_CANDLES) },
            )
        }
    }

    // Beim Zeichnen bleibt der Platz dem Chart.
    val tradeButtons: @Composable () -> Unit = {
        if (exercise.sketch == null) TradeButtons(exercise.trade, onPlan = { planning = it }, actions)
    }

    Column(Modifier.fillMaxSize()) {
        ExerciseHeader(exercise, actions.onLeave)
        BoxWithConstraints(Modifier.weight(1f)) {
            if (maxWidth > maxHeight && maxWidth >= SideBySideWidth) {
                Row(Modifier.padding(horizontal = Spacing.l), horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
                    chartContent(
                        Modifier
                            .weight(1.5f)
                            .fillMaxHeight()
                            .padding(bottom = Spacing.s),
                    )
                    Column(Modifier.weight(1f)) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(Spacing.s),
                        ) {
                            TradeStatus(exercise)
                            tools()
                            tradeButtons()
                        }
                        NextButton(exercise.trade, actions)
                    }
                }
            } else {
                Column(
                    modifier = Modifier.padding(horizontal = Spacing.l),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    chartContent(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                    TradeStatus(exercise)
                    tools()
                    tradeButtons()
                    NextButton(exercise.trade, actions)
                }
            }
        }
    }

    if (showTools) {
        ToolSheet(
            onSelect = {
                showTools = false
                actions.onSelectTool(it)
            },
            onDismiss = { showTools = false },
        )
    }
    if (showIndicators) {
        IndicatorSheet(
            selected = exercise.indicators,
            onToggle = actions.onToggleIndicator,
            onDismiss = { showIndicators = false },
        )
    }
    planning?.let { direction ->
        TradeSheet(
            direction = direction,
            visible = exercise.visible,
            stake = stake?.takeUnless { exercise.isRepeat }?.let {
                TradeStake(it.balance, it.balance, it.riskShare, actions.onSelectRisk, isLive = false)
            },
            onOrder = { plan, checked ->
                planning = null
                actions.onOrder(plan, checked)
            },
            onDismiss = { planning = null },
        )
    }
}

/** Fertige Zeichnungen, angetippte Punkte, Cluster und die Marken des Trades. */
private fun SimulatorUiState.Running.chart(): ChartData {
    val points = sketch?.points.orEmpty().mapIndexed { index, at ->
        Drawing.Mark("point-$index", at, "${index + 1}", above = true)
    }
    val lines = when (trade) {
        is TradeState.Pending -> trade.plan.lines()
        is TradeState.Open -> trade.plan.lines() + PriceLine(PriceLineKind.ENTRY, trade.entry)
        TradeState.None, TradeState.Finished -> emptyList()
    }
    return ChartData(
        candles = visible,
        drawings = drawings + clusterZones(drawings, visible, "Cluster") + points,
        indicators = indicators,
        lines = lines,
    )
}

internal fun TradePlan.lines() =
    listOf(PriceLine(PriceLineKind.STOP_LOSS, stopLoss), PriceLine(PriceLineKind.TAKE_PROFIT, takeProfit))

@Composable
private fun ExerciseHeader(exercise: SimulatorUiState.Running, onLeave: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Spacing.xs, end = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onLeave) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.simulator_leave))
        }
        Text(
            text = exerciseName(exercise.name),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        NumberText(
            text = stringResource(R.string.candle_position, exercise.visible.size, exercise.total),
            contentDescription = stringResource(R.string.candle_position_spoken, exercise.visible.size, exercise.total),
        )
    }
}

/** Eine Zeile zum Auftrag, zum offenen Trade oder zu dem, was mit der letzten Kerze passiert ist. */
@Composable
private fun TradeStatus(exercise: SimulatorUiState.Running) {
    val modifier = Modifier
        .fillMaxWidth()
        .semantics { liveRegion = LiveRegionMode.Polite }
    when (val trade = exercise.trade) {
        is TradeState.Open -> FlowRow(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(Spacing.l),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            DirectionLabel(trade.plan.direction)
            LabeledValue(stringResource(R.string.trade_entry)) { NumberText(NumberFormat.price(trade.entry)) }
            LabeledValue(stringResource(R.string.trade_current)) {
                TradeResult(trade.currentR, trade.money)
            }
        }
        is TradeState.Pending -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            DirectionLabel(trade.plan.direction)
            Text(stringResource(R.string.trade_pending), style = MaterialTheme.typography.bodyMedium)
        }
        TradeState.None, TradeState.Finished -> when (val notice = exercise.notice) {
            is Notice.Closed -> Column(modifier) {
                LabeledValue(stringResource(notice.reason.labelRes)) {
                    TradeResult(notice.result, notice.money)
                }
                if (notice.ambiguous) {
                    Text(stringResource(R.string.trade_ambiguous), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Notice.Expired -> Text(
                text = stringResource(R.string.trade_expired),
                style = MaterialTheme.typography.bodyMedium,
                modifier = modifier,
            )
            null -> Unit
        }
    }
}

@Composable
private fun ToolRow(
    canUndo: Boolean,
    hasIndicators: Boolean,
    onDraw: () -> Unit,
    onIndicators: () -> Unit,
    onUndo: () -> Unit,
    onResetView: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        SecondaryButton(
            onClick = onDraw,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = Sizes.touchTarget),
        ) {
            Icon(painterResource(R.drawable.ic_draw), contentDescription = null)
            Spacer(Modifier.width(Spacing.s))
            Text(stringResource(R.string.draw))
        }
        IconButton(onClick = onIndicators) {
            Icon(
                painter = painterResource(R.drawable.ic_indicator),
                contentDescription = stringResource(R.string.indicators),
                // Welche Indikatoren an sind, steht auch als Text über dem Chart.
                tint = if (hasIndicators) MaterialTheme.colorScheme.primary else LocalContentColor.current,
            )
        }
        IconButton(onClick = onUndo, enabled = canUndo) {
            Icon(painterResource(R.drawable.ic_undo), contentDescription = stringResource(R.string.draw_undo))
        }
        IconButton(onClick = onResetView) {
            Icon(painterResource(R.drawable.ic_fit), contentDescription = stringResource(R.string.chart_reset))
        }
    }
}

/** Sagt, welcher Punkt als Nächstes anzutippen ist. */
@Composable
private fun SketchBar(sketch: Sketch, snap: Boolean, onToggleSnap: () -> Unit, actions: SimulatorActions) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(
                R.string.draw_next_point,
                stringResource(sketch.tool.labelRes),
                stringResource(sketch.tool.hints[sketch.points.size]),
            ),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = snap,
                onClick = onToggleSnap,
                label = { Text(stringResource(R.string.draw_snap)) },
                // Die Knöpfe rechts haben Vorrang, auch bei stark vergrösserter Schrift.
                modifier = Modifier.weight(1f, fill = false),
                leadingIcon = if (snap) {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null) }
                } else {
                    null
                },
            )
            IconButton(onClick = actions.onUndo, enabled = sketch.points.isNotEmpty()) {
                Icon(painterResource(R.drawable.ic_undo), contentDescription = stringResource(R.string.draw_undo_point))
            }
            TextButton(
                onClick = { actions.onSelectTool(null) },
                modifier = Modifier.heightIn(min = Sizes.touchTarget),
            ) { Text(stringResource(R.string.cancel)) }
        }
    }
}

@Composable
private fun TradeButtons(trade: TradeState, onPlan: (Direction) -> Unit, actions: SimulatorActions) {
    when (trade) {
        TradeState.None -> Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Direction.entries.forEach { direction ->
                SecondaryButton(
                    onClick = { onPlan(direction) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Sizes.touchTarget),
                ) { DirectionLabel(direction) }
            }
        }
        is TradeState.Open -> SecondaryButton(
            onClick = actions.onCloseTrade,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Sizes.touchTarget),
        ) { Text(stringResource(R.string.trade_close)) }
        is TradeState.Pending, TradeState.Finished -> Unit
    }
}

/** Bleibt immer an derselben Stelle, weil man ihn am häufigsten braucht. */
@Composable
private fun NextButton(trade: TradeState, actions: SimulatorActions) {
    val finished = trade == TradeState.Finished
    if (finished) {
        PrimaryButton(
            label = stringResource(R.string.show_review),
            onClick = actions.onShowReview,
            modifier = Modifier.padding(bottom = Spacing.s),
        )
        return
    }
    Row(Modifier.padding(bottom = Spacing.s), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        SecondaryButton(
            onClick = actions.onRevealMany,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = Sizes.primaryButton),
        ) { Text(stringResource(R.string.next_candles, CANDLES_AT_ONCE)) }
        PrimaryButton(
            label = stringResource(R.string.next_candle),
            onClick = actions.onReveal,
            modifier = Modifier.weight(NEXT_CANDLE_WEIGHT),
        )
    }
}
