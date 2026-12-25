package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.data.user.SavedDrawing

private const val MAX_STEPS = 50

/** Eine Änderung. Ohne [before] wurde gezeichnet, ohne [after] gelöscht. */
data class DrawingStep(val before: SavedDrawing?, val after: SavedDrawing?) {
    val reversed: DrawingStep get() = DrawingStep(after, before)
}

/** Verlauf für «Rückgängig» und «Wiederholen», nur solange die App läuft. */
data class DrawingHistory(val done: List<DrawingStep> = emptyList(), val undone: List<DrawingStep> = emptyList()) {

    fun add(step: DrawingStep) = DrawingHistory((done + step).takeLast(MAX_STEPS))

    fun undo() = DrawingHistory(done.dropLast(1), undone + done.takeLast(1))

    fun redo() = DrawingHistory(done + undone.takeLast(1), undone.dropLast(1))
}

/** Wendet die Änderung an. Was sich ändert, liegt danach zuoberst. */
internal fun List<SavedDrawing>.with(step: DrawingStep): List<SavedDrawing> {
    val id = (step.after ?: step.before)?.id
    return filterNot { it.id == id } + listOfNotNull(step.after)
}
