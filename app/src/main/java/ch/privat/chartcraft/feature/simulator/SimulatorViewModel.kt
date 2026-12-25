package ch.privat.chartcraft.feature.simulator

import android.database.SQLException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.privat.chartcraft.ChartCraftApplication
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.ContentRepository
import ch.privat.chartcraft.data.content.Scenario
import ch.privat.chartcraft.data.user.AccountRepository
import ch.privat.chartcraft.data.user.AccountSettings
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.SimRepository
import ch.privat.chartcraft.data.user.SimRun
import ch.privat.chartcraft.data.user.SimulatorSettings
import ch.privat.chartcraft.data.user.result
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.IndicatorSettings
import ch.privat.chartcraft.domain.TradePlan
import ch.privat.chartcraft.domain.isValidAt
import ch.privat.chartcraft.domain.snapToExtreme
import ch.privat.chartcraft.domain.toggled
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.UiMessage
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Kontostand und gewähltes Risiko pro Trade. */
data class Stake(val balance: Double, val riskShare: Double)

/** Gehört zur Activity, damit die untere Leiste weiss, ob eine Übung läuft. */
class SimulatorViewModel(
    private val content: ContentRepository,
    private val repository: SimRepository,
    private val settings: SimulatorSettings,
    private val accounts: AccountRepository,
    private val accountSettings: AccountSettings,
) : ViewModel() {

    private val _state = MutableStateFlow<LoadState<SimulatorUiState>>(LoadState.Loading)
    val state: StateFlow<LoadState<SimulatorUiState>> = _state.asStateFlow()

    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    private val _stake = MutableStateFlow<Stake?>(null)

    /** Null, solange das Replay-Konto noch lädt. */
    val stake: StateFlow<Stake?> = _stake.asStateFlow()

    private var scenarios = emptyList<Scenario>()
    private var cards = emptyList<CardLink>()
    private var runs = emptyList<SimRun>()
    private var booked = emptyMap<String, Position>()
    private var ledger: Ledger? = null
    private var active: ActiveExercise? = null
    private var review: SimulatorUiState.Review? = null

    /** Sperrt weitere Aktionen, solange gespeichert wird. So deckt jeder Tipp genau eine Kerze auf. */
    private var busy = false
    private var job: Job? = null

    init {
        load()
    }

    fun load() {
        job?.cancel()
        _state.value = LoadState.Loading
        job = viewModelScope.launch {
            try {
                cards = content.loadCards().map { CardLink(it.id, it.title) }
                scenarios = content.loadScenarios()
                combine(
                    repository.runs,
                    accounts.exercisePositions,
                    accounts.ledger(AccountKind.REPLAY),
                    ::Triple,
                ).collect { (all, trades, account) ->
                    runs = all
                    booked = trades
                    ledger = account
                    showState()
                }
            } catch (e: IOException) {
                showLoadError(e)
            } catch (e: IllegalArgumentException) {
                showLoadError(e)
            } catch (e: SQLException) {
                showLoadError(e)
            }
        }
    }

    /** Führt die Übung weiter, zeigt ihre Auswertung oder beginnt sie. */
    fun open(scenarioId: String) {
        val scenario = scenarios.find { it.id == scenarioId } ?: return
        val own = runs.filter { it.session.scenarioId == scenarioId }
        val open = own.lastOrNull { it.session.finishedAt == null }
        val finished = own.lastOrNull()
        save {
            when {
                open != null -> resume(scenario, open)
                finished != null -> showReview(scenario, finished)
                else -> resume(scenario, repository.start(scenario.id, scenario.start))
            }
        }
    }

    fun repeat(scenarioId: String) {
        val scenario = scenarios.find { it.id == scenarioId } ?: return
        save {
            resume(scenario, repository.start(scenario.id, scenario.start))
            review = null
        }
    }

    private suspend fun resume(scenario: Scenario, run: SimRun) {
        val drawings = repository.drawings(run.session.id)
        active = ActiveExercise(scenario, scenario.candles(), run, drawings)
    }

    private suspend fun showReview(scenario: Scenario, run: SimRun) {
        val drawings = repository.drawings(run.session.id)
        review = reviewOf(scenario, scenario.candles(), run, drawings, cards, booked)
    }

    /** Deckt eine Kerze auf. [close] schliesst den offenen Trade zu ihrer Eröffnung. */
    fun reveal(close: Boolean = false) {
        val exercise = active ?: return
        if (!exercise.isFinished) save { reveal(exercise, close) }
    }

    /** Deckt bis zu [count] Kerzen auf und hält an, sobald ein Trade beginnt oder endet. */
    fun revealMany(count: Int) {
        if (active?.isFinished != false) return
        save {
            for (i in 1..count) if (reveal(active ?: break, close = false)) break
        }
    }

    /** Speichert jede Kerze einzeln, damit bei einem Fehler nichts verloren geht. true = anhalten. */
    private suspend fun reveal(exercise: ActiveExercise, close: Boolean): Boolean {
        val step = exercise.nextStep(close)
        // Bei einer Wiederholung ist der Verlauf schon bekannt, darum kommt sie nicht ins Replay-Konto.
        val booking = step.trade?.takeUnless { exercise.run.session.isRepeat }
            ?.let { accounts.bookingFor(it, exercise.scenario.id, accountSettings.exerciseRisk) }
        val session = repository.reveal(exercise.run.session, step.finished, step.trade, booking)
        val run = step.trade?.let(exercise.run::replacing) ?: exercise.run
        active = exercise.copy(run = run.copy(session = session), notice = step.notice?.withMoney(booking?.result))
        return exercise.stopsAfter(step)
    }

    private fun Notice.withMoney(money: Double?): Notice = if (this is Notice.Closed) copy(money = money) else this

    fun selectRisk(share: Double) {
        accountSettings.exerciseRisk = share
        showState()
    }

    fun toggleIndicator(indicator: Indicator) {
        settings.indicators = settings.indicators.toggled(indicator)
        showState()
    }

    fun changeIndicator(indicator: Indicator, changed: IndicatorSettings) {
        settings.setIndicator(indicator, changed)
        showState()
    }

    fun order(plan: TradePlan, checked: Set<String>) {
        val exercise = active ?: return
        if (exercise.isFinished || exercise.current != null || !plan.isValidAt(exercise.visible.last().close)) return
        save {
            val trade = repository.order(exercise.run.session, plan, checked)
            active = exercise.copy(run = exercise.run.replacing(trade), notice = null)
        }
    }

    fun selectTool(tool: DrawingTool?) = edit { it.copy(sketch = tool?.let { chosen -> Sketch(chosen) }) }

    fun tapChart(at: Anchor, snap: Boolean) {
        val exercise = active ?: return
        val sketch = exercise.sketch ?: return
        val point = if (snap) snapToExtreme(at, exercise.visible) else at
        val points = sketch.points + point
        if (points.size < sketch.tool.points) {
            edit { it.copy(sketch = sketch.copy(points = points)) }
            return
        }
        save {
            val drawing = repository.draw(exercise.run.session.id, sketch.tool, points)
            // Ergeben die Punkte keine Zeichnung, bleiben die ersten stehen und der letzte lässt sich neu wählen.
            if (drawing != null) active = exercise.copy(drawings = exercise.drawings + drawing, sketch = null)
        }
    }

    /** Nimmt den letzten Punkt der angefangenen Zeichnung zurück, sonst die letzte fertige Zeichnung. */
    fun undo() {
        val exercise = active ?: return
        val sketch = exercise.sketch
        if (sketch != null) {
            edit { it.copy(sketch = sketch.copy(points = sketch.points.dropLast(1))) }
            return
        }
        val last = exercise.drawings.lastOrNull() ?: return
        save {
            repository.removeDrawing(last.id)
            active = exercise.copy(drawings = exercise.drawings - last)
        }
    }

    fun showReview() {
        val exercise = active ?: return
        if (!exercise.isFinished) return
        review = reviewOf(exercise.scenario, exercise.candles, exercise.run, exercise.drawings, cards, booked)
        active = null
        showState()
    }

    /** Zurück zur Liste. Der Stand einer laufenden Übung ist bereits gespeichert. */
    fun leave() {
        if (busy) return
        active = null
        review = null
        _saveFailed.value = false
        showState()
    }

    private fun edit(change: (ActiveExercise) -> ActiveExercise) {
        if (busy) return
        active = active?.let(change)
        showState()
    }

    private fun save(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            _saveFailed.value = try {
                block()
                false
            } catch (e: SQLException) {
                Log.e("ChartCraft", "Übung nicht gespeichert", e)
                true
            } finally {
                busy = false
            }
            showState()
        }
    }

    private fun showState() {
        // Sind die Übungen noch nicht geladen, bleibt der Ladezustand oder Fehler stehen.
        if (scenarios.isEmpty()) return
        val running = active?.toUiState(settings.indicators - UNKNOWN_IN_EXERCISES, settings.indicatorSettings, booked)
        _state.value = LoadState.Ready(running ?: review ?: overviewOf(scenarios, runs, booked))
        _stake.value = ledger?.let { Stake(it.balance, accountSettings.exerciseRisk) }
    }

    private fun showLoadError(cause: Exception) {
        _state.value = LoadState.Error(UiMessage(R.string.simulator_error), details = cause.toString())
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (checkNotNull(this[APPLICATION_KEY]) as ChartCraftApplication).container
                SimulatorViewModel(
                    container.content,
                    container.simulator,
                    container.simulatorSettings,
                    container.accounts,
                    container.accountSettings,
                )
            }
        }
    }
}
