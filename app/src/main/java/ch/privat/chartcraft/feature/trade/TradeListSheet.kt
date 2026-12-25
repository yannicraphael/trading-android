package ch.privat.chartcraft.feature.trade

import androidx.annotation.PluralsRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.TradeOrder
import ch.privat.chartcraft.data.user.resultAt
import ch.privat.chartcraft.data.user.scaledId
import ch.privat.chartcraft.data.user.scaledNumber
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.OrderStatus
import ch.privat.chartcraft.ui.components.DirectionLabel
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.RowDivider
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private val TabLine = 2.dp

/** Offene Positionen und wartende Aufträge unter dem Chart. Beides lässt sich hier ändern und beenden. */
@Composable
internal fun TradeListSheet(
    list: TradeList,
    ledger: Ledger,
    price: Double?,
    canTrade: Boolean,
    actions: TradeActions,
    modifier: Modifier = Modifier,
) = Sheet(
    modifier = modifier,
    header = {
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
            ListTab(R.plurals.trades_positions, ledger.running.size, list == TradeList.POSITIONS) {
                actions.onOpenList(TradeList.POSITIONS)
            }
            ListTab(R.plurals.trades_orders, ledger.pending.size, list == TradeList.ORDERS) {
                actions.onOpenList(TradeList.ORDERS)
            }
        }
    },
    onClose = actions.onCloseSheet,
    button = {
        if (list == TradeList.ORDERS && ledger.pending.size > 1) {
            DeleteButton(R.string.orders_cancel_all) { actions.onCancelOrders(ledger.pending.map { it.id }) }
        }
    },
) {
    Spacer(Modifier.height(Spacing.xs))
    when (list) {
        TradeList.POSITIONS -> {
            if (ledger.running.isEmpty()) Note(stringResource(R.string.none_now))
            ledger.running.forEachIndexed { index, position ->
                if (index > 0) RowDivider()
                PositionBlock(position, ledger, price, canTrade, actions)
            }
        }
        TradeList.ORDERS -> {
            if (ledger.pending.isEmpty()) Note(stringResource(R.string.none_now))
            ledger.pending.groupBy { it.scaledId ?: it.id }.values.forEach { OrderGroup(it, ledger, actions) }
        }
    }
}

@Composable
private fun ListTab(@PluralsRes labelRes: Int, count: Int, isSelected: Boolean, onSelect: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val line = colors.primary
    Row(
        modifier = Modifier
            .selectable(isSelected, role = Role.Tab, onClick = onSelect)
            .heightIn(min = Sizes.touchTarget)
            .drawBehind {
                if (!isSelected) return@drawBehind
                val height = TabLine.toPx()
                drawRect(line, Offset(0f, size.height - height), Size(size.width, height))
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LimitedFontScale {
            Text(
                text = pluralStringResource(labelRes, count, count),
                style = MaterialTheme.typography.titleSmall,
                color = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PositionBlock(
    position: Position,
    ledger: Ledger,
    price: Double?,
    canTrade: Boolean,
    actions: TradeActions,
) {
    val currency = ledger.currency
    var showsParts by rememberSaveable(position.id) { mutableStateOf(false) }
    TradeTitle(position, price?.let(position::resultAt), currency)
    ValueGrid(
        { Value(R.string.trade_entry) { Compact(NumberFormat.price(position.entry)) } },
        { Value(R.string.order_quantity) { Compact(NumberFormat.quantity(position.quantity)) } },
        { Value(R.string.order_margin) { Compact(NumberFormat.money(position.margin, currency)) } },
    )
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        onClick = { actions.onEditPosition(position.id) },
        enabled = canTrade,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Caption(stringResource(R.string.marks_both))
                MarkPrices(position.stopLoss, position.takeProfit, hasNames = false)
            }
            Icon(painterResource(R.drawable.ic_draw), stringResource(R.string.position_edit_action))
        }
    }
    if (showsParts) {
        PartShares(canTrade, hasAll = false) {
            showsParts = false
            actions.onClosePosition(position.id, it)
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            RowButton(R.string.position_part, Modifier.weight(1f), canTrade) { showsParts = true }
            CloseButton(actions.asksToClose, canTrade, Modifier.weight(1f)) { actions.onClosePosition(position.id, 1.0) }
        }
    }
}

/** Alle wartenden Aufträge einer Scaled Order oder ein einzelner. */
@Composable
private fun OrderGroup(orders: List<TradeOrder>, ledger: Ledger, actions: TradeActions) {
    val first = orders.first()
    val all = first.scaledId?.let { id ->
        ledger.orders.filter { it.scaledId == id && (it.status == OrderStatus.PENDING || it.status == OrderStatus.FILLED) }
    }
    // Einzeln geänderte Aufträge können eigene Marken haben, dann stehen sie bei jedem selbst.
    val isShared = orders.all { it.stopLoss == first.stopLoss && it.takeProfit == first.takeProfit }
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = Spacing.s),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LeverageLabel(first.direction, first.leverage)
            Text(
                text = if (all == null) "" else stringResource(R.string.scaled_open),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            if (all != null) {
                val filled = all.count { it.status == OrderStatus.FILLED }
                Caption(stringResource(R.string.scaled_filled, filled, all.size))
            }
        }
        orders.sortedBy { it.scaledNumber }.forEach { order ->
            RowDivider()
            OrderLine(order, showsMarks = !isShared, actions)
        }
        if (isShared) {
            Row(Modifier.padding(top = Spacing.s), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                MarkPrices(first.stopLoss, first.takeProfit)
                if (orders.size > 1 && (first.stopLoss != null || first.takeProfit != null)) {
                    Caption(stringResource(R.string.scaled_marks), Modifier.align(Alignment.CenterVertically))
                }
            }
        }
    }
}

@Composable
private fun OrderLine(order: TradeOrder, showsMarks: Boolean, actions: TradeActions) {
    Row(Modifier.padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Compact("${stringResource(order.type.labelRes)} ${NumberFormat.price(order.triggerPrice)}")
            val number = order.scaledNumber?.let { stringResource(R.string.scaled_number, it) }
            Caption(listOfNotNull(number, NumberFormat.bitcoin(order.quantity)).joinToString(" · "))
            if (showsMarks) MarkPrices(order.stopLoss, order.takeProfit)
        }
        IconButton(onClick = { actions.onEditOrder(order.id) }) {
            Icon(painterResource(R.drawable.ic_draw), stringResource(R.string.order_edit))
        }
        IconButton(onClick = { actions.onCancelOrders(listOf(order.id)) }) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.order_delete),
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
internal fun LeverageLabel(direction: Direction, leverage: Int) = Row(
    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
) {
    DirectionLabel(direction)
    Text(
        text = stringResource(R.string.leverage_value, leverage),
        style = ChartCraftTheme.numbers.compact,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Zum Beispiel «SL 79'956.00 · TP 87'374.00». Ohne [hasNames] nur die Kurse. */
@Composable
internal fun MarkPrices(stopLoss: Double?, takeProfit: Double?, hasNames: Boolean = true) {
    if (stopLoss == null && takeProfit == null) {
        Caption(stringResource(R.string.marks_none))
        return
    }
    val trading = ChartCraftTheme.trading
    val style = ChartCraftTheme.numbers.compact
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        // Fehlt eine der beiden Marken, wäre ohne Namen nicht klar, welche dasteht.
        val named = hasNames || stopLoss == null || takeProfit == null
        stopLoss?.let { NumberText((if (named) "SL " else "") + NumberFormat.price(it), style = style, color = trading.bearish) }
        if (stopLoss != null && takeProfit != null) Text("·", style = style)
        takeProfit?.let { NumberText((if (named) "TP " else "") + NumberFormat.price(it), style = style, color = trading.bullish) }
    }
}
