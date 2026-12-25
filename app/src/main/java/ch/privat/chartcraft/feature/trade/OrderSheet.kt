package ch.privat.chartcraft.feature.trade

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.data.user.breakEven
import ch.privat.chartcraft.data.user.resultAt
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.HIGH_LEVERAGE
import ch.privat.chartcraft.domain.LEVERAGES
import ch.privat.chartcraft.domain.MARGIN_SHARES
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.OrderType
import ch.privat.chartcraft.domain.RISK_SHARES
import ch.privat.chartcraft.domain.hasFunding
import ch.privat.chartcraft.ui.components.DirectionButton
import ch.privat.chartcraft.ui.components.DirectionLabel
import ch.privat.chartcraft.ui.components.LARGE_FONT
import ch.privat.chartcraft.ui.components.LabeledValue
import ch.privat.chartcraft.ui.components.MoneyChange
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.PrimaryButton
import ch.privat.chartcraft.ui.components.SecondaryButton
import ch.privat.chartcraft.ui.components.TextTabs
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Spacing
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@get:StringRes
internal val OrderType.labelRes: Int
    get() = when (this) {
        OrderType.MARKET -> R.string.order_market
        OrderType.LIMIT -> R.string.order_limit
        OrderType.STOP -> R.string.order_stop
    }

@get:StringRes
internal val Direction.labelRes: Int
    get() = if (this == Direction.LONG) R.string.direction_long else R.string.direction_short

private val SheetCorner = 20.dp
private val GripWidth = 32.dp
private val GripHeight = 4.dp

/** Weiter hinuntergezogen als dieser Anteil seiner Höhe schliesst das Blatt. */
private const val CLOSE_SHARE = 0.4f

/** Auftragsblatt unter dem Chart. Der Chart bleibt sichtbar, damit sich die Marken dort ziehen lassen. */
@Composable
internal fun OrderSheet(
    ticket: Ticket,
    ledger: Ledger,
    price: Double,
    rate: Double,
    canUseLeverage: Boolean,
    usualRange: UsualRange?,
    levels: List<ScaledLevel>,
    onChange: (Ticket) -> Unit,
    onOpenChapter: (chapterId: String) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val check = ticket.check(ledger, price, rate)
    Sheet(
        modifier = modifier,
        header = {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DirectionLabel(ticket.direction, style = MaterialTheme.typography.titleMedium)
                NumberText(
                    text = stringResource(R.string.leverage_value, ticket.leverage),
                    style = ChartCraftTheme.numbers.medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ReadButton(R.string.order_types, ORDER_CHAPTER, onOpenChapter)
        },
        onClose = onClose,
        button = {
            val direction = stringResource(ticket.direction.labelRes)
            DirectionButton(
                direction = ticket.direction,
                onClick = onSubmit,
                enabled = check.requests.isNotEmpty(),
                label = when {
                    ticket.scaled != null -> stringResource(R.string.scaled_submit, direction, check.legs.size)
                    ticket.type == OrderType.MARKET -> stringResource(R.string.order_submit_market, direction)
                    else -> stringResource(R.string.order_submit_waiting, direction, stringResource(ticket.type.labelRes))
                },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        val scaled = ticket.scaled
        // null steht für die Scaled Order. Sie ist keine eigene Auftragsart, sondern besteht aus Limits.
        Segments(
            options = OrderType.entries + null,
            selected = if (scaled == null) ticket.type else null,
            onSelect = {
                if (it != null) onChange(ticket.withType(it, price)) else if (scaled == null) onChange(ticket.withScaled(price, levels))
            },
            label = { stringResource(it?.labelRes ?: R.string.order_scaled) },
        )
        if (scaled != null) {
            ScaledFields(ticket.direction, scaled, check, price) { onChange(ticket.copy(scaled = it)) }
        } else if (ticket.type != OrderType.MARKET) {
            MarkField(R.string.order_trigger, ticket.trigger, { onChange(ticket.copy(trigger = it)) }, check.entryError)
            check.entryError?.let { FieldError(it) }
        }
        Marks(
            stopLoss = ticket.stopLoss,
            takeProfit = ticket.takeProfit,
            stopError = check.stopError,
            targetError = check.targetError,
            onChange = { stop, target -> onChange(ticket.copy(stopLoss = stop, takeProfit = target)) },
            gain = {
                if (scaled == null) check.gain?.let { MoneyChange(it, ledger.currency, style = ChartCraftTheme.numbers.small) }
            },
            isShared = scaled != null,
        )
        check.fittingLeverage?.let { leverage ->
            SecondaryButton(onClick = { onChange(ticket.copy(leverage = leverage)) }) {
                Text(stringResource(R.string.leverage_lower, leverage))
            }
        }
        if (!check.hasStop) Warning(R.string.order_no_stop)
        check.stopDistance?.let { distance -> usualRange?.let { StopDistance(distance / it.value, it) } }
        val read = @Composable { ReadButton(R.string.stop_loss, STOP_CHAPTER, onOpenChapter) }
        if (check.hasStop) {
            Shares(R.string.order_risk, RISK_SHARES, ticket.riskShare, read) { onChange(ticket.copy(riskShare = it)) }
        } else {
            Shares(R.string.order_stake, MARGIN_SHARES, ticket.marginShare, read) {
                onChange(ticket.copy(marginShare = it))
            }
        }
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Caption(stringResource(R.string.order_leverage), Modifier.padding(end = Spacing.m))
                val limit = check.maxLeverage?.takeIf { canUseLeverage }
                Caption(
                    text = limit?.let { stringResource(R.string.leverage_limit, it) }.orEmpty(),
                    modifier = Modifier.weight(1f),
                    align = TextAlign.End,
                )
                ReadButton(R.string.order_leverage, LEVERAGE_CHAPTER, onOpenChapter)
            }
            Segments(
                options = LEVERAGES,
                selected = ticket.leverage,
                onSelect = { onChange(ticket.copy(leverage = it)) },
                label = { "$it" },
                isEnabled = { it == 1 || canUseLeverage },
            )
        }
        when {
            !canUseLeverage -> Note(stringResource(R.string.leverage_needs_key))
            ticket.leverage >= HIGH_LEVERAGE -> Warning(R.string.leverage_high)
        }
        if (scaled == null) Summary(ticket, check, ledger.currency) else ScaledSummary(check, ledger.currency)
        if (check.isCapped) Note(stringResource(R.string.order_capped))
    }
}

/** Vergleicht den Abstand des Stop-Loss mit der üblichen Spanne einer Kerze, der ATR. */
@Composable
private fun StopDistance(ratio: Double, range: UsualRange) {
    val price = NumberFormat.price(range.value)
    if (ratio < 1) {
        Warning(stringResource(R.string.stop_too_close, range.interval, price))
    } else {
        Note(stringResource(R.string.stop_distance, NumberFormat.multiple(ratio), range.interval, price))
    }
}

/** Öffnet das passende Kapitel. Ein kleines Buch genügt, damit die Werte darunter Platz haben. */
@Composable
private fun ReadButton(@StringRes labelRes: Int, chapterId: String, onOpen: (String) -> Unit) {
    IconButton(onClick = { onOpen(chapterId) }) {
        Icon(
            painter = painterResource(R.drawable.ic_tab_book),
            contentDescription = stringResource(R.string.read_about, stringResource(labelRes)),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Neue Marken für eine offene Position, darunter schliesst man sie. */
@Composable
internal fun EditSheet(
    edit: PositionEdit,
    ledger: Ledger,
    price: Double?,
    canTrade: Boolean,
    asksToClose: Boolean,
    onChange: (PositionEdit) -> Unit,
    onSave: () -> Unit,
    onClosePosition: (share: Double) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val position = ledger.running.find { it.id == edit.positionId }
    fun error(text: String, isStop: Boolean): Int? {
        if (text.isBlank() || position == null) return null
        val value = NumberFormat.parsePrice(text) ?: return R.string.price_error
        return markError(position.direction, value, price, position.liquidationPrice, isStop)
    }
    val stopError = error(edit.stopLoss, isStop = true)
    val targetError = error(edit.takeProfit, isStop = false)
    var showsParts by rememberSaveable(edit.positionId) { mutableStateOf(false) }
    Sheet(
        modifier = modifier,
        header = {
            Text(stringResource(R.string.position_edit), style = MaterialTheme.typography.titleSmall)
            position?.let {
                DirectionLabel(it.direction, Modifier.padding(start = Spacing.m, end = Spacing.s))
                Text(
                    text = stringResource(R.string.leverage_value, it.leverage),
                    style = ChartCraftTheme.numbers.compact,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        onClose = onClose,
        button = {
            PrimaryButton(
                label = stringResource(R.string.marks_save),
                onClick = onSave,
                enabled = position != null && price != null && stopError == null && targetError == null,
            )
            if (showsParts) {
                PartShares(canTrade, hasAll = true, onClosePosition)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    RowButton(R.string.position_part, Modifier.weight(1f), canTrade) { showsParts = true }
                    CloseButton(asksToClose, canTrade, Modifier.weight(1f)) { onClosePosition(1.0) }
                }
            }
        },
    ) {
        LabeledValue(
            label = stringResource(R.string.trade_now),
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        ) {
            MoneyChange(position?.let { price?.let(it::resultAt) }, ledger.currency)
        }
        Marks(
            stopLoss = edit.stopLoss,
            takeProfit = edit.takeProfit,
            stopError = stopError,
            targetError = targetError,
            onChange = { stop, target -> onChange(edit.copy(stopLoss = stop, takeProfit = target)) },
        )
        // Erst im Plus liegt der Einstieg samt Gebühren auf der richtigen Seite des Kurses.
        val breakEven = position?.breakEven?.takeIf {
            markError(position.direction, it, price, position.liquidationPrice, isStop = true) == null
        }?.let(NumberFormat::price)
        if (breakEven != null) {
            RowButton(R.string.stop_to_entry, Modifier.fillMaxWidth(), canTrade) {
                onChange(edit.copy(stopLoss = breakEven))
            }
        }
        val isAtEntry = breakEven != null && edit.stopLoss == breakEven
        Note(stringResource(if (isAtEntry) R.string.stop_to_entry_note else R.string.marks_hint))
    }
}

@Composable
internal fun Sheet(
    modifier: Modifier,
    header: @Composable RowScope.() -> Unit,
    onClose: () -> Unit,
    button: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val pull = remember { Animatable(0f) }
    var height by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val grip = rememberDraggableState { moved ->
        scope.launch { pull.snapTo((pull.value + moved).coerceIn(0f, height.toFloat())) }
    }
    val drag = Modifier.draggable(grip, Orientation.Vertical, onDragStopped = {
        if (pull.value > height * CLOSE_SHARE) onClose() else pull.animateTo(0f)
    })
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val sheet = measurable.measure(constraints)
                height = sheet.height
                // Die Höhe schrumpft mit dem Finger, darum wächst der Chart darüber gleich mit.
                layout(sheet.width, (sheet.height - pull.value.roundToInt()).coerceAtLeast(0)) { sheet.place(0, 0) }
            },
        shape = RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column {
            Box(
                Modifier
                    .then(drag)
                    .fillMaxWidth()
                    .padding(top = Spacing.s),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(GripWidth, GripHeight)
                        .background(MaterialTheme.colorScheme.outlineVariant, CircleShape),
                )
            }
            Row(drag.padding(start = Spacing.l, end = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { header() }
                IconButton(onClick = onClose) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.cancel))
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.l),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
                content = content,
            )
            Column(
                Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) { button() }
        }
    }
}

/** Stop-Loss und Take-Profit nebeneinander. Beide dürfen leer bleiben. */
@Composable
internal fun Marks(
    stopLoss: String,
    takeProfit: String,
    @StringRes stopError: Int?,
    @StringRes targetError: Int?,
    onChange: (stopLoss: String, takeProfit: String) -> Unit,
    gain: @Composable () -> Unit = {},
    /** Gilt für mehrere Aufträge zugleich. */
    isShared: Boolean = false,
) {
    val stopRes = if (isShared) R.string.stop_loss_all else R.string.stop_loss
    val targetRes = if (isShared) R.string.take_profit_all else R.string.take_profit
    // Unter dem schmalen Feld bräche eine Fehlermeldung in viele Zeilen um, darum steht sie über die ganze Breite.
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.Bottom) {
        MarkField(stopRes, stopLoss, { onChange(it, takeProfit) }, stopError, Modifier.weight(1f))
        MarkField(
            labelRes = targetRes,
            value = takeProfit,
            onChange = { onChange(stopLoss, it) },
            errorRes = targetError,
            modifier = Modifier.weight(1f),
            imeAction = ImeAction.Done,
            extra = gain,
        )
    }
    listOfNotNull(stopError, targetError).distinct().forEach { FieldError(it) }
}

@Composable
internal fun FieldError(@StringRes textRes: Int) = Text(
    text = stringResource(textRes),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.error,
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
)

@Composable
internal fun MarkField(
    @StringRes labelRes: Int,
    value: String,
    onChange: (String) -> Unit,
    @StringRes errorRes: Int?,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Next,
    extra: @Composable () -> Unit = {},
) {
    val label = stringResource(labelRes)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Caption(label, Modifier.clearAndSetSemantics {})
            extra()
        }
        // Beim Antippen ist der ganze Preis markiert, die erste Ziffer ersetzt ihn.
        var field by remember { mutableStateOf(TextFieldValue(value)) }
        if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
        val touches = remember { MutableInteractionSource() }
        val isFocused by touches.collectIsFocusedAsState()
        LaunchedEffect(isFocused) { if (isFocused) field = field.copy(selection = TextRange(0, field.text.length)) }
        OutlinedTextField(
            value = field,
            onValueChange = {
                field = it
                if (it.text != value) onChange(it.text)
            },
            interactionSource = touches,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = label },
            textStyle = ChartCraftTheme.numbers.medium,
            isError = errorRes != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                errorContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
        )
    }
}

/** Beschriftung links, Auswahl rechts. Bei grosser Schrift steht die Auswahl darunter. */
@Composable
private fun Shares(
    @StringRes labelRes: Int,
    options: List<Double>,
    selected: Double,
    read: @Composable () -> Unit,
    onSelect: (Double) -> Unit,
) {
    val tabs = @Composable { modifier: Modifier ->
        Segments(options, selected, onSelect, { NumberFormat.percent(it) }, modifier)
    }
    if (LocalDensity.current.fontScale > LARGE_FONT) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Caption(stringResource(labelRes), Modifier.weight(1f))
                read()
            }
            tabs(Modifier)
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caption(stringResource(labelRes))
            read()
            tabs(Modifier.weight(1f))
        }
    }
}

/** Auf dem helleren Grund des Blattes liegt die Fläche der Reiter tiefer. */
@Composable
internal fun <T> Segments(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    isEnabled: (T) -> Boolean = { true },
    icon: (@Composable (T, Color) -> Unit)? = null,
) = TextTabs(
    options = options,
    selected = selected,
    onSelect = onSelect,
    label = label,
    modifier = modifier,
    equalWidth = true,
    trackColor = MaterialTheme.colorScheme.surface,
    isEnabled = isEnabled,
    icon = icon,
)

/** Jeder Wert hat seinen festen Platz, auch wenn er noch fehlt. Sonst springen die Zahlen beim Tippen. */
@Composable
private fun Summary(ticket: Ticket, check: TicketCheck, currency: Currency) {
    val style = ChartCraftTheme.numbers.compact
    val liquidation = check.liquidation.takeIf { ticket.leverage > 1 }
    val fee = check.fee.takeIf { it > 0 }
    val funding: (@Composable () -> Unit)? = if (hasFunding(ticket.direction, ticket.leverage)) {
        {
            Value(R.string.order_funding) {
                MoneyChange((-check.funding).takeIf { check.quantity > 0 }, currency, style = style)
            }
        }
    } else {
        null
    }
    ValueGrid(
        { Value(R.string.order_liquidation) { Compact(NumberFormat.price(liquidation)) } },
        {
            Value(if (check.hasStop) R.string.stake_loss else R.string.order_loss_max) {
                MoneyChange(check.loss, currency, style = style)
            }
        },
        { Value(R.string.risk_reward) { Compact(NumberFormat.riskReward(check.riskReward)) } },
        { Value(R.string.order_quantity) { Compact(NumberFormat.bitcoin(check.quantity.takeIf { it > 0 })) } },
        { Value(R.string.order_margin) { Compact(NumberFormat.money(check.margin.takeIf { it > 0 }, currency)) } },
        { Value(R.string.order_fee) { Compact(NumberFormat.money(fee, currency)) } },
        // Nur mit Funding braucht es die zusätzliche Zeile.
        *listOfNotNull(funding).toTypedArray(),
    )
}

private const val GRID_COLUMNS = 3

/** Werte in gleich breiten Spalten, bei grosser Schrift in zweien. */
@Composable
internal fun ValueGrid(vararg cells: @Composable () -> Unit, modifier: Modifier = Modifier) {
    val columns = if (LocalDensity.current.fontScale > LARGE_FONT) GRID_COLUMNS - 1 else GRID_COLUMNS
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        cells.toList().chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                repeat(columns) { index -> Box(Modifier.weight(1f)) { row.getOrNull(index)?.invoke() } }
            }
        }
    }
}

/** Kleine Beschriftung über dem Wert, damit viele Zahlen Platz haben. */
@Composable
internal fun Value(@StringRes labelRes: Int, value: @Composable () -> Unit) {
    Column {
        Caption(stringResource(labelRes))
        value()
    }
}

@Composable
internal fun Caption(text: String, modifier: Modifier = Modifier, align: TextAlign? = null) = Text(
    text = text,
    textAlign = align,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier,
)

@Composable
internal fun Compact(text: String) = NumberText(text, style = ChartCraftTheme.numbers.compact)

/** Hinweis, der Geld kosten kann. Das Symbol trägt die Bedeutung auch ohne Farbe. */
@Composable
private fun Warning(@StringRes textRes: Int) = Warning(stringResource(textRes))

@Composable
private fun Warning(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_warning), contentDescription = null, tint = ChartCraftTheme.trading.fibonacci)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
}
