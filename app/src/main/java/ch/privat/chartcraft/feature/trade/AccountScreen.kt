package ch.privat.chartcraft.feature.trade

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.AppSettings
import ch.privat.chartcraft.data.user.JournalEntry
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.TradeOrder
import ch.privat.chartcraft.data.user.isExercise
import ch.privat.chartcraft.data.user.isPart
import ch.privat.chartcraft.data.user.result
import ch.privat.chartcraft.data.user.resultAt
import ch.privat.chartcraft.data.user.tradeId
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.DateFormat
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.feature.simulator.labelRes
import ch.privat.chartcraft.ui.components.DirectionLabel
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.components.MoneyChange
import ch.privat.chartcraft.ui.components.MoreMenu
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.RowDivider
import ch.privat.chartcraft.ui.components.ScreenHeader
import ch.privat.chartcraft.ui.components.SecondaryButton
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.components.TextTabs
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.delay

/** Welche Anteile einer Position in Prozent sich einzeln schliessen lassen. */
private val PART_SHARES = listOf(25, 50, 75)

private val DEPOSITS = listOf(1_000.0, 5_000.0, 10_000.0)
private val SkeletonHeight = 160.dp

/** So lange wartet «Wirklich schliessen?» auf den zweiten Tipp. */
private const val ASK_MILLIS = 5_000L

private val SidePadding = Modifier.padding(horizontal = Spacing.l)

/** Alles, was das Konto auslösen kann. */
class AccountActions(
    val onSelectKind: (AccountKind) -> Unit,
    val onEdit: (positionId: String) -> Unit,
    /** Schliesst den Anteil der Position, 1 ist alles. */
    val onClose: (positionId: String, share: Double) -> Unit,
    val onCancelOrder: (orderId: String) -> Unit,
    val onRestoreOrder: () -> Unit,
    val onOpenJournal: (positionId: String) -> Unit,
    val onDeposit: (Double) -> Unit,
    val onRestart: () -> Unit,
    val onDismissNotice: () -> Unit,
    val onRetryPrice: () -> Unit,
    val onRetryLedgers: () -> Unit,
    val onBack: () -> Unit,
    /** Ohne Rückfrage schliesst schon der erste Tipp. */
    val asksToClose: Boolean = true,
)

@Composable
fun AccountRoot(
    settings: AppSettings,
    onBack: () -> Unit,
    onOpenChart: () -> Unit,
    onOpenJournal: (positionId: String) -> Unit,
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
    AccountScreen(
        state = state,
        actions = AccountActions(
            onSelectKind = viewModel::selectMode,
            onEdit = {
                viewModel.editPosition(state.mode, it)
                onOpenChart()
            },
            onClose = { id, share -> viewModel.closePosition(state.mode, id, share) },
            onCancelOrder = { viewModel.cancelOrder(state.mode, it) },
            onRestoreOrder = viewModel::restoreOrder,
            onOpenJournal = onOpenJournal,
            onDeposit = { viewModel.deposit(state.mode, it) },
            onRestart = { viewModel.restart(state.mode) },
            onDismissNotice = viewModel::dismissNotice,
            onRetryPrice = viewModel::retry,
            onRetryLedgers = viewModel::loadLedgers,
            onBack = onBack,
            asksToClose = options.asksToClose,
        ),
    )
}

/** Dieselbe Art wie im Chart: Wer hier Replay wählt, sieht auch dort das Replay. */
@Composable
fun AccountScreen(state: TradeUiState, actions: AccountActions) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.account), onBack = actions.onBack) {
            ModeTabs(state.mode, actions.onSelectKind)
        }
        state.notice?.let { NoticeRow(it, actions.onDismissNotice, actions.onOpenJournal, actions.onRestoreOrder) }
        if (state.mode == AccountKind.LIVE) {
            state.live.problem?.let { ProblemRow(stringResource(it.textRes), actions.onRetryPrice) }
        }
        StateContainer(
            state = state.ledgers,
            onRetry = actions.onRetryLedgers,
            skeleton = {
                SkeletonBlock(
                    Modifier
                        .padding(Spacing.l)
                        .fillMaxWidth()
                        .height(SkeletonHeight),
                )
            },
        ) { ledgers -> LedgerList(ledgers.getValue(state.mode), state, actions) }
    }
}

@Composable
private fun LedgerList(ledger: Ledger, state: TradeUiState, actions: AccountActions) {
    val price = state.price
    val history = remember(ledger) { ledger.closed.asReversed() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.xl)) {
        item(key = "balance") { Balance(ledger, price, actions) }
        section("positions", R.string.positions_open, isEmpty = ledger.open.isEmpty())
        items(ledger.open, key = { it.id }) {
            PositionRow(it, ledger, price, state.canTrade, actions)
        }
        section("orders", R.string.orders_pending, isEmpty = ledger.pending.isEmpty())
        items(ledger.pending, key = { it.id }) {
            OrderRow(it, ledger.currency, onCancel = { actions.onCancelOrder(it.id) })
        }
        ledger.stats?.let {
            item(key = "stats") { AccountStats(it, ledger.currency, SidePadding.padding(top = Spacing.xl)) }
        }
        ledger.riskStats?.let {
            item(key = "risk") { RiskStats(it, SidePadding.padding(top = Spacing.xl)) }
        }
        if (ledger.setups.isNotEmpty() || ledger.mistakes.isNotEmpty()) {
            item(key = "journal") { JournalStats(ledger, SidePadding.padding(top = Spacing.xl)) }
        }
        if (history.isNotEmpty()) section("history", R.string.positions_closed, isEmpty = false)
        items(history, key = { it.id }) {
            HistoryRow(it, ledger, state.hidesDate(it), onOpen = { actions.onOpenJournal(it.tradeId) })
        }
        item(key = "note") { Note(stringResource(R.string.account_note), SidePadding.padding(top = Spacing.xl)) }
    }
}

private fun LazyListScope.section(key: String, titleRes: Int, isEmpty: Boolean) = item(key = key) {
    Column(SidePadding.padding(top = Spacing.xl, bottom = Spacing.s)) {
        SectionTitle(stringResource(titleRes))
        if (isEmpty) Note(stringResource(R.string.none_now))
    }
}

@Composable
private fun Balance(ledger: Ledger, price: Double?, actions: AccountActions) {
    var showDeposit by rememberSaveable { mutableStateOf(false) }
    var showRestart by rememberSaveable { mutableStateOf(false) }
    val currency = ledger.currency
    val equity = ledger.equity(price)
    val bound = ledger.usedMargin + ledger.reserved
    Column(SidePadding.padding(top = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Row {
            Column(Modifier.weight(1f)) {
                NumberText(NumberFormat.money(equity, currency), style = ChartCraftTheme.numbers.large)
                MoneyChange(equity - ledger.capital, currency)
            }
            // Zurücksetzen braucht man selten, darum steht es nicht neben dem Aufladen.
            MoreMenu(stringResource(R.string.restart_open)) { showRestart = true }
        }
        ValueGrid(
            { Value(R.string.account_capital) { Compact(NumberFormat.money(ledger.capital, currency)) } },
            { Value(R.string.account_margin) { Compact(NumberFormat.money(bound, currency)) } },
            { Value(R.string.account_available) { Compact(NumberFormat.money(ledger.available, currency)) } },
        )
        RowButton(R.string.deposit, Modifier.fillMaxWidth()) { showDeposit = true }
    }
    if (showDeposit) {
        DepositDialog(
            currency = currency,
            onDeposit = {
                showDeposit = false
                actions.onDeposit(it)
            },
            onDismiss = { showDeposit = false },
        )
    }
    if (showRestart) {
        RestartDialog(
            startBalance = NumberFormat.money(ledger.account.startBalance, currency),
            onRestart = {
                showRestart = false
                actions.onRestart()
            },
            onDismiss = { showRestart = false },
        )
    }
}

@Composable
private fun RowButton(labelRes: Int, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    SecondaryButton(onClick, modifier, enabled) {
        LimitedFontScale { Text(stringResource(labelRes), maxLines = 1) }
    }

@Composable
private fun DepositDialog(currency: Currency, onDeposit: (Double) -> Unit, onDismiss: () -> Unit) {
    var amount by rememberSaveable { mutableStateOf(DEPOSITS.last()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.deposit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text(stringResource(R.string.deposit_text, currency.name))
                TextTabs(DEPOSITS, amount, { amount = it }, { NumberFormat.price(it) }, equalWidth = true)
            }
        },
        confirmButton = { TextButton(onClick = { onDeposit(amount) }) { Text(stringResource(R.string.deposit)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun RestartDialog(startBalance: String, onRestart: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.restart_title)) },
        text = { Text(stringResource(R.string.restart_text, startBalance)) },
        confirmButton = { TextButton(onClick = onRestart) { Text(stringResource(R.string.restart)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Richtung, Grösse und Hebel links, das Ergebnis rechts. */
@Composable
internal fun TradeTitle(position: Position, result: Double?, currency: Currency) {
    // Bei grosser Schrift rückt der Betrag auf eine eigene Zeile.
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            DirectionLabel(position.direction)
            Text(
                text = stringResource(R.string.leverage_value, position.leverage),
                style = ChartCraftTheme.numbers.compact,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        MoneyChange(result, currency)
    }
}

@Composable
private fun PositionRow(
    position: Position,
    ledger: Ledger,
    price: Double?,
    canTrade: Boolean,
    actions: AccountActions,
) {
    val currency = ledger.currency
    RowDivider()
    Column(
        SidePadding.padding(vertical = Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        TradeTitle(position, price?.let(position::resultAt), currency)
        val liquidation = position.liquidationPrice.takeIf { position.leverage > 1 }
        ValueGrid(
            { Value(R.string.trade_entry) { Compact(NumberFormat.price(position.entry)) } },
            { Value(R.string.stop_loss) { Compact(NumberFormat.price(position.stopLoss)) } },
            { Value(R.string.take_profit) { Compact(NumberFormat.price(position.takeProfit)) } },
            { Value(R.string.order_quantity) { Compact(NumberFormat.bitcoin(position.quantity)) } },
            { Value(R.string.order_margin) { Compact(NumberFormat.money(position.margin, currency)) } },
            { Value(R.string.order_liquidation) { Compact(NumberFormat.price(liquidation)) } },
        )
        JournalRow(ledger.journal[position.id], onOpen = { actions.onOpenJournal(position.id) })
        // Der erste Tipp fragt nach, der zweite schliesst. Nach kurzer Zeit gilt wieder der Anfang.
        var isAsking by remember { mutableStateOf(false) }
        LaunchedEffect(isAsking) {
            delay(ASK_MILLIS)
            isAsking = false
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
            RowButton(R.string.position_edit_action, Modifier.weight(1f), canTrade) { actions.onEdit(position.id) }
            val closeLabel = if (isAsking) R.string.position_close_ask else R.string.position_close
            RowButton(closeLabel, Modifier.weight(1f), canTrade) {
                if (isAsking || !actions.asksToClose) actions.onClose(position.id, 1.0)
                isAsking = actions.asksToClose && !isAsking
            }
        }
        PartButtons(position, canTrade, actions)
    }
}

/** Der Anteil steht erst nach einem Tipp da. Erst der zweite Tipp schliesst. */
@Composable
private fun PartButtons(position: Position, canTrade: Boolean, actions: AccountActions) {
    var isOpen by rememberSaveable(position.id) { mutableStateOf(false) }
    if (!isOpen) {
        TextButton(onClick = { isOpen = true }, enabled = canTrade, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.position_part))
        }
        return
    }
    Note(stringResource(R.string.position_part_ask))
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        PART_SHARES.forEach { percent ->
            SecondaryButton(
                onClick = {
                    isOpen = false
                    actions.onClose(position.id, percent / 100.0)
                },
                modifier = Modifier.weight(1f),
                enabled = canTrade,
            ) { LimitedFontScale { Text("$percent %", maxLines = 1) } }
        }
    }
}

@Composable
private fun OrderRow(order: TradeOrder, currency: Currency, onCancel: () -> Unit) {
    RowDivider()
    Row(SidePadding.padding(vertical = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                DirectionLabel(order.direction)
                Compact("${stringResource(order.type.labelRes)} ${NumberFormat.price(order.triggerPrice)}")
            }
            Compact(
                listOf(
                    NumberFormat.bitcoin(order.quantity),
                    stringResource(R.string.leverage_value, order.leverage),
                    NumberFormat.money(order.reserved, currency),
                ).joinToString(" · "),
            )
        }
        TextButton(onClick = onCancel, Modifier.heightIn(min = Sizes.touchTarget)) {
            Text(stringResource(R.string.order_cancel))
        }
    }
}

/** Führt zum Journal. Ohne Eintrag steht da, was sich dort tun lässt. */
@Composable
private fun JournalRow(entry: JournalEntry?, onOpen: () -> Unit) = Row(
    modifier = Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = onOpen)
        .heightIn(min = Sizes.touchTarget),
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        text = entry.summary() ?: stringResource(R.string.journal_add),
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
    )
    Chevron()
}

@Composable
private fun Chevron() = Icon(
    painterResource(R.drawable.ic_chevron_right),
    contentDescription = null,
    tint = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun HistoryRow(position: Position, ledger: Ledger, hideDate: Boolean, onOpen: () -> Unit) {
    RowDivider()
    Row(
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onOpen)
            .then(SidePadding)
            .padding(vertical = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            TradeTitle(position, position.result, ledger.currency)
            ExitLine(position, hideDate)
            ledger.journal[position.tradeId].summary()?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Chevron()
    }
}

/** Wie und wann die Position endete. Leer, solange sie offen ist. */
@Composable
internal fun ExitLine(position: Position, hideDate: Boolean) {
    val parts = listOfNotNull(
        if (position.isExercise) stringResource(R.string.history_exercise) else null,
        if (position.isPart) stringResource(R.string.history_part) else null,
        position.exitReason?.let { stringResource(it.labelRes) },
        position.closedAt?.takeUnless { hideDate }?.let {
            DateFormat.minute(it, if (position.replayId == null) ZoneId.systemDefault() else ZoneOffset.UTC)
        },
    )
    if (parts.isEmpty()) return
    Text(
        text = parts.joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
