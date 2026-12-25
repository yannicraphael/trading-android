package ch.privat.chartcraft.feature.demo

import android.database.SQLException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.privat.chartcraft.ChartCraftApplication
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.market.ChartRange
import ch.privat.chartcraft.data.market.LivePrice
import ch.privat.chartcraft.data.market.MarketException
import ch.privat.chartcraft.data.market.MarketRepository
import ch.privat.chartcraft.data.market.MarketSource
import ch.privat.chartcraft.data.user.AccountRepository
import ch.privat.chartcraft.data.user.AccountSettings
import ch.privat.chartcraft.data.user.LedgerChange
import ch.privat.chartcraft.data.user.OrderRequest
import ch.privat.chartcraft.data.user.SimulatorSettings
import ch.privat.chartcraft.data.user.closed
import ch.privat.chartcraft.data.user.follow
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.OrderType
import ch.privat.chartcraft.domain.PriceSpan
import ch.privat.chartcraft.domain.TradePlan
import ch.privat.chartcraft.domain.isValidAt
import ch.privat.chartcraft.domain.sizeForRisk
import ch.privat.chartcraft.domain.toggled
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.UiMessage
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

/** CoinGecko erlaubt ohne Schlüssel nur rund fünf Abrufe pro Minute. */
private const val COINGECKO_PAUSE_MS = 60_000L
private const val BITPANDA_PAUSE_MS = 10_000L

/** Mit einem älteren Kurs wird nicht gehandelt. */
private const val MAX_PRICE_AGE_MS = 90_000L

/** Nach einer kurzen Pause genügt der aktuelle Kurs, danach wird der Verlauf nachgeladen. */
private const val GAP_MS = 2 * 60_000L

class DemoViewModel(
    private val market: MarketRepository,
    private val demo: AccountRepository,
    private val settings: AccountSettings,
    private val chartSettings: SimulatorSettings,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _state = MutableStateFlow(
        DemoUiState(
            source = market.source.value,
            keyLost = market.keyLost.value,
            riskShare = settings.riskShare,
            indicators = chartSettings.indicators,
        ),
    )
    val state: StateFlow<DemoUiState> = _state.asStateFlow()

    private val live = demo.ledger(AccountKind.LIVE)

    private var ledgerJob: Job? = null
    private var watchJob: Job? = null
    private var candlesJob: Job? = null

    /** Zeitpunkt, zu dem [LivePrice] zuletzt abgefragt wurde. */
    private var pricedAt = 0L

    /** Sperrt weitere Aktionen, solange gespeichert wird. So zählt ein Doppeltipp nur einmal. */
    private var busy = false

    init {
        loadLedger()
        viewModelScope.launch {
            market.source.drop(1).collect { source ->
                _state.update {
                    it.copy(
                        source = source,
                        keyLost = market.keyLost.value,
                        price = null,
                        problem = null,
                        candles = LoadState.Loading,
                    )
                }
                pricedAt = 0
            }
        }
    }

    fun loadLedger() {
        ledgerJob?.cancel()
        _state.update { it.copy(ledger = LoadState.Loading) }
        ledgerJob = viewModelScope.launch {
            try {
                combine(live, demo.ledger(AccountKind.REPLAY), ::Pair).collect { (ledger, replay) ->
                    _state.update { it.copy(ledger = LoadState.Ready(ledger), replay = replay) }
                }
            } catch (e: SQLException) {
                val error = LoadState.Error(UiMessage(R.string.demo_error), details = e.toString())
                _state.update { it.copy(ledger = error) }
            }
        }
    }

    /** Hält den Kurs aktuell, solange der Screen zu sehen ist. */
    fun watch() {
        // Indikatoren und Risiko lassen sich auch im Simulator ändern.
        _state.update { it.copy(indicators = chartSettings.indicators, riskShare = settings.riskShare) }
        watchJob?.cancel()
        watchJob = viewModelScope.launch {
            while (true) {
                refresh()
                delay(if (market.source.value == MarketSource.BITPANDA) BITPANDA_PAUSE_MS else COINGECKO_PAUSE_MS)
            }
        }
    }

    fun pause() {
        watchJob?.cancel()
    }

    /** Fragt sofort nochmals ab, zum Beispiel nach einem Fehler. */
    fun retry() = watch()

    fun selectRange(range: ChartRange) {
        if (range == _state.value.range) return
        _state.update { it.copy(range = range, candles = LoadState.Loading) }
        loadCandles()
    }

    fun toggleIndicator(indicator: Indicator) {
        chartSettings.indicators = chartSettings.indicators.toggled(indicator)
        _state.update { it.copy(indicators = chartSettings.indicators) }
    }

    fun selectRisk(share: Double) {
        settings.riskShare = share
        _state.update { it.copy(riskShare = share) }
    }

    fun open(plan: TradePlan) = act {
        val price = freshPrice() ?: return@act R.string.order_no_price
        if (!plan.isValidAt(price)) return@act R.string.order_price_moved
        val ledger = live.first()
        val quantity = sizeForRisk(ledger.balance * settings.riskShare, price, plan.stopLoss, ledger.available)
        val request = OrderRequest(
            type = OrderType.MARKET,
            direction = plan.direction,
            quantity = quantity,
            stopLoss = plan.stopLoss,
            takeProfit = plan.takeProfit,
        )
        val opened = demo.place(ledger, request, price)
        if (opened) R.string.order_done else R.string.order_no_money
    }

    /** Vorher zählt, ob SL oder TP inzwischen erreicht wurde. */
    fun close(tradeId: String) = act {
        val price = freshPrice() ?: return@act R.string.order_no_price
        if (!checkPositions(price)) return@act R.string.order_no_price
        val ledger = live.first()
        val trade = ledger.open.find { it.id == tradeId } ?: return@act R.string.order_already_closed
        demo.save(ledger, LedgerChange(positions = listOf(trade.closed(price, ExitReason.MANUAL, now()))))
        R.string.order_closed
    }

    fun dismissNotice() = _state.update { it.copy(notice = null) }

    private fun act(block: suspend () -> Int) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            val notice = try {
                block()
            } catch (e: SQLException) {
                Log.e("ChartCraft", "Demokonto nicht gespeichert", e)
                R.string.save_error
            } finally {
                busy = false
            }
            _state.update { it.copy(notice = notice) }
        }
    }

    private suspend fun refresh() {
        val price = loadPrice() ?: return
        loadCandles()
        try {
            checkPositions(price)
        } catch (e: SQLException) {
            Log.e("ChartCraft", "Demokonto nicht gespeichert", e)
            _state.update { it.copy(notice = R.string.save_error) }
        }
    }

    private suspend fun freshPrice(): Double? =
        _state.value.price?.price?.takeIf { now() - pricedAt < MAX_PRICE_AGE_MS } ?: loadPrice()

    private suspend fun loadPrice(): Double? = try {
        val price = market.price()
        pricedAt = now()
        _state.update { it.copy(price = price, problem = null) }
        price.price
    } catch (e: MarketException) {
        Log.w("ChartCraft", "Kein Kurs", e)
        _state.update { it.copy(problem = e.problem) }
        null
    }

    private fun loadCandles() {
        candlesJob?.cancel()
        val range = _state.value.range
        candlesJob = viewModelScope.launch {
            val candles = try {
                LoadState.Ready(market.candles(range).candles)
            } catch (e: MarketException) {
                Log.w("ChartCraft", "Kein Chart", e)
                LoadState.Error(UiMessage(e.problem.textRes), details = e.toString())
            }
            _state.update {
                // Ein schon gezeigter Chart bleibt stehen, wenn nur das Auffrischen scheitert.
                if (candles is LoadState.Error && it.candles is LoadState.Ready) it else it.copy(candles = candles)
            }
        }
    }

    /** Schliesst Positionen, die SL oder TP erreicht haben. false, wenn der Verlauf dafür fehlt. */
    private suspend fun checkPositions(price: Double): Boolean {
        val ledger = live.first()
        val open = ledger.open
        if (open.isEmpty()) return true
        val at = now()
        val since = open.minOf { it.checkedUntil }
        val history = if (at - since < GAP_MS) {
            emptyList()
        } else {
            try {
                market.spans(since)
            } catch (e: MarketException) {
                Log.w("ChartCraft", "Kein Verlauf", e)
                _state.update { it.copy(problem = e.problem) }
                return false
            }
        }
        val change = ledger.follow(history + PriceSpan(at, price))
        demo.save(ledger, change)
        if (change.closed.isNotEmpty()) _state.update { it.copy(notice = R.string.order_exit_reached) }
        return true
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (checkNotNull(this[APPLICATION_KEY]) as ChartCraftApplication).container
                DemoViewModel(
                    container.market,
                    container.accounts,
                    container.accountSettings,
                    container.simulatorSettings,
                )
            }
        }
    }
}
