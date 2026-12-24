package ch.privat.chartcraft.feature.simulator

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.TradePlan
import ch.privat.chartcraft.domain.suggestPlan
import ch.privat.chartcraft.ui.components.ChecklistItem
import ch.privat.chartcraft.ui.components.DirectionLabel
import ch.privat.chartcraft.ui.components.LabeledValue
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.PriceField
import ch.privat.chartcraft.ui.components.PrimaryButton
import ch.privat.chartcraft.ui.components.RuleChecklist
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SignedValue
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

@get:StringRes
internal val CheckItem.textRes: Int
    get() = when (this) {
        CheckItem.TREND -> R.string.check_trend
        CheckItem.SUPPORT_RESISTANCE -> R.string.check_support_resistance
        CheckItem.VOLUME -> R.string.check_volume
        CheckItem.FIBONACCI -> R.string.check_fibonacci
        CheckItem.COUNTER_SCENARIO -> R.string.check_counter_scenario
    }

/** Vorgeschlagen sind SL und TP, darum genügt im einfachsten Fall ein Tipp. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TradeSheet(
    direction: Direction,
    visible: List<Candle>,
    onOrder: (TradePlan, Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val suggestion = remember(direction, visible) { suggestPlan(direction, visible) }
    var stopText by rememberSaveable { mutableStateOf(NumberFormat.price(suggestion.stopLoss)) }
    var targetText by rememberSaveable { mutableStateOf(NumberFormat.price(suggestion.takeProfit)) }
    var checked by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val draft = TradeDraft(direction, visible.last().close, stopText, targetText)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                SectionTitle(stringResource(R.string.trade_plan))
                DirectionLabel(direction)
            }
            LabeledValue(stringResource(R.string.last_close), Modifier.fillMaxWidth()) {
                NumberText(NumberFormat.price(draft.close))
            }
            PriceField(
                label = stringResource(R.string.stop_loss),
                value = stopText,
                onValueChange = { stopText = it },
                onStep = { stopText = stepPrice(stopText, it) },
                error = draft.stopError?.let { stringResource(it) },
            )
            PriceField(
                label = stringResource(R.string.take_profit),
                value = targetText,
                onValueChange = { targetText = it },
                onStep = { targetText = stepPrice(targetText, it) },
                error = draft.targetError?.let { stringResource(it) },
                imeAction = ImeAction.Done,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
                LabeledValue(stringResource(R.string.trade_risk)) {
                    SignedValue(draft.risk, NumberFormat::signedPercent)
                }
                LabeledValue(stringResource(R.string.trade_chance)) {
                    SignedValue(draft.chance, NumberFormat::signedPercent)
                }
                LabeledValue(stringResource(R.string.risk_reward)) {
                    NumberText(NumberFormat.riskReward(draft.riskReward))
                }
            }
            LabeledValue(stringResource(R.string.card_checklist), Modifier.fillMaxWidth()) {
                NumberText(
                    text = stringResource(R.string.checklist_count, checked.size, CheckItem.entries.size),
                    contentDescription = stringResource(
                        R.string.checklist_count_spoken,
                        checked.size,
                        CheckItem.entries.size,
                    ),
                )
            }
            RuleChecklist(
                items = CheckItem.entries.map { ChecklistItem(it.id, stringResource(it.textRes), it.id in checked) },
                onToggle = { checked = if (it in checked) checked - it else checked + it },
            )
            Text(
                text = stringResource(R.string.trade_execution),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s)) {
            PrimaryButton(
                label = stringResource(
                    if (direction == Direction.LONG) R.string.trade_open_long else R.string.trade_open_short,
                ),
                onClick = { draft.plan?.let { onOrder(it, checked.toSet()) } },
                enabled = draft.plan != null,
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.touchTarget),
            ) { Text(stringResource(R.string.cancel)) }
        }
    }
}
