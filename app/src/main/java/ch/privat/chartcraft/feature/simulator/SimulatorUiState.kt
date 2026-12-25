package ch.privat.chartcraft.feature.simulator

import ch.privat.chartcraft.data.content.PriceHistory
import ch.privat.chartcraft.data.content.Scenario
import ch.privat.chartcraft.data.content.ScenarioSolution
import ch.privat.chartcraft.data.content.trendAt
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.SimRun
import ch.privat.chartcraft.data.user.SimTrade
import ch.privat.chartcraft.data.user.checkedIds
import ch.privat.chartcraft.data.user.plan
import ch.privat.chartcraft.data.user.result
import ch.privat.chartcraft.data.user.resultAt
import ch.privat.chartcraft.data.user.sumOfResults
import ch.privat.chartcraft.data.user.with
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.IndicatorSettings
import ch.privat.chartcraft.domain.TradePlan
import ch.privat.chartcraft.domain.advance
import ch.privat.chartcraft.domain.checkExit
import ch.privat.chartcraft.domain.isRiskRewardSufficient
import ch.privat.chartcraft.domain.resultInR
import ch.privat.chartcraft.domain.riskReward

sealed interface SimulatorUiState {
    data class Overview(val exercises: List<ExerciseItem>) : SimulatorUiState {
        /** Die Übung hinter dem Hauptknopf oder null, wenn alle erledigt sind. */
        val next: ExerciseItem? =
            exercises.firstOrNull { it.status is ExerciseStatus.InProgress }
                ?: exercises.firstOrNull { it.status == ExerciseStatus.New }
    }

    /** [visible] enthält nur aufgedeckte Kerzen, nie die Zukunft. */
    data class Running(
        val sessionId: String,
        val name: ExerciseName,
        /** Der Verlauf ist schon bekannt, darum zählt das Ergebnis nicht fürs Replay-Konto. */
        val isRepeat: Boolean,
        val visible: List<Candle>,
        val total: Int,
        val drawings: List<Drawing>,
        val indicators: List<Indicator>,
        val indicatorSettings: Map<Indicator, IndicatorSettings>,
        val sketch: Sketch?,
        val trade: TradeState,
        val notice: Notice?,
    ) : SimulatorUiState

    data class Review(
        val scenarioId: String,
        val name: ExerciseName,
        val isRepeat: Boolean,
        val candles: List<Candle>,
        val drawings: List<Drawing>,
        val solution: ScenarioSolution,
        /** Zeitraum und Dollar-Kurse, null bei künstlichen Kursen. */
        val history: PriceHistory?,
        val cards: List<CardLink>,
        val trades: List<TradeReview>,
        /** Aufträge, die nie ausgeführt wurden. */
        val expired: Int,
        val sum: Double?,
        /** Ergebnis im Replay-Konto, null ohne gebuchten Trade. */
        val money: Double?,
    ) : SimulatorUiState
}

/** Regelkarte zum Nachlesen. */
data class CardLink(val id: String, val title: String)

/** Der Name verrät weder Zeitraum noch Muster. */
data class ExerciseName(val number: Int, val isBitcoin: Boolean)

internal val Scenario.name: ExerciseName get() = ExerciseName(number, isBitcoin = history != null)

data class ExerciseItem(val scenarioId: String, val name: ExerciseName, val status: ExerciseStatus)

sealed interface ExerciseStatus {
    data object New : ExerciseStatus
    data class InProgress(val visible: Int, val total: Int) : ExerciseStatus

    /** Ergebnis des ersten Durchgangs. [sum] ist null, wenn es keinen Trade gab, [money] ohne Buchung. */
    data class Done(val sum: Double?, val money: Double?, val repeated: Boolean) : ExerciseStatus
}

sealed interface TradeState {
    data object None : TradeState
    data class Pending(val plan: TradePlan) : TradeState
    data class Open(val plan: TradePlan, val entry: Double, val currentR: Double, val money: Double?) : TradeState
    data object Finished : TradeState
}

/** Was mit der letzten Kerze passiert ist. */
sealed interface Notice {
    data object Expired : Notice
    data class Closed(
        val reason: ExitReason,
        val result: Double,
        val ambiguous: Boolean,
        val money: Double? = null,
    ) : Notice
}

/** Angefangene Zeichnung. */
data class Sketch(val tool: DrawingTool, val points: List<Anchor> = emptyList())

enum class CheckItem(val id: String) {
    TREND("trend"),
    SUPPORT_RESISTANCE("support-resistance"),
    VOLUME("volume"),
    FIBONACCI("fibonacci"),
    COUNTER_SCENARIO("counter-scenario"),
}

private const val MIN_CHECKED = 4

data class TradeReview(
    val direction: Direction,
    val stopLoss: Double,
    val takeProfit: Double,
    val entryAt: Anchor,
    val exitAt: Anchor,
    val exitReason: ExitReason,
    val ambiguous: Boolean,
    val result: Double,
    /** Gebuchtes Ergebnis im Replay-Konto. */
    val money: Double?,
    /** Geschätzt mit dem letzten Schluss vor dem Entscheid. */
    val riskReward: Double?,
    /** Hinterlegter Trend zum Zeitpunkt des Entscheids. */
    val trend: Direction?,
    val checked: Set<String>,
) {
    val riskRewardOk: Boolean get() = isRiskRewardSufficient(riskReward)
    val trendOk: Boolean get() = trend == direction
    val isClean: Boolean get() = riskRewardOk && trendOk && checked.size >= MIN_CHECKED
}

/** Laufende Übung. [candles] enthält auch die verdeckten Kerzen und verlässt das ViewModel nie. */
internal data class ActiveExercise(
    val scenario: Scenario,
    val candles: List<Candle>,
    val run: SimRun,
    val drawings: List<Drawing> = emptyList(),
    val sketch: Sketch? = null,
    val notice: Notice? = null,
) {
    val visible: List<Candle> get() = candles.take(run.session.visibleCount)
    val isFinished: Boolean get() = run.session.finishedAt != null
    val current: SimTrade? get() = run.trades.lastOrNull { it.isActive(run.session.visibleCount) }
}

/** Ein Auftrag gilt nur für die nächste Kerze. Ein Trade ist aktiv, bis er geschlossen ist. */
internal fun SimTrade.isActive(visibleCount: Int): Boolean =
    exit == null && (entry != null || decisionIndex == visibleCount - 1)

/** Ergebnis der nächsten Kerze, noch nicht gespeichert. [trade] ist null, wenn sich kein Trade verändert. */
internal data class NextStep(val trade: SimTrade?, val finished: Boolean, val notice: Notice?)

internal fun ActiveExercise.nextStep(close: Boolean): NextStep {
    val index = run.session.visibleCount
    val isLast = index == candles.lastIndex
    val trade = current ?: return NextStep(trade = null, finished = isLast, notice = null)
    val fill = trade.plan.advance(trade.entry, candles[index], close, isLast)
        ?: return NextStep(trade = null, finished = isLast, notice = Notice.Expired)
    val notice = fill.exit?.let {
        Notice.Closed(it.reason, trade.plan.resultInR(fill.entry, it.price), it.ambiguous)
    }
    return NextStep(trade.with(fill.entry, fill.exit), finished = isLast, notice = notice)
}

/** Hier hält das Aufdecken mehrerer Kerzen an, damit kein Einstieg und kein Ausstieg vorbeizieht. */
internal fun ActiveExercise.stopsAfter(step: NextStep): Boolean =
    step.finished || step.notice != null || (step.trade != null && current?.entry == null)

internal fun SimRun.replacing(trade: SimTrade): SimRun =
    copy(trades = trades.filterNot { it.id == trade.id } + trade)

/** [booked] sind die Buchungen im Replay-Konto, nach der ID des Trades. */
internal fun ActiveExercise.toUiState(
    indicators: List<Indicator> = emptyList(),
    indicatorSettings: Map<Indicator, IndicatorSettings> = emptyMap(),
    booked: Map<String, Position> = emptyMap(),
): SimulatorUiState.Running {
    val shown = visible
    return SimulatorUiState.Running(
        sessionId = run.session.id,
        name = scenario.name,
        isRepeat = run.session.isRepeat,
        visible = shown,
        total = candles.size,
        drawings = drawings,
        indicators = indicators,
        indicatorSettings = indicatorSettings,
        sketch = sketch,
        trade = when (val trade = current) {
            null -> if (isFinished) TradeState.Finished else TradeState.None
            else -> trade.entry?.let {
                val close = shown.last().close
                TradeState.Open(trade.plan, it, trade.plan.resultInR(it, close), booked[trade.id]?.resultAt(close))
            } ?: TradeState.Pending(trade.plan)
        },
        notice = notice,
    )
}

/** Für das Ergebnis zählt der erste beendete Durchgang, weitergeführt wird der neueste offene. */
internal fun overviewOf(
    scenarios: List<Scenario>,
    runs: List<SimRun>,
    booked: Map<String, Position> = emptyMap(),
) = SimulatorUiState.Overview(
    scenarios.map { scenario ->
        val own = runs.filter { it.session.scenarioId == scenario.id }
        val open = own.lastOrNull { it.session.finishedAt == null }
        val first = own.firstOrNull { it.session.finishedAt != null }
        val status = when {
            open != null -> ExerciseStatus.InProgress(open.session.visibleCount, scenario.candles().size)
            first != null -> ExerciseStatus.Done(
                first.trades.sumOfResults(),
                first.trades.moneyIn(booked),
                own.size > 1,
            )
            else -> ExerciseStatus.New
        }
        ExerciseItem(scenario.id, scenario.name, status)
    },
)

internal fun reviewOf(
    scenario: Scenario,
    candles: List<Candle>,
    run: SimRun,
    drawings: List<Drawing>,
    cards: List<CardLink>,
    booked: Map<String, Position> = emptyMap(),
) = SimulatorUiState.Review(
    scenarioId = scenario.id,
    name = scenario.name,
    isRepeat = run.session.isRepeat,
    candles = candles,
    drawings = drawings,
    solution = scenario.solution,
    history = scenario.history,
    cards = scenario.solution.cardIds.mapNotNull { id -> cards.find { it.id == id } },
    trades = run.trades.mapNotNull { it.review(scenario, candles, booked[it.id]?.result) },
    expired = run.trades.count { it.entry == null },
    sum = run.trades.sumOfResults(),
    money = run.trades.moneyIn(booked),
)

/** Summe der gebuchten Ergebnisse oder null, wenn keines gebucht ist. */
private fun List<SimTrade>.moneyIn(booked: Map<String, Position>): Double? =
    mapNotNull { booked[it.id]?.result }.takeIf { it.isNotEmpty() }?.sum()

internal fun SimTrade.review(scenario: Scenario, candles: List<Candle>, money: Double?): TradeReview? {
    val entry = entry ?: return null
    val exit = exit ?: return null
    val reason = exitReason ?: return null
    return TradeReview(
        direction = direction,
        stopLoss = stopLoss,
        takeProfit = takeProfit,
        entryAt = Anchor(decisionIndex + 1, entry),
        exitAt = Anchor(exitIndex(candles, exit, reason), exit),
        exitReason = reason,
        ambiguous = ambiguous,
        result = plan.resultInR(entry, exit),
        money = money,
        riskReward = plan.riskReward(candles[decisionIndex].close),
        trend = scenario.trendAt(decisionIndex),
        checked = checkedIds.toSet(),
    )
}

/**
 * Die Kerze des Ausstiegs ist nicht gespeichert, sie ergibt sich aus dem Verlauf. Bei einem Ausstieg von Hand
 * gilt die erste passende Eröffnung.
 */
private fun SimTrade.exitIndex(candles: List<Candle>, exit: Double, reason: ExitReason): Int {
    val later = decisionIndex + 1..candles.lastIndex
    return when (reason) {
        ExitReason.END_OF_DATA -> candles.lastIndex
        ExitReason.MANUAL -> later.drop(1).firstOrNull { candles[it].open == exit }
        ExitReason.STOP_LOSS, ExitReason.TAKE_PROFIT, ExitReason.LIQUIDATION ->
            later.firstOrNull { plan.checkExit(candles[it]) != null }
    } ?: candles.lastIndex
}
