package ch.privat.chartcraft.feature.simulator

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.PriceHistory
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.TradePlan
import ch.privat.chartcraft.ui.chart.CandleChart
import ch.privat.chartcraft.ui.chart.ChartData
import ch.privat.chartcraft.ui.chart.chartDescription
import ch.privat.chartcraft.ui.chart.rememberChartViewport
import ch.privat.chartcraft.ui.components.DirectionLabel
import ch.privat.chartcraft.ui.components.LabeledValue
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.PrimaryButton
import ch.privat.chartcraft.ui.components.ScreenWithButtons
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SignedValue
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private val ReviewChartHeight = 300.dp

@get:StringRes
internal val ExitReason.labelRes: Int
    get() = when (this) {
        ExitReason.STOP_LOSS -> R.string.exit_stop_loss
        ExitReason.TAKE_PROFIT -> R.string.exit_take_profit
        ExitReason.MANUAL -> R.string.exit_manual
        ExitReason.END_OF_DATA -> R.string.exit_end_of_data
    }

/** Trennt den Entscheid vom Ergebnis: Ein guter Plan kann verlieren, ein schlechter gewinnen. */
@Composable
internal fun ExerciseReview(review: SimulatorUiState.Review, actions: SimulatorActions) {
    var showSolution by rememberSaveable(review.scenarioId) { mutableStateOf(true) }
    var selected by rememberSaveable(review.scenarioId) { mutableIntStateOf(0) }
    ScreenWithButtons(
        title = exerciseName(review.name),
        content = {
            LabeledValue(stringResource(R.string.review_sum), Modifier.fillMaxWidth()) {
                SignedValue(review.sum, NumberFormat::resultInR, style = ChartCraftTheme.numbers.large)
            }
            if (review.isRepeat) Note(stringResource(R.string.review_repeat))
            ReviewChart(review, review.trades.getOrNull(selected), showSolution)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                FilterChip(
                    selected = showSolution,
                    onClick = { showSolution = true },
                    label = { Text(stringResource(R.string.review_solution)) },
                )
                FilterChip(
                    selected = !showSolution,
                    onClick = { showSolution = false },
                    label = { Text(stringResource(R.string.review_own_drawings)) },
                )
            }
            SectionTitle(stringResource(R.string.review_trades))
            if (review.trades.isEmpty()) Note(stringResource(R.string.review_no_trades))
            review.trades.forEachIndexed { index, trade ->
                TradeCard(trade, index + 1, isSelected = index == selected, onClick = { selected = index })
            }
            if (review.expired > 0) {
                Note(pluralStringResource(R.plurals.review_expired, review.expired, review.expired))
            }
            SectionTitle(review.solution.title)
            Text(review.solution.text, style = MaterialTheme.typography.bodyLarge)
            review.history?.let { HistoryNote(it) }
            review.cards.forEach { card ->
                TextButton(
                    onClick = { actions.onOpenCard(card.id) },
                    modifier = Modifier.heightIn(min = Sizes.touchTarget),
                ) {
                    Text(stringResource(R.string.review_card, card.title), Modifier.weight(1f, fill = false))
                    Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
                }
            }
        },
        buttons = {
            OutlinedButton(
                onClick = { actions.onRepeat(review.scenarioId) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.touchTarget),
            ) { Text(stringResource(R.string.review_repeat_action)) }
            PrimaryButton(stringResource(R.string.done), actions.onLeave)
        },
    )
}

/** Löst auf, welcher Abschnitt der Bitcoin-Geschichte es war. */
@Composable
private fun HistoryNote(history: PriceHistory) {
    Text(
        text = stringResource(
            R.string.review_history,
            history.period,
            NumberFormat.price(history.firstDollars),
            NumberFormat.price(history.lastDollars),
        ),
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Ein- und Ausstieg aller Trades, dazu SL und TP des gewählten. */
@Composable
private fun ReviewChart(review: SimulatorUiState.Review, selected: TradeReview?, showSolution: Boolean) {
    val data = remember(review, selected, showSolution) {
        val marks = review.trades.flatMapIndexed { index, trade ->
            val isLong = trade.direction == Direction.LONG
            listOf(
                Drawing.Mark("entry-$index", trade.entryAt, "${index + 1} rein", above = !isLong),
                Drawing.Mark("exit-$index", trade.exitAt, "${index + 1} raus", above = isLong),
            )
        }
        val lines = selected?.let { TradePlan(it.direction, it.stopLoss, it.takeProfit).lines() }.orEmpty()
        ChartData(
            candles = review.candles,
            drawings = (if (showSolution) review.solution.drawings else review.drawings) + marks,
            lines = lines,
        )
    }
    var viewport by rememberChartViewport(data.candles.size, key = review.scenarioId)
    CandleChart(
        data = data,
        viewport = viewport,
        onViewportChange = { viewport = it },
        description = chartDescription(data),
        modifier = Modifier
            .fillMaxWidth()
            .height(ReviewChartHeight),
    )
}

@Composable
private fun TradeCard(trade: TradeReview, number: Int, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        selected = isSelected,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Text(stringResource(R.string.trade_number, number), style = MaterialTheme.typography.titleMedium)
                DirectionLabel(trade.direction)
                SignedValue(trade.result, NumberFormat::resultInR)
            }
            Text(stringResource(trade.verdictRes), style = MaterialTheme.typography.titleMedium)
            LabeledValue(stringResource(R.string.trade_entry), Modifier.fillMaxWidth()) {
                NumberText(NumberFormat.price(trade.entryAt.price))
            }
            LabeledValue(stringResource(trade.exitReason.labelRes), Modifier.fillMaxWidth()) {
                NumberText(NumberFormat.price(trade.exitAt.price))
            }
            LabeledValue(stringResource(R.string.after_fees), Modifier.fillMaxWidth()) {
                SignedValue(trade.result - trade.fees, NumberFormat::resultInR)
            }
            if (trade.ambiguous) Note(stringResource(R.string.trade_ambiguous))
            CheckResult(
                ok = trade.riskRewardOk,
                text = stringResource(R.string.review_risk_reward, NumberFormat.riskReward(trade.riskReward)),
            )
            CheckResult(
                ok = trade.trendOk,
                text = stringResource(
                    when {
                        trade.trend == null -> R.string.review_trend_none
                        trade.trendOk -> R.string.review_trend_with
                        else -> R.string.review_trend_against
                    },
                ),
            )
            CheckItem.entries.forEach { CheckResult(ok = it.id in trade.checked, text = stringResource(it.textRes)) }
        }
    }
}

@get:StringRes
private val TradeReview.verdictRes: Int
    get() = when {
        result > 0 -> if (isClean) R.string.verdict_clean_win else R.string.verdict_gaps_win
        result < 0 -> if (isClean) R.string.verdict_clean_loss else R.string.verdict_gaps_loss
        else -> if (isClean) R.string.verdict_clean_even else R.string.verdict_gaps_even
    }

/** Das Symbol zeigt erfüllt oder nicht erfüllt, für die Vorlesefunktion steht es als Wort. */
@Composable
private fun CheckResult(ok: Boolean, text: String) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Icon(
            painter = painterResource(if (ok) R.drawable.ic_check else R.drawable.ic_close),
            contentDescription = stringResource(if (ok) R.string.check_met else R.string.check_not_met),
            tint = if (ok) ChartCraftTheme.trading.bullish else ChartCraftTheme.trading.bearish,
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
