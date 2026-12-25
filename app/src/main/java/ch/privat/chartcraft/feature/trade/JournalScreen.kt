package ch.privat.chartcraft.feature.trade

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.JournalEntry
import ch.privat.chartcraft.data.user.MAX_NOTE_LENGTH
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.best
import ch.privat.chartcraft.data.user.isInFrancs
import ch.privat.chartcraft.data.user.isOpen
import ch.privat.chartcraft.data.user.leverageComparison
import ch.privat.chartcraft.data.user.result
import ch.privat.chartcraft.data.user.resultAt
import ch.privat.chartcraft.data.user.risk
import ch.privat.chartcraft.data.user.worst
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.Mistake
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.domain.Setup
import ch.privat.chartcraft.ui.chart.CandleChart
import ch.privat.chartcraft.ui.chart.ViewportSaver
import ch.privat.chartcraft.ui.chart.chartDescription
import ch.privat.chartcraft.ui.components.LabeledValue
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.MoneyChange
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.RiskChange
import ch.privat.chartcraft.ui.components.ScreenHeader
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Spacing
import kotlinx.coroutines.delay

/** So lange wartet das Speichern, bis niemand mehr schreibt. */
private const val SAVE_DELAY_MS = 500L

private const val NOTE_LINES = 4

private val ChartSize = Modifier
    .fillMaxWidth()
    .height(260.dp)

@get:StringRes
internal val Setup.labelRes: Int
    get() = when (this) {
        Setup.TREND -> R.string.setup_trend
        Setup.PULLBACK -> R.string.setup_pullback
        Setup.BREAKOUT -> R.string.setup_breakout
        Setup.LEVEL -> R.string.setup_level
        Setup.PATTERN -> R.string.setup_pattern
        Setup.CANDLE -> R.string.setup_candle
        Setup.FIBONACCI -> R.string.setup_fibonacci
        Setup.INDICATOR -> R.string.setup_indicator
    }

@get:StringRes
internal val Mistake.labelRes: Int
    get() = when (this) {
        Mistake.NO_PLAN -> R.string.mistake_no_plan
        Mistake.TOO_EARLY -> R.string.mistake_too_early
        Mistake.TOO_LATE -> R.string.mistake_too_late
        Mistake.AGAINST_TREND -> R.string.mistake_against_trend
        Mistake.STOP_TOO_TIGHT -> R.string.mistake_stop_too_tight
        Mistake.MOVED_STOP -> R.string.mistake_moved_stop
        Mistake.TOO_LARGE -> R.string.mistake_too_large
        Mistake.CLOSED_TOO_EARLY -> R.string.mistake_closed_too_early
    }

/** Setup, Fehler und der Anfang der Notiz in einer Zeile. null ohne Eintrag. */
@Composable
internal fun JournalEntry?.summary(): String? {
    if (this == null) return null
    return listOfNotNull(
        setup?.let { stringResource(it.labelRes) },
        *mistakes.map { stringResource(it.labelRes) }.toTypedArray(),
        text.lineSequence().first().ifEmpty { null },
    ).joinToString(" · ")
}

/** Ein Trade mit seinem Eintrag im Journal. */
@Composable
fun JournalRoot(positionId: String, onBack: () -> Unit, viewModel: TradeViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.watch()
        onStopOrDispose { viewModel.unwatch() }
    }
    val position = state.trade(positionId)?.second
    var attempt by remember { mutableIntStateOf(0) }
    // Eine offene Position ändert mit jedem Kurs. Neu geladen wird nur, wenn sie schliesst.
    val series by produceState<LoadState<PriceSeries>?>(LoadState.Loading, position?.id, position?.closedAt, attempt) {
        if (position == null) return@produceState
        value = LoadState.Loading
        value = viewModel.reviewSeries(position)
    }
    JournalScreen(
        state = state,
        positionId = positionId,
        series = series,
        onRetryChart = { attempt++ },
        onSave = { entry ->
            val noteId = state.trade(positionId)?.let { (kind, trade) -> state.ledgerOf(kind)?.noteId(trade) } ?: positionId
            viewModel.saveNote(noteId, entry)
        },
        onDismissNotice = viewModel::dismissNotice,
        onBack = onBack,
    )
}

/** Der Trade und das Konto, zu dem er gehört. */
private fun TradeUiState.trade(positionId: String): Pair<AccountKind, Position>? =
    AccountKind.entries.firstNotNullOfOrNull { kind -> ledgerOf(kind)?.position(positionId)?.let { kind to it } }

@Composable
fun JournalScreen(
    state: TradeUiState,
    positionId: String,
    series: LoadState<PriceSeries>?,
    onRetryChart: () -> Unit,
    onSave: (JournalEntry) -> Unit,
    onDismissNotice: () -> Unit,
    onBack: () -> Unit,
) {
    val (kind, position) = state.trade(positionId) ?: (null to null)
    val ledger = kind?.let(state::ledgerOf)
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.journal), onBack = onBack)
        state.notice?.let { NoticeRow(it, onDismissNotice) }
        // Nach dem Beenden durch Android ist das Konto kurz noch nicht geladen.
        if (position == null || ledger == null) return
        Column(
            Modifier
                // Vor dem Rollen, damit das Feld über die Tastatur rückt und die Kopfzeile stehen bleibt.
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.l, vertical = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            val price = state.priceOf(kind)
            TradeTitle(position, position.result ?: price?.let(position::resultAt), ledger.currency)
            ExitLine(position, hideDate = state.hidesDate(position))
            ValueGrid(
                { Value(R.string.trade_entry) { Compact(NumberFormat.price(position.entry)) } },
                { Value(R.string.stop_loss) { Compact(NumberFormat.price(position.stopLoss)) } },
                { Value(R.string.take_profit) { Compact(NumberFormat.price(position.takeProfit)) } },
                { Value(R.string.trade_exit) { Compact(NumberFormat.price(position.exit)) } },
                { Value(R.string.order_margin) { Compact(NumberFormat.money(position.margin, ledger.currency)) } },
                {
                    Value(R.string.funding) {
                        val received = (-position.funding).takeIf { position.funding != 0.0 }
                        MoneyChange(received, ledger.currency, style = ChartCraftTheme.numbers.compact)
                    }
                },
            )
            TradeRange(position, position.result ?: price?.let(position::resultAt), ledger.currency)
            if (position.isInFrancs) Note(stringResource(R.string.trade_in_francs))
            if (series != null) {
                StateContainer(series, onRetryChart, { SkeletonBlock(ChartSize) }) {
                    TradeChart(it, position, hideDate = state.hidesDate(position))
                }
            }
            LeverageComparison(position, ledger.currency)
            EntryFields(positionId, ledger.noteOf(position) ?: JournalEntry(), position.isOpen, onSave)
        }
    }
}

/** Wie weit der Trade zwischendurch im Plus und im Minus lag. Leer bei Trades, zu denen das nicht bekannt ist. */
@Composable
private fun TradeRange(position: Position, result: Double?, currency: Currency) {
    val best = position.best ?: return
    val worst = position.worst ?: return
    val risk = position.risk
    @Composable
    fun row(@StringRes labelRes: Int, value: Double) = LabeledValue(stringResource(labelRes), Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            MoneyChange(value, currency, style = ChartCraftTheme.numbers.compact)
            if (risk != null) RiskChange(value / risk, style = ChartCraftTheme.numbers.compact)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        row(R.string.trade_best, best)
        row(R.string.trade_worst, worst)
        if (result != null) row(if (position.isOpen) R.string.trade_now else R.string.trade_result, result)
    }
}

/** Zeigt am eigenen Trade, was der Hebel ausmacht. */
@Composable
private fun LeverageComparison(position: Position, currency: Currency) {
    val results = remember(position) { position.leverageComparison() }.ifEmpty { return }
    Column(Modifier.padding(top = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SectionTitle(stringResource(R.string.leverage_comparison))
        results.forEach {
            val label = stringResource(if (it.isOwn) R.string.leverage_own else R.string.leverage_value, it.leverage)
            LabeledValue(label, Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    if (it.isLiquidated) Compact(stringResource(R.string.leverage_liquidated))
                    MoneyChange(it.result, currency, style = ChartCraftTheme.numbers.compact)
                }
            }
        }
        Note(stringResource(R.string.leverage_comparison_note))
    }
}

@Composable
private fun TradeChart(series: PriceSeries, position: Position, hideDate: Boolean) {
    val entryLabel = stringResource(R.string.trade_entry)
    val exitLabel = stringResource(R.string.trade_exit)
    val data = remember(series, position.closedAt, position.stopLoss, position.takeProfit, hideDate) {
        series.review(position, hideDate, entryLabel, exitLabel)
    }
    var viewport by rememberSaveable(position.id, series.candles.size, saver = ViewportSaver) {
        mutableStateOf(series.reviewViewport(position))
    }
    CandleChart(data, { viewport }, { viewport = it }, chartDescription(data), ChartSize)
}

/** Gespeichert wird von selbst, kurz nach der letzten Änderung und spätestens beim Verlassen. */
@Composable
private fun EntryFields(positionId: String, saved: JournalEntry, isOpen: Boolean, onSave: (JournalEntry) -> Unit) {
    var setup by rememberSaveable(positionId) { mutableStateOf(saved.setup) }
    var mistakes by rememberSaveable(positionId) { mutableStateOf(saved.mistakes.toList()) }
    var text by rememberSaveable(positionId) { mutableStateOf(saved.text) }
    val entry = JournalEntry(setup, mistakes.toSet(), text)
    val save by rememberUpdatedState { if (entry.copy(text = text.trim()) != saved) onSave(entry) }
    LaunchedEffect(entry) {
        delay(SAVE_DELAY_MS)
        save()
    }
    LifecycleStartEffect(positionId) { onStopOrDispose { save() } }

    Chips(R.string.journal_setup, Setup.entries, { it == setup }, { it.labelRes }) {
        setup = if (it == setup) null else it
    }
    // Fehler zeigen sich erst im Rückblick.
    if (!isOpen) {
        Chips(R.string.journal_mistakes, Mistake.entries, { it in mistakes }, { it.labelRes }) {
            mistakes = if (it in mistakes) mistakes - it else mistakes + it
        }
    }
    SectionTitle(stringResource(R.string.journal_note), Modifier.padding(top = Spacing.l))
    OutlinedTextField(
        value = text,
        onValueChange = { text = it.take(MAX_NOTE_LENGTH) },
        placeholder = { Text(stringResource(if (isOpen) R.string.journal_hint_open else R.string.journal_hint_closed)) },
        minLines = NOTE_LINES,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
    Note(stringResource(R.string.journal_saved))
}

@Composable
private fun <T> Chips(
    @StringRes titleRes: Int,
    options: List<T>,
    isSelected: (T) -> Boolean,
    labelRes: (T) -> Int,
    onClick: (T) -> Unit,
) = Column(Modifier.padding(top = Spacing.l)) {
    SectionTitle(stringResource(titleRes))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        options.forEach { option ->
            FilterChip(
                selected = isSelected(option),
                onClick = { onClick(option) },
                label = { Text(stringResource(labelRes(option)), style = MaterialTheme.typography.labelLarge) },
                leadingIcon = if (isSelected(option)) {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null) }
                } else {
                    null
                },
            )
        }
    }
}
