package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.data.user.SavedDrawing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingHistoryTest {
    private val drawn = SavedDrawing("a", null, "TREND_LINE", "[]", updatedAt = 1)
    private val moved = drawn.copy(anchorsJson = "[1]")
    private val steps = listOf(DrawingStep(null, drawn), DrawingStep(drawn, moved), DrawingStep(moved, null))

    @Test
    fun rueckgaengigUndWiederholenFuehrenUeberDieselbenStaende() {
        val states = steps.runningFold(emptyList<SavedDrawing>()) { drawings, step -> drawings.with(step) }
        assertEquals(listOf(emptyList(), listOf(drawn), listOf(moved), emptyList()), states)
        val back = steps.reversed().runningFold(states.last()) { drawings, step -> drawings.with(step.reversed) }
        assertEquals(states.reversed(), back)
    }

    @Test
    fun neueAenderungVerwirftWasRueckgaengigGemachtWurde() {
        val history = steps.fold(DrawingHistory(), DrawingHistory::add)
        assertEquals(history, history.undo().undo().redo().redo())
        assertEquals(steps.take(1) + steps[2], history.undo().undo().add(steps[2]).done)
        assertTrue(history.undo().add(steps[2]).undone.isEmpty())
    }

    @Test
    fun verlaufIstBegrenzt() {
        assertEquals(50, List(70) { steps[1] }.fold(DrawingHistory(), DrawingHistory::add).done.size)
        assertEquals(DrawingHistory(), DrawingHistory().undo().redo())
    }
}
