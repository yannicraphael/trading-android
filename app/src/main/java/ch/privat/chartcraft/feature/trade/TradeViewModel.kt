package ch.privat.chartcraft.feature.trade

import android.database.SQLException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.privat.chartcraft.ChartCraftApplication
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.CandleArchive
import ch.privat.chartcraft.data.content.ContentRepository
import ch.privat.chartcraft.data.market.LiveInterval
import ch.privat.chartcraft.data.market.MarketException
import ch.privat.chartcraft.data.market.MarketRepository
import ch.privat.chartcraft.data.market.MarketSource
import ch.privat.chartcraft.data.market.MoodRepository
import ch.privat.chartcraft.data.user.AccountRepository
import ch.privat.chartcraft.data.user.AccountSettings
import ch.privat.chartcraft.data.user.AlertRepository
import ch.privat.chartcraft.data.user.AppSettings
import ch.privat.chartcraft.data.user.DrawingBar
import ch.privat.chartcraft.data.user.JournalEntry
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.data.user.LedgerChange
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.ReplaySession
import ch.privat.chartcraft.data.user.SavedDrawing
import ch.privat.chartcraft.data.user.SimulatorSettings
import ch.privat.chartcraft.data.user.TimePoint
import ch.privat.chartcraft.data.user.backup.LastBackup
import ch.privat.chartcraft.data.user.closed
import ch.privat.chartcraft.data.user.follow
import ch.privat.chartcraft.data.user.inDollars
import ch.privat.chartcraft.data.user.isExercise
import ch.privat.chartcraft.data.user.isInFrancs
import ch.privat.chartcraft.data.user.marks
import ch.privat.chartcraft.data.user.movedTo
import ch.privat.chartcraft.data.user.toDrawing
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingStyle
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.IndicatorSettings
import ch.privat.chartcraft.domain.Magnet
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.OrderStatus
import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.domain.PriceSpan
import ch.privat.chartcraft.domain.averageTrueRange
import ch.privat.chartcraft.domain.factoryStyle
import ch.privat.chartcraft.domain.movedBy
import ch.privat.chartcraft.domain.points
import ch.privat.chartcraft.domain.suggestPlan
import ch.privat.chartcraft.domain.toggled
import ch.privat.chartcraft.feature.simulator.Sketch
import ch.privat.chartcraft.ui.chart.PriceLineKind
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.UiMessage
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** CoinGecko erlaubt ohne Schlüssel nur rund fünf Abrufe pro Minute. */
private const val COINGECKO_PAUSE_MS = 60_000L
private const val BITPANDA_PAUSE_MS = 10_000L

/** So weit liegt eine Kopie neben dem Original. */
private const val COPY_CANDLES = 3

/** Aus so vielen Kerzen ergibt sich der senkrechte Abstand der Kopie. */
private const val COPY_RANGE = 80

/** Mit einem älteren Kurs wird nicht gehandelt. */
private const val MAX_PRICE_AGE_MS = 90_000L

/** Nach einer kurzen Pause genügt der aktuelle Kurs, danach wird der Verlauf nachgeladen. */
private const val GAP_MS = 2 * 60_000L

private const val SECOND_MS = 1_000L

/** So viele Kerzen lädt der Live-Chart am Anfang und bei jedem Zurückblättern dazu. */
private const val LIVE_CANDLES = 1_000

/** Gehört zur Activity, weil Chart und Konto denselben Stand zeigen. */
class TradeViewModel(
    private val market: MarketRepository,
    private val content: ContentRepository,
    private val accounts: AccountRepository,
    private val settings: AccountSettings,
    private val chartSettings: SimulatorSettings,
    private val appSettings: AppSettings,
    private val lastBackup: LastBackup,
    private val moods: MoodRepository,
    private val alerts: AlertRepository,
    /** Startet oder beendet die Prüfung im Hintergrund. */
    private val scheduleAlerts: (isNeeded: Boolean) -> Unit,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _state = MutableStateFlow(
        TradeUiState(
            mode = appSettings.mode,
            live = LiveState(
                source = market.source.value,
                keyLost = market.keyLost.value,
                interval = appSettings.interval,
            ),
            indicators = chartSettings.indicators,
            indicatorSettings = chartSettings.indicatorSettings,
            magnet = chartSettings.magnet,
            bar = chartSettings.bar,
        ),
    )
    val state: StateFlow<TradeUiState> = _state.asStateFlow()

    private var ledgerJob: Job? = null
    private var watchJob: Job? = null
    private var candlesJob: Job? = null

    /** So viele Kerzen zeigt der Live-Chart. Beim Zurückblättern werden es mehr. */
    private var liveCount = LIVE_CANDLES
    private var playJob: Job? = null
    private var replayJob: Job? = null

    /** Anzahl sichtbarer Screens, die den Live-Kurs brauchen. */
    private var watchers = 0

    /** Zeitpunkt, zu dem der Live-Kurs zuletzt abgefragt wurde. */
    private var pricedAt = 0L

    private var archive: CandleArchive? = null
    private var session: ReplaySession? = null

    /** Sperrt weitere Aktionen, solange gespeichert wird. So zählt ein Doppeltipp nur einmal. */
    private var busy = false

    private val drawingLock = Mutex()
    private val noteLock = Mutex()

    init {
        loadLedgers()
        watchAlerts()
        viewModelScope.launch {
            settings.defaults.collect { defaults -> _state.update { it.copy(lossLimit = defaults.lossLimit) } }
        }
        if (_state.value.mode == AccountKind.REPLAY) loadReplay()
        viewModelScope.launch {
            market.source.drop(1).collect { source ->
                pricedAt = 0
                updateLive { LiveState(source = source, keyLost = market.keyLost.value, interval = it.interval) }
                if (watchers > 0) startWatching()
            }
        }
    }

    fun loadLedgers() {
        ledgerJob?.cancel()
        _state.update { it.copy(ledgers = LoadState.Loading) }
        ledgerJob = viewModelScope.launch {
            try {
                combine(accounts.ledger(AccountKind.LIVE), accounts.ledger(AccountKind.REPLAY), ::Pair)
                    .collect { (live, replay) ->
                        val isOtherAccount = session?.let { it.accountId != replay.account.id } == true
                        val ledgers = mapOf(AccountKind.LIVE to live, AccountKind.REPLAY to replay)
                        _state.update { it.copy(ledgers = LoadState.Ready(ledgers)) }
                        // Nach dem Zurücksetzen gehört das alte Replay zum alten Konto.
                        if (isOtherAccount) loadReplay()
                    }
            } catch (e: SQLException) {
                val error = LoadState.Error(UiMessage(R.string.account_error), details = e.toString())
                _state.update { it.copy(ledgers = error) }
            }
        }
        if (_state.value.drawings.isEmpty()) loadDrawings()
    }

    fun selectMode(mode: AccountKind) {
        if (mode == _state.value.mode) return
        pausePlaying()
        appSettings.mode = mode
        _state.update { it.withClearChart().copy(mode = mode) }
        if (mode == AccountKind.REPLAY) prepareReplay()
        loadDrawings()
    }

    private fun TradeUiState.withClearChart() =
        withoutSheet().copy(notice = null).withoutDrawings()

    /** Die Übersicht zeigt das laufende Replay auch dann, wenn im Chart gerade Live gewählt ist. */
    fun prepareReplay() {
        if (archive == null && replayJob?.isActive != true) loadReplay()
    }

    // Live

    /** Hält den Live-Kurs aktuell, solange ein Screen ihn zeigt. */
    fun watch() {
        watchers++
        // Indikatoren lassen sich auch in den Übungen ändern.
        _state.update {
            it.copy(indicators = chartSettings.indicators, indicatorSettings = chartSettings.indicatorSettings)
        }
        if (watchers == 1) startWatching()
    }

    fun unwatch() {
        pausePlaying()
        watchers--
        if (watchers == 0) watchJob?.cancel()
    }

    /** Fragt sofort nochmals ab, zum Beispiel nach einem Fehler. */
    fun retry() = if (_state.value.mode == AccountKind.LIVE) startWatching() else loadReplay()

    fun retryPrice() = startWatching()

    private fun startWatching() {
        watchJob?.cancel()
        watchJob = viewModelScope.launch {
            while (true) {
                refresh()
                delay(if (market.source.value == MarketSource.BITPANDA) BITPANDA_PAUSE_MS else COINGECKO_PAUSE_MS)
            }
        }
    }

    /** Ein schon gezeigter Stand bleibt stehen, bis der neue da ist. */
    fun loadMood() {
        if (_state.value.mood is LoadState.Error) _state.update { it.copy(mood = LoadState.Loading) }
        viewModelScope.launch {
            val mood = moods.mood()
            _state.update {
                it.copy(mood = if (mood.isEmpty) LoadState.Error(UiMessage(R.string.mood_error)) else LoadState.Ready(mood))
            }
        }
    }

    fun checkBackup() = _state.update { it.copy(isBackupDue = lastBackup.isDue(now())) }

    fun remindOfBackupLater() {
        lastBackup.remindLater(now())
        _state.update { it.copy(isBackupDue = false) }
    }

    fun setFullscreen(value: Boolean) = _state.update { it.copy(isFullscreen = value) }

    fun selectInterval(interval: LiveInterval) {
        if (interval == _state.value.live.interval) return
        appSettings.interval = interval
        candlesJob?.cancel()
        liveCount = LIVE_CANDLES
        updateLive { it.copy(interval = interval, series = LoadState.Loading, hasOlder = false) }
        loadCandles()
    }

    /** Lädt weiter zurück, wenn der Chart am linken Rand angekommen ist. */
    fun loadOlder() {
        val live = _state.value.live
        val shown = (live.series as? LoadState.Ready)?.data?.candles?.size ?: return
        if (!live.hasOlder || candlesJob?.isActive == true) return
        liveCount = shown + LIVE_CANDLES
        loadCandles()
    }

    private fun updateLive(change: (LiveState) -> LiveState) = _state.update { it.copy(live = change(it.live)) }

    private suspend fun refresh() {
        try {
            val price = loadPrice()
            // Die Kerzen kommen aus einer anderen Quelle und zeigen den Chart auch ohne aktuellen Kurs.
            loadCandles()
            if (price != null) {
                checkLive(price)
                checkAlerts(price)
            }
        } catch (e: SQLException) {
            Log.e("ChartCraft", "Konto nicht gespeichert", e)
            show(R.string.save_error)
        }
    }

    // Alarme

    private fun watchAlerts() = viewModelScope.launch {
        try {
            alerts.alerts.collect { all ->
                _state.update { it.copy(alerts = all) }
                scheduleAlerts(all.any { it.firedAt == null })
            }
        } catch (e: SQLException) {
            Log.e("ChartCraft", "Alarme nicht gelesen", e)
            show(R.string.alerts_error)
        }
    }

    private suspend fun checkAlerts(price: Double) {
        val fired = alerts.check(price).maxByOrNull { it.firedAt ?: 0 } ?: return
        val alert = TradeNotice.Alerted(fired.price, fired.above)
        // Ein geschlossener Trade ist wichtiger. Der Alarm folgt, sobald dessen Meldung weg ist.
        _state.update { if (it.notice is TradeNotice.Events) it.copy(nextNotice = alert) else it.copy(notice = alert) }
    }

    /** [id] ist null bei einem neuen Alarm. */
    fun saveAlert(id: String?, price: Double) = changeAlerts {
        val current = _state.value.live.price?.price
        if (current == null) {
            show(R.string.order_no_price)
        } else {
            val alert = _state.value.alerts.find { it.id == id }
            if (alert == null) alerts.add(price, current) else alerts.change(alert, price, current)
            _state.update { it.copy(notice = TradeNotice.Done(R.string.alert_saved)) }
        }
    }

    fun removeAlert(id: String) = changeAlerts { alerts.remove(id) }

    private fun changeAlerts(change: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                change()
            } catch (e: SQLException) {
                Log.e("ChartCraft", "Alarm nicht gespeichert", e)
                show(R.string.save_error)
            }
        }
    }

    private suspend fun freshPrice(): Double? =
        _state.value.live.price?.price?.takeIf { now() - pricedAt < MAX_PRICE_AGE_MS } ?: loadPrice()

    private suspend fun loadPrice(): Double? = try {
        val price = market.price()
        // Vor der Anzeige, sonst stünden Marken in Franken im Chart in Dollar.
        convertToDollars(price.francs)
        pricedAt = now()
        updateLive { it.copy(price = price, problem = null) }
        price.price
    } catch (e: MarketException) {
        Log.w("ChartCraft", "Kein Kurs", e)
        updateLive { it.copy(problem = e.problem) }
        null
    }

    private suspend fun convertToDollars(rate: Double) {
        accounts.edit(AccountKind.LIVE) { ledger ->
            val change = ledger.inDollars(rate)
            if (change != LedgerChange()) accounts.save(ledger, change)
        }
        if (accounts.convertDrawings(rate) && _state.value.mode == AccountKind.LIVE) loadDrawings()
    }

    private fun loadCandles() {
        // Ein laufender Abruf darf fertig werden, sonst käme bei langsamem Netz nie etwas an.
        if (candlesJob?.isActive == true) return
        val interval = _state.value.live.interval
        val count = liveCount
        candlesJob = viewModelScope.launch {
            val series = try {
                LoadState.Ready(market.candles(interval, count))
            } catch (e: MarketException) {
                Log.w("ChartCraft", "Kein Chart", e)
                LoadState.Error(UiMessage(e.problem.textRes), details = e.toString())
            }
            updateLive {
                // Ein schon gezeigter Chart bleibt stehen, wenn nur das Auffrischen scheitert.
                if (series is LoadState.Error && it.series is LoadState.Ready) {
                    it
                } else {
                    it.copy(series = series, hasOlder = series is LoadState.Ready && series.data.candles.size >= count)
                }
            }
        }
        viewModelScope.launch { loadPastDays() }
    }

    private suspend fun loadPastDays() = try {
        val past = market.pastDays()
        updateLive { it.copy(previousClose = past.close, keyLevels = past.levels) }
    } catch (e: MarketException) {
        // Ohne sie fehlen nur die Veränderung zum Vortag und die Marken.
        Log.w("ChartCraft", "Kein Vortag", e)
    }

    /** Holt für Aufträge und Positionen den Verlauf seit der letzten Prüfung nach. false, wenn er fehlt. */
    private suspend fun checkLive(price: Double): Boolean {
        val ledger = accounts.ledger(AccountKind.LIVE).first()
        val since = (ledger.open.map { it.checkedUntil } + ledger.pending.map { it.checkedUntil }).minOrNull() ?: return true
        val at = now()
        val history = if (at - since < GAP_MS) {
            emptyList()
        } else {
            try {
                market.spans(since)
            } catch (e: MarketException) {
                Log.w("ChartCraft", "Kein Verlauf", e)
                updateLive { it.copy(problem = e.problem) }
                return false
            }
        }
        // Während der Abfrage kann sich das Konto geändert haben, darum zählt sein Stand von jetzt.
        val change = accounts.edit(AccountKind.LIVE) { current ->
            current.follow(history + PriceSpan(at, price)).also { accounts.save(current, it) }
        }
        change.notice(AccountKind.LIVE)?.let { notice -> _state.update { it.copy(notice = notice) } }
        return true
    }

    // Replay

    private fun loadReplay() {
        _state.update {
            val next = it.copy(replay = ReplayState(zoom = it.replay.zoom, speed = it.replay.speed))
            if (it.mode == AccountKind.REPLAY) next.withoutDrawings() else next
        }
        replayJob?.cancel()
        replayJob = viewModelScope.launch {
            try {
                val candles = archive ?: content.loadBitcoin().also { archive = it }
                session = accounts.openReplay(accounts.ledger(AccountKind.REPLAY).first())
                    // Eine Kursgeschichte aus einer neueren App-Version kennt diese nicht.
                    ?.takeIf { it.dataset == BITCOIN_4H }
                val starts = candles.startRange
                updateReplay {
                    it.copy(
                        status = LoadState.Ready(Unit),
                        zoom = session?.zoom ?: it.zoom,
                        startTimes = candles.openTime(starts.first)..candles.openTime(starts.last),
                    )
                }
                showReplay()
                loadDrawings()
            } catch (e: IOException) {
                showReplayError(e)
            } catch (e: IllegalArgumentException) {
                showReplayError(e)
            } catch (e: SQLException) {
                showReplayError(e)
            }
        }
    }

    private fun showReplayError(cause: Exception) =
        updateReplay { it.copy(status = LoadState.Error(UiMessage(R.string.replay_error), details = cause.toString())) }

    private fun updateReplay(change: (ReplayState) -> ReplayState) = _state.update { it.copy(replay = change(it.replay)) }

    private fun showReplay() {
        val candles = archive ?: return
        val current = session
        updateReplay {
            if (current == null) {
                it.copy(id = null, series = null, time = null)
            } else {
                val cursor = candles.indexAt(current.currentTime)
                it.copy(
                    id = current.id,
                    series = candles.seriesUntil(cursor, it.zoom),
                    previousClose = candles.previousClose(cursor),
                    keyLevels = candles.keyLevels(cursor),
                    time = candles.closeTime(cursor),
                    isHidden = current.hidden,
                    isAtEnd = cursor == candles.candles.lastIndex,
                )
            }
        }
    }

    /** Beginnt ein neues Replay, ohne [time] an einer zufälligen, verdeckten Stelle. Das alte wird abgerechnet. */
    fun startReplay(time: Long? = null) {
        pausePlaying()
        act {
            val candles = archive ?: return@act null
            val cursor = if (time == null) {
                candles.randomStart()
            } else {
                candles.dayEnd(candles.indexAt(time).coerceIn(candles.startRange))
            }
            session = accounts.edit(AccountKind.REPLAY) { ledger ->
                accounts.startReplay(
                    ledger = ledger,
                    dataset = BITCOIN_4H,
                    timeframe = _state.value.replay.zoom.name,
                    time = candles.openTime(cursor),
                    hidden = time == null,
                    previous = session,
                    change = session?.let { ledger.settled(it, candles) } ?: LedgerChange(),
                )
            }
            _state.update { it.withClearChart() }
            showReplay()
            null
        }
    }

    /** Bilanz des laufenden Replays bis zur letzten aufgedeckten Kerze. */
    internal fun review(): ReplayReview? {
        val candles = archive ?: return null
        val replay = session ?: return null
        return _state.value.ledgerOf(AccountKind.REPLAY)?.review(replay, candles)
    }

    /** Schliesst alles, was in einem Replay noch offen ist, zu dessen letztem Kurs. */
    private fun Ledger.settled(replay: ReplaySession, candles: CandleArchive): LedgerChange {
        val cursor = candles.indexAt(replay.currentTime)
        val at = candles.closeTime(cursor)
        return LedgerChange(
            orders = pending.filter { it.replayId == replay.id }
                .map { it.copy(status = OrderStatus.CANCELLED, doneAt = at) },
            positions = open.filter { it.replayId == replay.id }
                .map { it.closed(candles.candles[cursor].close, ExitReason.END_OF_DATA, at) },
        )
    }

    fun selectZoom(zoom: Timeframe) {
        updateReplay { it.copy(zoom = zoom) }
        showReplay()
        _state.update { it.copy(sketch = null) }
        // Nur eine Ansicht. Gespeichert wird sie mit der nächsten Kerze.
        session = session?.copy(timeframe = zoom.name)
    }

    fun toggleHidden() = act {
        val next = session?.copy(hidden = !_state.value.replay.isHidden) ?: return@act null
        accounts.edit(AccountKind.REPLAY) { accounts.save(it, LedgerChange(), next) }
        session = next
        showReplay()
        null
    }

    fun step() {
        pausePlaying()
        act { reveal() }
    }

    fun togglePlaying() {
        if (_state.value.replay.isPlaying) pausePlaying() else play()
    }

    fun selectSpeed(speed: ReplaySpeed) = updateReplay { it.copy(speed = speed) }

    fun pausePlaying() {
        playJob?.cancel()
        updateReplay { it.copy(isPlaying = false) }
    }

    /**
     * Hält von selbst an, sobald etwas ausgeführt oder geschlossen wird, der Kurs eine Linie mit Glocke berührt
     * oder die Daten enden.
     */
    private fun play() {
        if (session == null || busy) return
        _state.update { it.copy(notice = null) }
        updateReplay { it.copy(isPlaying = true) }
        playJob = viewModelScope.launch {
            try {
                while (!_state.value.replay.isAtEnd) {
                    delay(SECOND_MS / _state.value.replay.speed.perSecond)
                    if (busy) continue
                    val notice = reveal()
                    if (notice != null) {
                        _state.update { it.copy(notice = notice) }
                        break
                    }
                }
            } catch (e: SQLException) {
                Log.e("ChartCraft", "Replay nicht gespeichert", e)
                show(R.string.save_error)
            }
            updateReplay { it.copy(isPlaying = false) }
        }
    }

    /**
     * Deckt eine Kerze der gewählten Zeiteinheit auf. Gerechnet wird immer in 4-Stunden-Kerzen, damit das Ergebnis
     * nicht von der Ansicht abhängt. Passiert etwas, endet der Schritt mitten im Tag.
     */
    private suspend fun reveal(): TradeNotice? {
        val candles = archive ?: return null
        val replay = session ?: return null
        val notice = accounts.edit(AccountKind.REPLAY) { reveal(it, replay, candles) }
        showReplay()
        return notice
    }

    private suspend fun reveal(before: Ledger, replay: ReplaySession, candles: CandleArchive): TradeNotice? {
        val start = candles.indexAt(replay.currentTime)
        var ledger = before
        var cursor = start
        var notice: TradeNotice? = null
        val lines = _state.value.run { drawings.filter(::isVisible) }
        while (cursor < candles.stepEnd(start, _state.value.replay.zoom) && notice == null) {
            cursor++
            val change = ledger.advance(
                candle = candles.candles[cursor],
                from = candles.openTime(cursor),
                until = candles.closeTime(cursor),
                hasGaps = true,
                replayId = replay.id,
            )
            ledger = ledger.with(change)
            // Ein ausgeführter Auftrag geht vor, dort ist mehr passiert.
            notice = change.notice(AccountKind.REPLAY)
                ?: candles.haltAt(cursor, lines)
        }
        if (cursor == start) return TradeNotice.Text(R.string.replay_end)
        val next = replay.copy(currentTime = candles.openTime(cursor))
        val changes = LedgerChange(ledger.orders - before.orders.toSet(), ledger.positions - before.positions.toSet())
        accounts.save(before, changes, next)
        session = next
        if (notice != null || changes.isEvent) _state.update { it.withoutSheet().copy(list = it.list) }
        return notice
    }

    // Aufträge

    fun openTicket(direction: Direction) {
        val current = _state.value
        val candles = current.series?.candles?.takeIf { it.isNotEmpty() } ?: return
        if (!current.canTrade) return
        if (current.isHalted(now())) return show(R.string.loss_halt_short)
        pausePlaying()
        val plan = suggestPlan(direction, candles)
        val defaults = settings.defaults.value
        val ticket = Ticket(
            direction = direction,
            stopLoss = NumberFormat.price(plan.stopLoss),
            takeProfit = NumberFormat.price(plan.takeProfit),
            leverage = leverageFor(
                direction = direction,
                entry = current.price ?: return,
                stopLoss = plan.stopLoss,
                limit = if (current.canUseLeverage) defaults.leverage else 1,
            ),
            riskShare = defaults.riskShare,
            marginShare = settings.marginShare,
        )
        openSheet { it.copy(ticket = ticket, list = null) }
    }

    /** Ein neues Blatt ersetzt ein offenes. Nur die Liste bleibt darunter offen. Zeichnen und Auswählen enden damit. */
    private fun openSheet(open: (TradeUiState) -> TradeUiState) =
        _state.update { open(it.withoutSheet().copy(list = it.list)).copy(sketch = null, selectedDrawing = null, notice = null) }

    fun openList(list: TradeList) {
        pausePlaying()
        openSheet { it.copy(list = list) }
    }

    /** Macht aus einem Trade-Plan oder einem Fibonacci Retracement ein Auftragsblatt. Gekauft wird erst mit dem Knopf dort. */
    fun openPlan(drawingId: String) {
        val current = _state.value
        val price = current.price ?: return
        if (!current.canTrade) return show(R.string.order_no_price)
        if (current.isHalted(now())) return show(R.string.loss_halt_short)
        val axis = current.axis(current.series ?: return)
        val saved = current.drawings.find { it.id == drawingId } ?: return
        val drawing = saved.toDrawing(axis::indexAt)
        val defaults = settings.defaults.value
        val leverage = if (current.canUseLeverage) defaults.leverage else 1
        val ticket = when (drawing) {
            is Drawing.Plan -> drawing.ticket(price, leverage, defaults.riskShare, settings.marginShare)
            is Drawing.FibRetracement ->
                drawing.ticket(saved.shownRatios, price, leverage, defaults.riskShare, settings.marginShare)
            else -> return
        }
        pausePlaying()
        openSheet { it.copy(ticket = ticket, list = null) }
    }

    fun changeTicket(ticket: Ticket) {
        settings.marginShare = ticket.marginShare
        _state.update { it.copy(ticket = ticket) }
    }

    /** Vom Ändern geht es zurück zur Liste, wenn es dort begann. */
    fun closeSheet() = _state.update { state ->
        val isEditing = state.edit != null || state.orderEdit != null
        state.withoutSheet().copy(list = state.list.takeIf { isEditing })
    }

    fun submit() = act {
        val ticket = _state.value.ticket ?: return@act null
        val mode = _state.value.mode
        val price = if (mode == AccountKind.LIVE) freshPrice() else _state.value.price
        if (price == null) return@act TradeNotice.Text(R.string.order_no_price)
        accounts.edit(mode) { submit(ticket, it, price) }
    }

    private suspend fun submit(ticket: Ticket, ledger: Ledger, price: Double): TradeNotice? {
        val mode = ledger.account.kind
        // Während das Blatt offen war, kann eine andere Position mit Verlust geschlossen haben.
        if (ledger.isHalted(_state.value.lossLimit, now())) return TradeNotice.Text(R.string.loss_halt_short)
        // Der Kurs kann sich seit der letzten Anzeige bewegt haben.
        val rate = _state.value.rate
        val requests = ticket.check(ledger, price, rate).requests
        if (requests.isEmpty()) return TradeNotice.Text(R.string.order_price_moved)
        val replay = session.takeIf { mode == AccountKind.REPLAY }
        val at = if (replay == null) now() else _state.value.replay.time ?: return null
        val id = accounts.place(ledger, requests, price, at, replay?.id, rate.takeIf { mode == AccountKind.LIVE })
            ?: return TradeNotice.Text(R.string.order_no_money)
        closeSheet()
        return when {
            requests.size > 1 -> TradeNotice.Done(R.string.scaled_waiting)
            requests.single().trigger == null -> TradeNotice.Done(R.string.order_done, id)
            else -> TradeNotice.Done(R.string.order_waiting)
        }
    }

    fun cancelOrders(kind: AccountKind, orderIds: List<String>) = act {
        val at = timeOf(kind) ?: return@act null
        accounts.edit(kind) { ledger ->
            val orders = ledger.pending.filter { it.id in orderIds }
            if (orders.isEmpty()) return@edit TradeNotice.Text(R.string.order_gone)
            accounts.save(ledger, LedgerChange(orders.map { it.copy(status = OrderStatus.CANCELLED, doneAt = at) }))
            _state.update { it.copy(orderEdit = null) }
            TradeNotice.Cancelled(orders)
        }
    }

    /** Zeigt den wartenden Auftrag im Chart, damit er sich dort verschieben lässt. */
    fun editOrder(kind: AccountKind, orderId: String) {
        selectMode(kind)
        pausePlaying()
        val order = _state.value.ledgerOf(kind)?.pending?.find { it.id == orderId } ?: return
        openSheet { it.copy(orderEdit = order.toEdit()) }
    }

    fun changeOrderEdit(edit: OrderEdit) = _state.update { it.copy(orderEdit = edit) }

    fun saveOrderEdit() = act {
        val edit = _state.value.orderEdit ?: return@act null
        val mode = _state.value.mode
        val price = if (mode == AccountKind.LIVE) freshPrice() else _state.value.price
        // Live kann der Kurs den Auftrag inzwischen erreicht haben.
        if (price == null || (mode == AccountKind.LIVE && !checkLive(price))) {
            return@act TradeNotice.Text(R.string.order_no_price)
        }
        val at = timeOf(mode) ?: return@act null
        val rate = _state.value.rate
        accounts.edit(mode) { ledger ->
            val order = ledger.pending.find { it.id == edit.orderId } ?: return@edit TradeNotice.Text(R.string.order_gone)
            val request = edit.check(order, ledger, price, rate).request
                ?: return@edit TradeNotice.Text(R.string.order_price_moved)
            val change = ledger.changeOrder(order, request, price, at, rate.takeIf { mode == AccountKind.LIVE })
                ?: return@edit TradeNotice.Text(R.string.order_no_money)
            accounts.save(ledger, change)
            closeSheet()
            TradeNotice.Done(R.string.order_edit_saved)
        }
    }

    /** Holt die zuletzt gelöschten Aufträge zurück, sofern ihr Geld noch frei ist. */
    fun restoreOrders() {
        val orders = (_state.value.notice as? TradeNotice.Cancelled)?.orders ?: return
        act {
            val kind = AccountKind.entries.find { accounts.ledger(it).first().account.id == orders.first().accountId }
                ?: return@act TradeNotice.Text(R.string.order_not_restored)
            accounts.edit(kind) { ledger ->
                if (ledger.available < orders.sumOf { it.reserved }) return@edit TradeNotice.Text(R.string.order_not_restored)
                accounts.save(ledger, LedgerChange(orders))
                TradeNotice.Done(R.string.order_restored)
            }
        }
    }

    /**
     * Schliesst die Position zum aktuellen Kurs oder mit [share] unter 1 nur einen Teil davon. Live zählt vorher, ob
     * inzwischen eine Marke erreicht wurde.
     */
    fun closePosition(kind: AccountKind, positionId: String, share: Double = 1.0) = act {
        val price = if (kind == AccountKind.LIVE) freshPrice() else _state.value.priceOf(kind)
        if (price == null || (kind == AccountKind.LIVE && !checkLive(price))) {
            return@act TradeNotice.Text(R.string.order_no_price)
        }
        val at = timeOf(kind) ?: return@act null
        accounts.edit(kind) { ledger ->
            val parts = ledger.partsOf(positionId)
            if (parts.isEmpty()) return@edit TradeNotice.Text(R.string.order_already_closed)
            val change = LedgerChange(
                positions = parts.flatMap {
                    if (share < 1) {
                        ledger.closePart(it, share, price, at).positions
                    } else {
                        listOf(it.closed(price, ExitReason.MANUAL, at))
                    }
                },
            )
            accounts.save(ledger, change)
            _state.update { it.copy(edit = null) }
            change.notice(kind)
        }
    }

    /** Zeigt die Position im Chart, damit sich ihre Marken dort ziehen lassen. */
    fun editPosition(kind: AccountKind, positionId: String) {
        selectMode(kind)
        pausePlaying()
        val position = _state.value.ledgerOf(kind)?.running?.find { it.id == positionId } ?: return
        val edit = PositionEdit(
            positionId = positionId,
            stopLoss = position.stopLoss?.let(NumberFormat::price).orEmpty(),
            takeProfit = position.takeProfit?.let(NumberFormat::price).orEmpty(),
        )
        openSheet { it.copy(edit = edit) }
    }

    fun changeEdit(edit: PositionEdit) = _state.update { it.copy(edit = edit) }

    fun saveEdit() = act {
        val edit = _state.value.edit ?: return@act null
        val mode = _state.value.mode
        val price = (if (mode == AccountKind.LIVE) freshPrice() else _state.value.price)
            ?: return@act TradeNotice.Text(R.string.order_no_price)
        if (mode == AccountKind.LIVE && !checkLive(price)) return@act TradeNotice.Text(R.string.order_no_price)
        accounts.edit(mode) { ledger ->
            val parts = ledger.partsOf(edit.positionId)
            if (parts.isEmpty()) return@edit TradeNotice.Text(R.string.order_already_closed)
            val changed = parts.map {
                it.copy(
                    stopLoss = NumberFormat.parsePrice(edit.stopLoss),
                    takeProfit = NumberFormat.parsePrice(edit.takeProfit),
                )
            }
            if (changed.any { !it.marks.isValidAt(price) }) return@edit TradeNotice.Text(R.string.order_price_moved)
            accounts.save(ledger, LedgerChange(positions = changed))
            closeSheet()
            TradeNotice.Done(R.string.marks_saved)
        }
    }

    /** Eine im Chart gezogene Marke schreibt ihren Preis ins offene Blatt. */
    fun dragLine(kind: PriceLineKind, price: Double) {
        val text = NumberFormat.price(price)
        _state.update { current ->
            val ticket = current.ticket?.let {
                when (kind) {
                    PriceLineKind.ENTRY -> when (val scaled = it.scaled) {
                        null -> it.copy(trigger = text)
                        else -> it.copy(scaled = scaled.copy(from = text))
                    }
                    PriceLineKind.LAST_ENTRY -> it.copy(scaled = it.scaled?.copy(to = text))
                    PriceLineKind.STOP_LOSS -> it.copy(stopLoss = text)
                    PriceLineKind.TAKE_PROFIT -> it.copy(takeProfit = text)
                    PriceLineKind.LIQUIDATION, PriceLineKind.ORDER, PriceLineKind.ALERT -> it
                }
            }
            val edit = current.edit?.let {
                when (kind) {
                    PriceLineKind.STOP_LOSS -> it.copy(stopLoss = text)
                    PriceLineKind.TAKE_PROFIT -> it.copy(takeProfit = text)
                    else -> it
                }
            }
            val orderEdit = current.orderEdit?.let {
                when (kind) {
                    PriceLineKind.ENTRY -> it.copy(trigger = text)
                    PriceLineKind.STOP_LOSS -> it.copy(stopLoss = text)
                    PriceLineKind.TAKE_PROFIT -> it.copy(takeProfit = text)
                    else -> it
                }
            }
            current.copy(ticket = ticket, edit = edit, orderEdit = orderEdit)
        }
    }

    // Konto

    fun deposit(kind: AccountKind, amount: Double) = act {
        accounts.edit(kind) { accounts.deposit(it, amount) }
        TradeNotice.Done(R.string.deposit_done)
    }

    fun restart(kind: AccountKind) = act {
        pausePlaying()
        accounts.edit(kind) { accounts.restart(it) }
        TradeNotice.Done(R.string.restart_done)
    }

    /** Wartet nicht auf andere Aktionen, sonst ginge ein Eintrag verloren. Die Reihenfolge bleibt trotzdem gleich. */
    fun saveNote(positionId: String, entry: JournalEntry) {
        viewModelScope.launch {
            try {
                noteLock.withLock { accounts.saveNote(positionId, entry) }
            } catch (e: SQLException) {
                Log.e("ChartCraft", "Journal nicht gespeichert", e)
                show(R.string.save_error)
            }
        }
    }

    /** Kursverlauf rund um einen Trade. null, wenn es zu ihm keinen gibt. */
    suspend fun reviewSeries(position: Position): LoadState<PriceSeries>? {
        if (position.isExercise || position.isInFrancs) return null
        return try {
            if (position.replayId == null) {
                val end = position.closedAt ?: now()
                val interval = intervalFor(position.openedAt, end)
                val period = interval.around(position.openedAt, end)
                LoadState.Ready(market.candlesBetween(interval, period.first, period.last))
            } else {
                // Erst danach ist bekannt, ob sein Replay noch läuft und wie weit es aufgedeckt ist.
                prepareReplay()
                replayJob?.join()
                val candles = archive ?: return LoadState.Error(UiMessage(R.string.replay_error))
                val running = session?.takeIf { it.id == position.replayId }
                LoadState.Ready(candles.around(position, running?.let { candles.indexAt(it.currentTime) }))
            }
        } catch (e: MarketException) {
            Log.w("ChartCraft", "Kein Chart zum Trade", e)
            LoadState.Error(UiMessage(e.problem.textRes), details = e.toString())
        }
    }

    // Zeichnen

    fun toggleIndicator(indicator: Indicator) {
        chartSettings.indicators = chartSettings.indicators.toggled(indicator)
        _state.update { it.copy(indicators = chartSettings.indicators) }
    }

    fun changeIndicator(indicator: Indicator, settings: IndicatorSettings) {
        chartSettings.setIndicator(indicator, settings)
        _state.update { it.copy(indicatorSettings = chartSettings.indicatorSettings) }
    }

    fun selectTool(tool: DrawingTool?) = _state.update {
        it.copy(
            sketch = tool?.let { chosen -> Sketch(chosen) },
            sketchStyle = tool?.let(::startStyle) ?: it.sketchStyle,
            selectedDrawing = null,
            ticket = null,
            edit = null,
            // Wer zeichnet, will auch sehen, was schon da ist.
            hidesDrawings = it.hidesDrawings && tool == null,
        )
    }

    private fun startStyle(tool: DrawingTool): DrawingStyle = chartSettings.styleOf(tool) ?: tool.factoryStyle

    fun changeBar(bar: DrawingBar) {
        chartSettings.bar = bar
        _state.update { it.copy(bar = bar) }
    }

    fun nextMagnet() = setMagnet(chartSettings.magnet.next())

    fun setMagnet(magnet: Magnet) {
        chartSettings.magnet = magnet
        _state.update { it.copy(magnet = magnet) }
    }

    /** Setzt den nächsten Punkt. Der letzte schliesst die Zeichnung ab und wählt sie aus. */
    fun placePoint(at: Anchor) {
        val current = _state.value
        val sketch = current.sketch ?: return
        val series = current.series ?: return
        val tapped = sketch.points + at
        if (tapped.size < sketch.tool.taps) {
            _state.update { it.copy(sketch = sketch.copy(points = tapped)) }
            return
        }
        val points = sketch.tool.completed(tapped)
        // Ergeben die Punkte keine Zeichnung, bleiben die ersten stehen und der letzte lässt sich neu wählen.
        if (sketch.tool.create("", points) == null) return
        val axis = current.axis(series)
        val times = points.map { TimePoint(axis.timeAt(it.index), it.price) }
        val drawing = accounts.newDrawing(drawingKey(), sketch.tool, times, chartSettings.styleOf(sketch.tool))
        change(DrawingStep(before = null, after = drawing))
        _state.update {
            if (it.bar.keepsTool) {
                it.copy(sketch = Sketch(sketch.tool))
            } else {
                it.copy(sketch = null, selectedDrawing = drawing.id)
            }
        }
    }

    /** Zieht eine waagrechte Linie bei einem eingetippten Kurs. So geht Zeichnen auch ohne Finger im Chart. */
    fun addLine(price: Double) {
        val time = _state.value.series?.times?.lastOrNull() ?: return
        val tool = DrawingTool.HORIZONTAL_LINE
        val drawing = accounts.newDrawing(drawingKey(), tool, listOf(TimePoint(time, price)), chartSettings.styleOf(tool))
        change(DrawingStep(before = null, after = drawing))
    }

    fun removeLastPoint() = _state.update { state ->
        state.copy(sketch = state.sketch?.let { it.copy(points = it.points.dropLast(1)) })
    }

    fun selectDrawing(id: String?) = _state.update { it.copy(selectedDrawing = id) }

    fun moveDrawing(id: String, points: List<Anchor>) {
        val current = _state.value
        val before = current.drawings.find { it.id == id } ?: return
        val axis = current.axis(current.series ?: return)
        change(DrawingStep(before, before.movedTo(points, axis::indexAt, axis::timeAt)))
    }

    /** Ändert Aussehen, Text, Sperre oder Sichtbarkeit. */
    fun changeDrawing(changed: SavedDrawing) {
        val before = _state.value.drawings.find { it.id == changed.id } ?: return
        if (changed == before) return
        change(DrawingStep(before, changed))
        if (changed.hidden) _state.update { it.copy(selectedDrawing = null) }
        if (changed.haltsReplay != before.haltsReplay) {
            val textRes = if (changed.haltsReplay) R.string.halt_on_done else R.string.halt_off_done
            _state.update { it.copy(notice = TradeNotice.Done(textRes)) }
        }
    }

    /** Die Kopie liegt etwas daneben, sonst sähe man sie nicht. */
    fun duplicateDrawing(id: String) {
        val current = _state.value
        val source = current.drawings.find { it.id == id } ?: return
        val series = current.series ?: return
        val axis = current.axis(series)
        val shift = averageTrueRange(series.candles.takeLast(COPY_RANGE))
        val moved = source.toDrawing(axis::indexAt)?.movedBy(COPY_CANDLES, shift, series.candles.size) ?: return
        val copy = accounts.copyOf(source).movedTo(moved.points, axis::indexAt, axis::timeAt)
        change(DrawingStep(before = null, after = copy))
        _state.update { it.copy(selectedDrawing = copy.id) }
    }

    /** null gilt wieder die Vorgabe der App. */
    fun setStandard(tool: DrawingTool, style: DrawingStyle?) {
        chartSettings.setStyle(tool, style)
        val textRes = if (style == null) R.string.style_factory_done else R.string.style_standard_done
        _state.update { it.copy(notice = TradeNotice.Done(textRes)) }
    }

    fun hideDrawings(hides: Boolean) = _state.update { it.copy(hidesDrawings = hides, selectedDrawing = null) }

    fun deleteDrawing(id: String) {
        val before = _state.value.drawings.find { it.id == id && !it.locked } ?: return
        change(DrawingStep(before, after = null))
        _state.update { it.copy(selectedDrawing = null) }
    }

    fun undoDrawing() {
        val step = _state.value.history.done.lastOrNull() ?: return
        apply(step.reversed) { it.undo() }
    }

    fun redoDrawing() {
        val step = _state.value.history.undone.lastOrNull() ?: return
        apply(step) { it.redo() }
    }

    private fun change(step: DrawingStep) = apply(step) { it.add(step) }

    /** Zuerst auf dem Bildschirm, dann auf dem Gerät. Die Reihenfolge bleibt auch bei schnellen Änderungen gleich. */
    private fun apply(step: DrawingStep, history: (DrawingHistory) -> DrawingHistory) {
        val key = drawingKey()
        _state.update {
            val drawings = it.drawings.with(step)
            val selected = it.selectedDrawing?.takeIf { id -> drawings.any { drawing -> drawing.id == id } }
            it.copy(drawings = drawings, history = history(it.history), selectedDrawing = selected)
        }
        viewModelScope.launch {
            try {
                drawingLock.withLock {
                    if (step.after != null) {
                        accounts.saveDrawing(step.after)
                    } else if (step.before != null) {
                        accounts.removeDrawing(step.before.id)
                    }
                }
            } catch (e: SQLException) {
                Log.e("ChartCraft", "Zeichnung nicht gespeichert", e)
                _state.update { it.copy(notice = TradeNotice.Text(R.string.save_error), history = DrawingHistory()) }
                // Der Bildschirm zeigt wieder, was wirklich gespeichert ist.
                if (key == drawingKey()) loadDrawings()
            }
        }
    }

    private fun drawingKey(): String? = session?.id.takeIf { _state.value.mode == AccountKind.REPLAY }

    private fun loadDrawings() {
        val mode = _state.value.mode
        if (mode == AccountKind.REPLAY && session == null) return
        viewModelScope.launch {
            try {
                // Zeichnungen in Franken warten auf den ersten Kurs, erst dann lassen sie sich umrechnen.
                val drawings = accounts.drawings(drawingKey()).filter { mode == AccountKind.REPLAY || it.inDollars }
                _state.update { if (it.mode == mode) it.copy(drawings = drawings) else it }
            } catch (e: SQLException) {
                // Der Chart bleibt auch ohne Zeichnungen brauchbar.
                Log.e("ChartCraft", "Zeichnungen nicht geladen", e)
            }
        }
    }

    // Gemeinsames

    fun dismissNotice() = _state.update { it.copy(notice = it.nextNotice, nextNotice = null) }

    private fun show(textRes: Int) = _state.update { it.copy(notice = TradeNotice.Text(textRes)) }

    private fun timeOf(kind: AccountKind): Long? = if (kind == AccountKind.LIVE) now() else _state.value.replay.time

    private fun act(block: suspend () -> TradeNotice?) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            val notice = try {
                block()
            } catch (e: SQLException) {
                Log.e("ChartCraft", "Konto nicht gespeichert", e)
                TradeNotice.Text(R.string.save_error)
            } finally {
                busy = false
            }
            _state.update { it.copy(notice = notice) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (checkNotNull(this[APPLICATION_KEY]) as ChartCraftApplication).container
                TradeViewModel(
                    container.market,
                    container.content,
                    container.accounts,
                    container.accountSettings,
                    container.simulatorSettings,
                    container.appSettings,
                    container.lastBackup,
                    container.mood,
                    container.alerts,
                    container.scheduleAlerts,
                )
            }
        }
    }
}
