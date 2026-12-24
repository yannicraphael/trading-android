package ch.privat.chartcraft.feature.progress

import android.database.SQLException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.privat.chartcraft.ChartCraftApplication
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.SimRepository
import ch.privat.chartcraft.data.user.SimRun
import ch.privat.chartcraft.data.user.result
import ch.privat.chartcraft.data.user.sumOfResults
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.UiMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** [sum] ist null, solange es keinen abgeschlossenen Trade gibt. */
data class SimulatorStats(val trades: Int, val sum: Double?)

/** Wiederholte Übungen zählen nicht, weil der Verlauf schon bekannt war. */
internal fun statsOf(runs: List<SimRun>): SimulatorStats {
    val trades = runs.filterNot { it.session.isRepeat }.flatMap { it.trades }.filter { it.result != null }
    return SimulatorStats(trades.size, trades.sumOfResults())
}

class SimulatorStatsViewModel(simulator: SimRepository) : ViewModel() {

    private val _state = MutableStateFlow<LoadState<SimulatorStats>>(LoadState.Loading)
    val state: StateFlow<LoadState<SimulatorStats>> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                simulator.runs.collect { _state.value = LoadState.Ready(statsOf(it)) }
            } catch (e: SQLException) {
                _state.value = LoadState.Error(UiMessage(R.string.progress_error), details = e.toString())
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[APPLICATION_KEY]) as ChartCraftApplication
                SimulatorStatsViewModel(application.container.simulator)
            }
        }
    }
}
