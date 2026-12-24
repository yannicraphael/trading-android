package ch.privat.chartcraft.feature.progress

import android.database.SQLException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.privat.chartcraft.ChartCraftApplication
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.ContentRepository
import ch.privat.chartcraft.data.content.Scenario
import ch.privat.chartcraft.data.user.SimRepository
import ch.privat.chartcraft.data.user.SimRun
import ch.privat.chartcraft.domain.ClosedTrade
import ch.privat.chartcraft.domain.TradeStats
import ch.privat.chartcraft.domain.tradeStats
import ch.privat.chartcraft.feature.simulator.review
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.UiMessage
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Wiederholte Übungen zählen nicht, weil der Verlauf schon bekannt war. Das Ergebnis ist null, solange es
 * keinen abgeschlossenen Trade gibt.
 */
internal fun statsOf(runs: List<SimRun>, scenarios: List<Scenario>): TradeStats? {
    val byId = scenarios.associateBy { it.id }
    val trades = runs.filterNot { it.session.isRepeat }.flatMap { run ->
        val scenario = byId[run.session.scenarioId] ?: return@flatMap emptyList()
        val candles = scenario.candles()
        run.trades.mapNotNull { it.review(scenario, candles) }.map { ClosedTrade(it.result, it.fees, it.isClean) }
    }
    return tradeStats(trades)
}

class SimulatorStatsViewModel(content: ContentRepository, simulator: SimRepository) : ViewModel() {

    private val _state = MutableStateFlow<LoadState<TradeStats?>>(LoadState.Loading)
    val state: StateFlow<LoadState<TradeStats?>> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.value = try {
                val scenarios = content.loadScenarios()
                simulator.runs.collect { _state.value = LoadState.Ready(statsOf(it, scenarios)) }
                return@launch
            } catch (e: IOException) {
                loadError(e)
            } catch (e: IllegalArgumentException) {
                loadError(e)
            } catch (e: SQLException) {
                loadError(e)
            }
        }
    }

    private fun loadError(cause: Exception) =
        LoadState.Error(UiMessage(R.string.simulator_stats_error), details = cause.toString())

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[APPLICATION_KEY]) as ChartCraftApplication
                SimulatorStatsViewModel(application.container.content, application.container.simulator)
            }
        }
    }
}
