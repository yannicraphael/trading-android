package ch.privat.chartcraft.feature.simulator

import ch.privat.chartcraft.data.content.parseScenario
import ch.privat.chartcraft.data.content.scenarioPath
import ch.privat.chartcraft.data.user.Position
import ch.privat.chartcraft.data.user.SimRun
import ch.privat.chartcraft.data.user.SimSession
import ch.privat.chartcraft.data.user.SimTrade
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.ExitReason
import ch.privat.chartcraft.domain.TradePlan
import ch.privat.chartcraft.domain.suggestPlan
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SimulatorStateTest {
    private val scenario = parseScenario(File("src/main/assets", scenarioPath(1)).readText())
    private val candles = scenario.candles()

    private fun session(visible: Int, id: String = "s", finishedAt: Long? = null, isRepeat: Boolean = false) =
        SimSession(id, scenario.id, visible, isRepeat, startedAt = 1, finishedAt = finishedAt, updatedAt = 1)

    private fun exercise(visible: Int, vararg trades: SimTrade) =
        ActiveExercise(scenario, candles, SimRun(session(visible), trades.toList()))

    private fun order(plan: TradePlan, decisionIndex: Int, checked: String = "[]") = SimTrade(
        id = "t$decisionIndex",
        sessionId = "s",
        direction = plan.direction,
        stopLoss = plan.stopLoss,
        takeProfit = plan.takeProfit,
        decisionIndex = decisionIndex,
        entry = null,
        exit = null,
        exitReason = null,
        ambiguous = false,
        checkedItems = checked,
        updatedAt = 1,
    )

    /** Deckt wie das ViewModel eine Kerze auf, aber ohne zu speichern. */
    private fun ActiveExercise.revealed(close: Boolean = false): ActiveExercise {
        val step = nextStep(close)
        val session = run.session.copy(
            visibleCount = run.session.visibleCount + 1,
            finishedAt = if (step.finished) 2 else null,
        )
        return copy(run = (step.trade?.let(run::replacing) ?: run).copy(session = session), notice = step.notice)
    }

    @Test
    fun zustandEnthaeltNieVerdeckteKerzen() {
        var exercise = exercise(scenario.start)
        while (!exercise.isFinished) {
            val state = exercise.toUiState()
            assertEquals(candles.take(exercise.run.session.visibleCount), state.visible)
            assertEquals(candles.size, state.total)
            exercise = exercise.revealed()
        }
        assertEquals(candles.size, exercise.visible.size)
        assertEquals(TradeState.Finished, exercise.toUiState().trade)
    }

    @Test
    fun auftragWartetUndWirdZurNaechstenEroeffnungAusgefuehrt() {
        val plan = TradePlan(Direction.LONG, stopLoss = 1.0, takeProfit = 999.0)
        val waiting = exercise(60, order(plan, decisionIndex = 59))
        assertEquals(TradeState.Pending(plan), waiting.toUiState().trade)
        val open = waiting.revealed()
        assertEquals(candles[60].open, (open.toUiState().trade as TradeState.Open).entry, 0.0)
        val closed = open.revealed(close = true)
        assertEquals(ExitReason.MANUAL, (closed.notice as Notice.Closed).reason)
        assertEquals(TradeState.None, closed.toUiState().trade)
        assertEquals(candles[61].open, checkNotNull(closed.run.trades.single().exit), 0.0)
    }

    @Test
    fun verfallenerAuftragBlockiertNichtUndZaehltInDerAuswertung() {
        val plan = TradePlan(Direction.LONG, stopLoss = 500.0, takeProfit = 999.0)
        val exercise = exercise(60, order(plan, decisionIndex = 59)).revealed()
        assertEquals(Notice.Expired, exercise.notice)
        assertEquals(TradeState.None, exercise.toUiState().trade)
        val review = reviewOf(scenario, candles, exercise.run, emptyList(), emptyList())
        assertEquals(1, review.expired)
        assertTrue(review.trades.isEmpty())
        assertNull(review.sum)
    }

    @Test
    fun offenerTradeSchliesstAmEndeZumLetztenSchluss() {
        val plan = TradePlan(Direction.LONG, stopLoss = 1.0, takeProfit = 999.0)
        var exercise = exercise(60, order(plan, decisionIndex = 59))
        while (!exercise.isFinished) exercise = exercise.revealed()
        val trade = reviewOf(scenario, candles, exercise.run, emptyList(), emptyList()).trades.single()
        assertEquals(ExitReason.END_OF_DATA, trade.exitReason)
        assertEquals(candles.lastIndex, trade.exitAt.index)
        assertEquals(candles.last().close, trade.exitAt.price, 0.0)
    }

    /** Die Kerze des Ausstiegs ist nicht gespeichert, die Auswertung muss sie aber wiederfinden. */
    @Test
    fun auswertungFindetDieKerzeDesAusstiegs() {
        for (start in 60..130 step 5) {
            Direction.entries.forEach { direction ->
                val plan = suggestPlan(direction, candles.take(start))
                var exercise = exercise(start, order(plan, decisionIndex = start - 1))
                do exercise = exercise.revealed() while (exercise.current != null)
                val exitIndex = exercise.run.session.visibleCount - 1
                val review = reviewOf(scenario, candles, exercise.run, emptyList(), emptyList())
                review.trades.forEach { assertEquals("$direction $start", exitIndex, it.exitAt.index) }
            }
        }
    }

    @Test
    fun entscheidIstNurMitAllenPruefungenSauber() {
        fun review(direction: Direction, checked: String): TradeReview {
            val plan = suggestPlan(direction, candles.take(60))
            val exercise = exercise(60, order(plan, 59, checked)).revealed().revealed(close = true)
            return reviewOf(scenario, candles, exercise.run, emptyList(), emptyList()).trades.single()
        }
        val four = """["trend","volume","fibonacci","counter-scenario"]"""
        assertTrue(review(Direction.LONG, four).isClean)
        assertFalse(review(Direction.LONG, """["trend"]""").isClean)
        assertFalse("gegen den Trend", review(Direction.SHORT, four).isClean)
    }

    @Test
    fun listeZeigtDenStandUndZaehltDenErstenDurchgang() {
        assertEquals(ExerciseStatus.New, overviewOf(listOf(scenario), emptyList()).exercises.single().status)
        val open = overviewOf(listOf(scenario), listOf(SimRun(session(72))))
        assertEquals(ExerciseStatus.InProgress(72, 140), open.exercises.single().status)
        assertNotNull(open.next)
        val plan = TradePlan(Direction.LONG, stopLoss = 95.0, takeProfit = 110.0)
        val win = order(plan, 59).copy(entry = 100.0, exit = 110.0, exitReason = ExitReason.TAKE_PROFIT)
        val runs = listOf(
            SimRun(session(140, "a", finishedAt = 5), listOf(win)),
            SimRun(session(140, "b", finishedAt = 9, isRepeat = true)),
        )
        val done = overviewOf(listOf(scenario), runs)
        assertEquals(ExerciseStatus.Done(2.0, money = null, repeated = true), done.exercises.single().status)
        assertNull(done.next)
    }

    /** Fünf Kerzen auf einmal dürfen keinen Einstieg und keinen Ausstieg überspringen. */
    @Test
    fun mehrereKerzenHaltenBeiEinstiegUndAusstiegAn() {
        val quiet = exercise(60)
        assertFalse(quiet.stopsAfter(quiet.nextStep(close = false)))
        assertTrue(exercise(candles.size - 1).let { it.stopsAfter(it.nextStep(close = false)) })

        val waiting = exercise(60, order(TradePlan(Direction.LONG, stopLoss = 1.0, takeProfit = 999.0), 59))
        assertTrue("Einstieg", waiting.stopsAfter(waiting.nextStep(close = false)))
        val open = waiting.revealed()
        assertFalse("Trade läuft weiter", open.stopsAfter(open.nextStep(close = false)))
        assertTrue("Ausstieg", open.stopsAfter(open.nextStep(close = true)))
    }

    @Test
    fun gebuchteTradesErscheinenAlsBetrag() {
        val win = order(TradePlan(Direction.LONG, stopLoss = 95.0, takeProfit = 110.0), 59)
            .copy(entry = 100.0, exit = 110.0, exitReason = ExitReason.TAKE_PROFIT)
        val booking = Position(
            win.id, "REPLAY-1", replayId = null, scenario.id, win.direction, quantity = 10.0, entry = 100.0, leverage = 1,
            margin = 1_000.0, feeRate = 0.001, liquidationPrice = null, win.stopLoss, win.takeProfit, openedAt = 1,
            checkedUntil = 1, exit = 110.0, ExitReason.TAKE_PROFIT, ambiguous = false, closedAt = 2, updatedAt = 2,
        )
        val run = SimRun(session(140, finishedAt = 5), listOf(win))
        val booked = mapOf(win.id to booking)
        val status = overviewOf(listOf(scenario), listOf(run), booked).exercises.single().status as ExerciseStatus.Done
        assertEquals(97.9, checkNotNull(status.money), 1e-9)
        val review = reviewOf(scenario, candles, run, emptyList(), emptyList(), booked)
        assertEquals(97.9, checkNotNull(review.money), 1e-9)
        assertEquals(97.9, checkNotNull(review.trades.single().money), 1e-9)
        assertNull(reviewOf(scenario, candles, run, emptyList(), emptyList()).money)
    }
}
