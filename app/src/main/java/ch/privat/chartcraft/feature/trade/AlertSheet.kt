package ch.privat.chartcraft.feature.trade

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import ch.privat.chartcraft.R
import ch.privat.chartcraft.alert.NotificationAccess
import ch.privat.chartcraft.alert.rememberNotificationAccess
import ch.privat.chartcraft.data.user.PriceAlert
import ch.privat.chartcraft.domain.DateFormat
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.ui.components.BottomSheet
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.PriceField
import ch.privat.chartcraft.ui.components.PrimaryButton
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.TonalButton
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing
import kotlin.math.roundToInt

private const val STEP = 100

/** Nächster runder Kurs, in Schritten von 100 Dollar. */
internal fun steppedPrice(price: Double, step: Int): Double =
    ((price / STEP).roundToInt() + step).coerceAtLeast(1) * STEP.toDouble()

@Composable
internal fun AlertSheet(state: TradeUiState, actions: TradeActions, onDismiss: () -> Unit) = BottomSheet(onDismiss) {
    AlertList(state.alerts, state.live.price?.price, rememberNotificationAccess(), actions)
}

@Composable
internal fun AlertList(alerts: List<PriceAlert>, current: Double?, access: NotificationAccess, actions: TradeActions) {
    var text by rememberSaveable { mutableStateOf("") }
    var changed by rememberSaveable { mutableStateOf<String?>(null) }
    val price = NumberFormat.parsePrice(text)?.takeIf { it > 0 }
    val (waiting, fired) = alerts.partition { it.firedAt == null }
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(bottom = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        val sides = Modifier.padding(horizontal = Spacing.l)
        SectionTitle(stringResource(R.string.alerts), sides)
        PriceField(
            label = stringResource(R.string.alert_price),
            value = text,
            onValueChange = { text = it },
            onStep = { step -> (price ?: current)?.let { text = NumberFormat.price(steppedPrice(it, step)) } },
            error = if (text.isNotEmpty() && price == null) stringResource(R.string.alert_price_error) else null,
            modifier = sides,
            imeAction = ImeAction.Done,
        )
        PrimaryButton(
            label = stringResource(if (changed == null) R.string.alert_add else R.string.alert_change),
            onClick = {
                if (price != null) {
                    actions.onSaveAlert(changed, price)
                    access.ask()
                    text = ""
                    changed = null
                }
            },
            modifier = sides,
            enabled = price != null && current != null,
        )
        if (alerts.any() && !access.isAllowed) {
            Note(stringResource(R.string.alerts_blocked), sides)
            TonalButton(stringResource(R.string.alerts_allow), access.openSettings, sides)
        }
        val onSelect = { alert: PriceAlert ->
            changed = alert.id
            text = NumberFormat.price(alert.price)
        }
        val onRemove = { alert: PriceAlert ->
            if (changed == alert.id) changed = null
            actions.onRemoveAlert(alert.id)
        }
        waiting.forEach { AlertRow(it, current, onSelect, onRemove) }
        if (fired.isNotEmpty()) SectionTitle(stringResource(R.string.alerts_fired), sides)
        fired.sortedByDescending { it.firedAt }.forEach { AlertRow(it, current, onSelect, onRemove) }
        Note(stringResource(R.string.alerts_note), sides)
    }
}

/** Ein Tipp auf die Zeile holt den Kurs ins Feld, dort lässt er sich ändern. */
@Composable
private fun AlertRow(
    alert: PriceAlert,
    current: Double?,
    onSelect: (PriceAlert) -> Unit,
    onRemove: (PriceAlert) -> Unit,
) = Row(Modifier.padding(end = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
    Row(
        modifier = Modifier
            .weight(1f)
            .clickable(
                onClickLabel = stringResource(R.string.alert_change),
                role = Role.Button,
                onClick = { onSelect(alert) },
            )
            .heightIn(min = Sizes.row)
            .padding(start = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(if (alert.above) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column {
            val price = NumberFormat.price(alert.price)
            Text(
                text = stringResource(if (alert.above) R.string.alert_rises else R.string.alert_falls, price),
                style = ChartCraftTheme.numbers.medium,
            )
            val at = alert.firedAt
            when {
                at != null -> Note(stringResource(R.string.alert_fired_at, DateFormat.minute(at)))
                current != null -> {
                    val distance = NumberFormat.signedPercent(alert.price / current - 1)
                    Note(stringResource(R.string.alert_distance, distance))
                }
            }
        }
    }
    BarButton(R.drawable.ic_delete, R.string.alert_remove) { onRemove(alert) }
}
