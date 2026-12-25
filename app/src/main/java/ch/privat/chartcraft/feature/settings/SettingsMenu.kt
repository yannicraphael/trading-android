package ch.privat.chartcraft.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.Book
import ch.privat.chartcraft.data.market.ChartRange
import ch.privat.chartcraft.data.market.MarketSource
import ch.privat.chartcraft.data.user.AppOptions
import ch.privat.chartcraft.data.user.Appearance
import ch.privat.chartcraft.data.user.CandleColors
import ch.privat.chartcraft.data.user.DrawingBar
import ch.privat.chartcraft.data.user.MAX_FAVORITES
import ch.privat.chartcraft.data.user.StartWith
import ch.privat.chartcraft.data.user.TradeDefaults
import ch.privat.chartcraft.domain.DateFormat
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.LEVERAGES
import ch.privat.chartcraft.domain.Magnet
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.RISK_SHARES
import ch.privat.chartcraft.feature.simulator.FavoriteRow
import ch.privat.chartcraft.feature.trade.labelRes
import ch.privat.chartcraft.feature.trade.startRange
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.RowDivider
import ch.privat.chartcraft.ui.components.TextTabs
import ch.privat.chartcraft.ui.theme.Spacing

/** Seiten hinter dem Menü. Der Name wird für den Verlauf gespeichert. */
enum class SettingsPage(@StringRes val titleRes: Int) {
    TOOLBAR(R.string.toolbar),
    PRICES(R.string.price_source_title),
    BOOKS(R.string.settings_books),
    BACKUP(R.string.backup_title),
    ABOUT(R.string.about),
}

/** Was sich mit einem Blatt wählen lässt. */
private enum class Choice { CANDLES, START_WITH, RANGE, MAGNET, RISK, LEVERAGE }

/** Alles, was das Menü anzeigt. */
data class SettingsValues(
    val options: AppOptions = AppOptions(),
    val defaults: TradeDefaults = TradeDefaults(),
    val magnet: Magnet = Magnet.WEAK,
    val bar: DrawingBar = DrawingBar(),
    val source: MarketSource = MarketSource.COINGECKO,
    val connectedBooks: Int = 0,
    val lastBackupAt: Long? = null,
    val version: String = "",
)

class SettingsActions(
    val onOptions: (AppOptions) -> Unit,
    val onDefaults: (TradeDefaults) -> Unit,
    val onMagnet: (Magnet) -> Unit,
    val onOpen: (SettingsPage) -> Unit,
)

@get:StringRes
private val Appearance.labelRes: Int
    get() = when (this) {
        Appearance.DEVICE -> R.string.appearance_device
        Appearance.LIGHT -> R.string.appearance_light
        Appearance.DARK -> R.string.appearance_dark
    }

@get:StringRes
private val CandleColors.labelRes: Int
    get() = when (this) {
        CandleColors.GREEN_RED -> R.string.candles_green_red
        CandleColors.BLUE_ORANGE -> R.string.candles_blue_orange
    }

@get:StringRes
private val StartWith.labelRes: Int
    get() = when (this) {
        StartWith.LAST_PLACE -> R.string.start_last
        StartWith.OVERVIEW -> R.string.tab_overview
        StartWith.CHART -> R.string.tab_chart
    }

@get:StringRes
private val ChartRange.nameRes: Int
    get() = when (this) {
        ChartRange.DAY -> R.string.range_day_long
        ChartRange.WEEK -> R.string.range_week_long
        ChartRange.MONTH -> R.string.range_month_long
        ChartRange.YEAR -> R.string.range_year_long
    }

/** Das Menü in vier Gruppen. Schalter wirken sofort, die übrigen Zeilen öffnen ein Blatt oder eine Seite. */
@Composable
internal fun SettingsMenu(values: SettingsValues, actions: SettingsActions) {
    var choice by rememberSaveable { mutableStateOf<Choice?>(null) }
    val options = values.options
    Look(options, actions.onOptions) { choice = it }
    Group(R.string.settings_chart) {
        ValueRow(R.string.start_range, stringResource(options.startRange.nameRes)) { choice = Choice.RANGE }
        RowDivider()
        ToggleRow(R.string.grid, options.showsGrid) { actions.onOptions(options.copy(showsGrid = it)) }
        RowDivider()
        ValueRow(R.string.magnet, stringResource(values.magnet.labelRes)) { choice = Choice.MAGNET }
        RowDivider()
        val tools = values.bar.favorites.size
        ValueRow(R.string.toolbar, pluralStringResource(R.plurals.tool_count, tools, tools)) {
            actions.onOpen(SettingsPage.TOOLBAR)
        }
        RowDivider()
        ToggleRow(R.string.loupe, options.showsLoupe) { actions.onOptions(options.copy(showsLoupe = it)) }
    }
    Group(R.string.settings_trading) {
        ValueRow(R.string.risk_per_trade, NumberFormat.percent(values.defaults.riskShare)) { choice = Choice.RISK }
        RowDivider()
        ValueRow(R.string.start_leverage, stringResource(R.string.leverage_value, values.defaults.leverage)) {
            choice = Choice.LEVERAGE
        }
        RowDivider()
        ToggleRow(R.string.asks_to_close, options.asksToClose) { actions.onOptions(options.copy(asksToClose = it)) }
        RowDivider()
        ToggleRow(R.string.vibrates, options.vibrates) { actions.onOptions(options.copy(vibrates = it)) }
    }
    Data(values, actions.onOpen)
    choice?.let { Choices(it, values, actions, onDismiss = { choice = null }) }
}

@Composable
private fun Look(options: AppOptions, onChange: (AppOptions) -> Unit, onChoose: (Choice) -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Group(R.string.settings_look) {
            TextTabs(
                options = Appearance.entries,
                selected = options.appearance,
                onSelect = { onChange(options.copy(appearance = it)) },
                label = { stringResource(it.labelRes) },
                equalWidth = true,
            )
        }
        RowCard {
            ValueRow(R.string.candle_colors, stringResource(options.candleColors.labelRes)) { onChoose(Choice.CANDLES) }
            RowDivider()
            ValueRow(R.string.start_with, stringResource(options.startWith.labelRes)) { onChoose(Choice.START_WITH) }
            RowDivider()
            ToggleRow(R.string.keeps_awake, options.keepsAwake) { onChange(options.copy(keepsAwake = it)) }
        }
    }

@Composable
private fun Data(values: SettingsValues, onOpen: (SettingsPage) -> Unit) = Group(R.string.settings_data) {
    val source = when (values.source) {
        MarketSource.COINGECKO -> R.string.source_name_coingecko
        MarketSource.BITPANDA -> R.string.source_name_bitpanda
    }
    ValueRow(R.string.price_source_title, stringResource(source)) { onOpen(SettingsPage.PRICES) }
    RowDivider()
    val books = stringResource(R.string.books_connected, values.connectedBooks, Book.entries.size)
    ValueRow(R.string.settings_books, books) { onOpen(SettingsPage.BOOKS) }
    RowDivider()
    val backup = values.lastBackupAt?.let(DateFormat::day) ?: stringResource(R.string.backup_none)
    ValueRow(R.string.backup_title, backup) { onOpen(SettingsPage.BACKUP) }
    RowDivider()
    ValueRow(R.string.about, values.version) { onOpen(SettingsPage.ABOUT) }
}

@Composable
private fun Choices(choice: Choice, values: SettingsValues, actions: SettingsActions, onDismiss: () -> Unit) {
    val options = values.options
    val defaults = values.defaults
    when (choice) {
        Choice.CANDLES -> ChoiceSheet(
            titleRes = R.string.candle_colors,
            options = CandleColors.entries,
            selected = options.candleColors,
            label = { stringResource(it.labelRes) },
            onSelect = { actions.onOptions(options.copy(candleColors = it)) },
            onDismiss = onDismiss,
            note = stringResource(R.string.candles_note),
        )
        Choice.START_WITH -> ChoiceSheet(
            titleRes = R.string.start_with,
            options = StartWith.entries,
            selected = options.startWith,
            label = { stringResource(it.labelRes) },
            onSelect = { actions.onOptions(options.copy(startWith = it)) },
            onDismiss = onDismiss,
        )
        Choice.RANGE -> ChoiceSheet(
            titleRes = R.string.start_range,
            options = ChartRange.entries,
            selected = options.startRange,
            label = { stringResource(it.nameRes) },
            onSelect = { actions.onOptions(options.copy(startRange = it)) },
            onDismiss = onDismiss,
            note = stringResource(R.string.start_range_note),
        )
        Choice.MAGNET -> ChoiceSheet(
            titleRes = R.string.magnet,
            options = Magnet.entries,
            selected = values.magnet,
            label = { stringResource(it.labelRes) },
            onSelect = actions.onMagnet,
            onDismiss = onDismiss,
            note = stringResource(R.string.magnet_note),
        )
        Choice.RISK -> ChoiceSheet(
            titleRes = R.string.risk_per_trade,
            options = RISK_SHARES,
            selected = defaults.riskShare,
            label = { NumberFormat.percent(it) },
            onSelect = { actions.onDefaults(defaults.copy(riskShare = it)) },
            onDismiss = onDismiss,
            note = stringResource(R.string.risk_per_trade_note),
        )
        Choice.LEVERAGE -> ChoiceSheet(
            titleRes = R.string.start_leverage,
            options = LEVERAGES,
            selected = defaults.leverage,
            label = { stringResource(R.string.leverage_value, it) },
            onSelect = { actions.onDefaults(defaults.copy(leverage = it)) },
            onDismiss = onDismiss,
            note = stringResource(R.string.start_leverage_note),
        )
    }
}

/** Welche Werkzeuge in der Leiste am Chart stehen und wo sie liegt. */
@Composable
internal fun ToolbarPage(bar: DrawingBar, onChange: (DrawingBar) -> Unit) {
    val isFull = bar.favorites.size >= MAX_FAVORITES
    Note(stringResource(if (isFull) R.string.toolbar_full else R.string.toolbar_note))
    RowCard {
        DrawingTool.entries.forEachIndexed { index, tool ->
            if (index > 0) RowDivider()
            FavoriteRow(tool, bar, onChange)
        }
    }
    RowCard {
        ToggleRow(R.string.toolbar_on_top, bar.isOnTop) { onChange(bar.copy(isOnTop = it)) }
        RowDivider()
        ToggleRow(R.string.keep_tool, bar.keepsTool) { onChange(bar.copy(keepsTool = it)) }
    }
}
