package ch.privat.chartcraft.feature.trade

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.market.LiveInterval
import ch.privat.chartcraft.data.market.LivePrice
import ch.privat.chartcraft.data.market.MarketMood
import ch.privat.chartcraft.data.market.MarketProblem
import ch.privat.chartcraft.data.market.MarketSource
import ch.privat.chartcraft.data.user.DrawingBar
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.data.user.LedgerChange
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.PriceAlert
import ch.privat.chartcraft.data.user.SavedDrawing
import ch.privat.chartcraft.data.user.TradeOrder
import ch.privat.chartcraft.data.user.groupId
import ch.privat.chartcraft.data.user.look
import ch.privat.chartcraft.data.user.result
import ch.privat.chartcraft.data.user.toDrawing
import ch.privat.chartcraft.data.user.tradeId
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingStyle
import ch.privat.chartcraft.domain.EconomicEvents
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.IndicatorSettings
import ch.privat.chartcraft.domain.KeyLevels
import ch.privat.chartcraft.domain.Magnet
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.PriceChange
import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.domain.currency
import ch.privat.chartcraft.domain.priceChange
import ch.privat.chartcraft.domain.usualRange
import ch.privat.chartcraft.feature.simulator.Sketch
import ch.privat.chartcraft.feature.simulator.labelRes
import ch.privat.chartcraft.ui.chart.ChartData
import ch.privat.chartcraft.ui.chart.TimeAxis
import ch.privat.chartcraft.ui.components.LoadState
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Freier Platz rechts von der letzten Kerze. */
private const val ROOM = 15

/** Ein Chart für Live und Replay. Gewechselt werden nur Kurse und Konto. */
data class TradeUiState(
    val mode: AccountKind = AccountKind.LIVE,
    val ledgers: LoadState<Map<AccountKind, Ledger>> = LoadState.Loading,
    val live: LiveState,
    val replay: ReplayState = ReplayState(),
    val indicators: List<Indicator> = emptyList(),
    val indicatorSettings: Map<Indicator, IndicatorSettings> = emptyMap(),
    /** Zeichnungen des gewählten Charts. */
    val drawings: List<SavedDrawing> = emptyList(),
    val sketch: Sketch? = null,
    val selectedDrawing: String? = null,
    val history: DrawingHistory = DrawingHistory(),
    val magnet: Magnet = Magnet.WEAK,
    val bar: DrawingBar = DrawingBar(),
    /** Aussehen der entstehenden Zeichnung. */
    val sketchStyle: DrawingStyle = DrawingStyle(),
    /** Blendet alle Zeichnungen auf einmal aus, ohne sie zu ändern. Gilt bis zum nächsten Start. */
    val hidesDrawings: Boolean = false,
    val ticket: Ticket? = null,
    val edit: PositionEdit? = null,
    val orderEdit: OrderEdit? = null,
    /** Offene Liste unter dem Chart, null ist geschlossen. */
    val list: TradeList? = null,
    val notice: TradeNotice? = null,
    /** Folgt auf [notice], sobald diese weg ist. */
    val nextNotice: TradeNotice? = null,
    /** Nur der Chart, ohne Bedienung daneben. Gilt nur im Querformat. */
    val isFullscreen: Boolean = false,
    /** Die letzte Sicherung liegt lange zurück. */
    val isBackupDue: Boolean = false,
    /** Stimmung und Funding für die Übersicht. */
    val mood: LoadState<MarketMood> = LoadState.Loading,
    /** Kursalarme, der höchste zuerst. */
    val alerts: List<PriceAlert> = emptyList(),
    /** Nach so vielen Verlusten am Tag nimmt die App keine Aufträge mehr an. 0 heisst ohne Grenze. */
    val lossLimit: Int = 0,
) {
    /** Die selbst gewählte Grenze an Verlusten ist heute erreicht. */
    internal fun isHalted(now: Long): Boolean = ledger?.isHalted(lossLimit, now) == true

    /** Ohne Trades gibt es nichts, was eine Sicherung bräuchte. */
    val needsBackup: Boolean
        get() = isBackupDue && (ledgers as? LoadState.Ready)?.data.orEmpty().values.any { it.positions.isNotEmpty() }

    /** Zeichnungen gehören zu einem Chart. Ihr Verlauf darf nicht in den nächsten übergehen. */
    internal fun withoutDrawings() =
        copy(drawings = emptyList(), sketch = null, selectedDrawing = null, history = DrawingHistory())

    val selected: SavedDrawing? get() = drawings.find { it.id == selectedDrawing }

    internal fun isVisible(drawing: SavedDrawing) = !hidesDrawings && !drawing.hidden

    val ledger: Ledger? get() = ledgerOf(mode)

    fun ledgerOf(kind: AccountKind): Ledger? = (ledgers as? LoadState.Ready)?.data?.get(kind)

    /** Letzter bekannter Kurs einer Art, live der abgefragte und im Replay der Schluss der neuesten Kerze. */
    fun priceOf(kind: AccountKind): Double? = when (kind) {
        AccountKind.LIVE -> live.price?.price
        AccountKind.REPLAY -> replay.series?.candles?.lastOrNull()?.close
    }

    /** Das Datum würde sonst verraten, wo das laufende Replay spielt. */
    internal fun hidesDate(position: Position) = replay.isHidden && position.replayId == replay.id

    val price: Double? get() = priceOf(mode)

    /** Wert eines Dollars in der Währung des gewählten Kontos. */
    val rate: Double get() = if (mode == AccountKind.LIVE) live.price?.francs ?: 1.0 else 1.0

    val hasOpenTrades: Boolean get() = ledger?.let { it.open.isNotEmpty() || it.pending.isNotEmpty() } == true

    /** Ohne Trade gibt es im Replay nichts zu bilanzieren. */
    val hasReplayTrades: Boolean
        get() = replay.id != null && ledgerOf(AccountKind.REPLAY)?.positions?.any { it.replayId == replay.id } == true

    /** Gehandelt wird nur mit einem aktuellen Kurs. */
    val canTrade: Boolean
        get() = ledger != null && price != null && (mode == AccountKind.REPLAY || live.problem == null)

    /** Veränderung seit dem Schluss des Vortags. */
    val change: PriceChange?
        get() = when (mode) {
            AccountKind.LIVE -> live.change
            AccountKind.REPLAY -> priceChange(replay.previousClose, price)
        }

    val series: PriceSeries?
        get() = if (mode == AccountKind.LIVE) (live.series as? LoadState.Ready)?.data else replay.series

    /** Ohne Bitpanda ist der Kurs bis zu einer Minute alt. Für Hebel ist das zu grob. */
    val canUseLeverage: Boolean get() = mode == AccountKind.REPLAY || live.source == MarketSource.BITPANDA
}

/** Was die Liste unter dem Chart zeigt. */
enum class TradeList { POSITIONS, ORDERS }

internal fun TradeUiState.withoutSheet() = copy(ticket = null, edit = null, orderEdit = null, list = null)

/** Niveaus der neusten sichtbaren Fibonacci-Zeichnung, die zu [direction] passt. */
internal fun TradeUiState.scaledLevels(direction: Direction): List<ScaledLevel> {
    val price = price ?: return emptyList()
    val axis = axis(series ?: return emptyList())
    return drawings.asReversed().filter(::isVisible).firstNotNullOfOrNull { saved ->
        (saved.toDrawing(axis::indexAt) as? Drawing.FibRetracement)?.takeIf { it.direction == direction }
            ?.scaledLevels(saved.shownRatios, price)
    }.orEmpty()
}

/** Zählt in beiden Konten der heutige Tag auf dem Gerät, auch wenn das Replay in der Vergangenheit spielt. */
internal fun Ledger.isHalted(limit: Int, now: Long): Boolean {
    val zone = ZoneId.systemDefault()
    return limit > 0 && lossesOn(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), zone) >= limit
}

/** Übliche Spanne [value] einer Kerze im gezeigten Chart. [interval] ist deren Länge, zum Beispiel `1h`. */
data class UsualRange(val value: Double, val interval: String)

internal fun TradeUiState.usualRange(): UsualRange? {
    val value = series?.candles?.let(::usualRange) ?: return null
    return UsualRange(value, if (mode == AccountKind.LIVE) live.interval.label else replay.zoom.label)
}

data class LiveState(
    val source: MarketSource,
    /** Der Bitpanda-Schlüssel ist nicht mehr lesbar, darum kommen die Kurse von CoinGecko. */
    val keyLost: Boolean = false,
    val price: LivePrice? = null,
    /** Letzter Fehler beim Abfragen des Kurses. [price] kann dabei noch ein älterer Kurs sein. */
    val problem: MarketProblem? = null,
    val interval: LiveInterval = LiveInterval.H1,
    val series: LoadState<PriceSeries> = LoadState.Loading,
    /** Weiter links gibt es noch ältere Kerzen. */
    val hasOlder: Boolean = false,
    /** Schlusskurs des Vortags (UTC). */
    val previousClose: Double? = null,
    val keyLevels: KeyLevels = KeyLevels(),
) {
    val change: PriceChange?
        get() = priceChange(previousClose, price?.price)
}

/** [time] und [series] sind null, solange kein Replay läuft. */
data class ReplayState(
    val status: LoadState<Unit> = LoadState.Loading,
    val id: String? = null,
    val zoom: Timeframe = Timeframe.H4,
    val series: PriceSeries? = null,
    /** Schlusskurs des Vortags (UTC). */
    val previousClose: Double? = null,
    val keyLevels: KeyLevels = KeyLevels(),
    /** Zeitpunkt, bis zu dem der Verlauf aufgedeckt ist. */
    val time: Long? = null,
    val isHidden: Boolean = false,
    val isPlaying: Boolean = false,
    val speed: ReplaySpeed = ReplaySpeed.NORMAL,
    val isAtEnd: Boolean = false,
    /** Frühester und spätester wählbarer Beginn. */
    val startTimes: LongRange? = null,
)

/** Was gerade passiert ist. */
sealed interface TradeNotice {
    /** Der Trade, um den es geht. Dazu lässt sich gleich etwas notieren. */
    val positionId: String? get() = null

    data class Text(@StringRes val textRes: Int) : TradeNotice

    /** Es hat geklappt. Diese Meldung verschwindet von selbst. */
    data class Done(@StringRes val textRes: Int, override val positionId: String? = null) : TradeNotice

    /** Wartende Aufträge sind gelöscht. Solange die Meldung steht, lassen sie sich zurückholen. */
    data class Cancelled(val orders: List<TradeOrder>) : TradeNotice

    /** Das Replay steht, weil der Kurs diese Linie berührt. */
    data class Halted(val label: String?, val tool: String, val price: Double) : TradeNotice

    /** Der Kurs hat einen Alarm ausgelöst, während die App offen ist. */
    data class Alerted(val price: Double, val above: Boolean) : TradeNotice

    /** Ergebnis der letzten Bewegung. [closed] ist die Summe aller dabei geschlossenen Positionen. */
    data class Events(
        val filled: Int,
        val rejected: Int,
        val reason: ExitReason?,
        val closed: Double?,
        val currency: Currency,
        val isAmbiguous: Boolean,
        override val positionId: String?,
    ) : TradeNotice
}

/** null, wenn sich nur der Zeitpunkt der Prüfung geändert hat. */
internal fun LedgerChange.notice(kind: AccountKind): TradeNotice? {
    if (!isEvent) return null
    val exits = closed
    return TradeNotice.Events(
        filled = filled.size,
        rejected = rejected.size,
        // Bei mehreren Gründen zählt die Liquidation, sie ist die schlechteste Nachricht.
        reason = exits.map { it.exitReason }.let { all -> ExitReason.LIQUIDATION.takeIf { it in all } ?: all.firstOrNull() },
        closed = exits.mapNotNull { it.result }.takeIf { it.isNotEmpty() }?.sum(),
        currency = kind.currency,
        isAmbiguous = exits.any { it.ambiguous },
        positionId = exits.distinctBy { it.groupId }.singleOrNull()?.tradeId,
    )
}

/** Bestätigend bei Ausführung und Gewinnziel, ablehnend bei Verlust. Alles andere bleibt still. */
internal val TradeNotice.haptic: HapticFeedbackType?
    get() = when (this) {
        is TradeNotice.Events -> when (reason) {
            ExitReason.STOP_LOSS, ExitReason.LIQUIDATION -> HapticFeedbackType.Reject
            ExitReason.TAKE_PROFIT -> HapticFeedbackType.Confirm
            else -> HapticFeedbackType.Confirm.takeIf { filled > 0 }
        }
        is TradeNotice.Done -> HapticFeedbackType.Confirm.takeIf { positionId != null }
        is TradeNotice.Alerted -> HapticFeedbackType.Confirm
        is TradeNotice.Text, is TradeNotice.Cancelled, is TradeNotice.Halted -> null
    }

@Composable
internal fun TradeNotice.text(): String = when (this) {
    is TradeNotice.Text -> stringResource(textRes)
    is TradeNotice.Done -> stringResource(textRes)
    is TradeNotice.Cancelled ->
        stringResource(if (orders.size == 1) R.string.order_cancelled else R.string.orders_cancelled)
    is TradeNotice.Halted -> stringResource(R.string.notice_halted, drawingName(label, tool), NumberFormat.price(price))
    is TradeNotice.Alerted ->
        stringResource(if (above) R.string.alert_rose else R.string.alert_fell, NumberFormat.price(price))
    is TradeNotice.Events -> listOfNotNull(
        if (filled > 0) stringResource(R.string.notice_filled) else null,
        if (rejected > 0) stringResource(R.string.notice_rejected) else null,
        reason?.let { "${stringResource(it.labelRes)}: ${NumberFormat.signedMoney(closed, currency)}" },
        if (isAmbiguous) stringResource(R.string.notice_ambiguous) else null,
    ).joinToString(" ")
}

/** Zeitachse des gewählten Charts oder null, wenn im Replay das Datum verdeckt ist. */
internal fun TradeUiState.axis(series: PriceSeries): TimeAxis {
    val zone = if (mode == AccountKind.LIVE) ZoneId.systemDefault() else ZoneOffset.UTC
    return TimeAxis(series.times, series.stepMs, zone)
}

/** Im Tageschart ist der Vortag eine Kerze, im Wochenchart auch die Vorwoche. Marken dafür wären überflüssig. */
internal fun TradeUiState.keyLevels(stepMs: Long): KeyLevels {
    val all = if (mode == AccountKind.LIVE) live.keyLevels else replay.keyLevels
    return KeyLevels(
        day = all.day.takeIf { stepMs < LiveInterval.D1.stepMs },
        week = all.week.takeIf { stepMs < LiveInterval.W1.stepMs },
    )
}

internal fun TradeUiState.chart(series: PriceSeries): ChartData {
    val axis = axis(series)
    return ChartData(
        candles = series.candles,
        drawings = drawings.filter(::isVisible).mapNotNull { it.toDrawing(axis::indexAt) },
        looks = drawings.associate { it.id to it.look() },
        indicators = indicators,
        indicatorSettings = indicatorSettings,
        keyLevels = keyLevels(series.stepMs),
        lines = priceLines(),
        events = if (mode == AccountKind.LIVE) EconomicEvents else emptyList(),
        axis = axis.takeUnless { mode == AccountKind.REPLAY && replay.isHidden },
        origin = series.times.firstOrNull()?.let { (it / series.stepMs).toInt() } ?: 0,
        room = ROOM,
        isWorkspace = true,
    )
}
