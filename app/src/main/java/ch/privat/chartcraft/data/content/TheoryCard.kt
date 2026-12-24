package ch.privat.chartcraft.data.content

import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Topic
import kotlinx.serialization.Serializable

/** Eine Regelkarte. Die [id] ändert nie, weil später der Fortschritt daran hängt. */
@Serializable
data class TheoryCard(
    val id: String,
    val topic: Topic,
    val title: String,
    val summary: String,
    /** null, wenn das Muster in beide Richtungen auftritt. */
    val bias: Direction?,
    val explanation: String,
    val checklist: List<CheckRule>,
    val invalidation: String,
    val commonMistake: String,
    val reference: String,
)

@Serializable
data class CheckRule(val id: String, val text: String)
