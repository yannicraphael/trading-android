package ch.privat.chartcraft.domain

enum class MasteryLevel { NEW, BUILDING, SOLID, SECURE }

/** So viele der letzten Antworten eines Themas zählen für den Lernstand. */
const val MASTERY_WINDOW = 20

private const val MIN_ANSWERS = 10

fun masteryOf(correct: Int, total: Int): MasteryLevel {
    if (total < MIN_ANSWERS) return MasteryLevel.NEW
    val percent = correct * 100 / total
    return when {
        percent < 60 -> MasteryLevel.BUILDING
        percent < 85 -> MasteryLevel.SOLID
        else -> MasteryLevel.SECURE
    }
}
