package ch.privat.chartcraft.data.user

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Lesen und Speichern können mit `android.database.SQLException` fehlschlagen. */
class ProgressRepository(
    private val cardProgress: CardProgressDao,
    private val now: () -> Long = System::currentTimeMillis,
) {
    val understoodCardIds: Flow<Set<String>> = cardProgress.observeUnderstoodIds().map { it.toSet() }

    /** Auch das Zurücknehmen wird gespeichert, damit beim Import der neuere Stand gewinnt. */
    suspend fun setUnderstood(cardId: String, understood: Boolean) =
        cardProgress.save(CardProgress(cardId, understood, updatedAt = now()))
}
