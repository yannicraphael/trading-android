package ch.privat.chartcraft.feature.trade

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.components.MoneyChange
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.PrimaryButton
import ch.privat.chartcraft.ui.components.SecondaryButton
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Spacing

/** Neue Werte für einen wartenden Auftrag. Kurs, Stop-Loss und Take-Profit lassen sich auch im Chart ziehen. */
@Composable
internal fun OrderEditSheet(
    edit: OrderEdit,
    ledger: Ledger,
    price: Double,
    rate: Double,
    onChange: (OrderEdit) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val order = ledger.pending.find { it.id == edit.orderId } ?: return
    val check = edit.check(order, ledger, price, rate)
    Sheet(
        modifier = modifier,
        header = {
            Text(
                text = stringResource(R.string.order_edit),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(end = Spacing.m),
            )
            LeverageLabel(order.direction, order.leverage)
        },
        onClose = onClose,
        button = {
            PrimaryButton(stringResource(R.string.order_edit_save), onSave, enabled = check.request != null)
            DeleteButton(R.string.order_delete, onDelete)
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.Bottom) {
            val each = Modifier.weight(1f)
            MarkField(order.type.labelRes, edit.trigger, { onChange(edit.copy(trigger = it)) }, check.entryError, each)
            MarkField(R.string.quantity_field, edit.quantity, { onChange(edit.copy(quantity = it)) }, check.quantityError, each)
        }
        listOfNotNull(check.entryError, check.quantityError).forEach { FieldError(it) }
        Marks(
            stopLoss = edit.stopLoss,
            takeProfit = edit.takeProfit,
            stopError = check.stopError,
            targetError = check.targetError,
            onChange = { stop, target -> onChange(edit.copy(stopLoss = stop, takeProfit = target)) },
        )
        Note(stringResource(R.string.order_edit_hint))
        ValueGrid(
            { Value(R.string.order_margin) { Compact(NumberFormat.money(check.margin, ledger.currency)) } },
            {
                Value(if (edit.stopLoss.isBlank()) R.string.order_loss_max else R.string.stake_loss) {
                    MoneyChange(check.loss, ledger.currency, style = ChartCraftTheme.numbers.compact)
                }
            },
            { Value(R.string.risk_reward) { Compact(NumberFormat.riskReward(check.riskReward)) } },
        )
    }
}

/** Löscht etwas, das sich danach noch zurückholen lässt. Darum ohne Rückfrage. */
@Composable
internal fun DeleteButton(@StringRes labelRes: Int, onClick: () -> Unit) =
    SecondaryButton(onClick, Modifier.fillMaxWidth()) {
        LimitedFontScale { Text(stringResource(labelRes), color = MaterialTheme.colorScheme.error, maxLines = 1) }
    }
