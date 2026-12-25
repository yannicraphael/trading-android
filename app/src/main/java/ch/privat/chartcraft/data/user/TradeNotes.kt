package ch.privat.chartcraft.data.user

import ch.privat.chartcraft.domain.Mistake
import ch.privat.chartcraft.domain.Setup
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

const val MAX_NOTE_LENGTH = 2_000

/** Was sich zu einem Trade festhalten lässt. */
data class JournalEntry(
    val setup: Setup? = null,
    val mistakes: Set<Mistake> = emptySet(),
    val text: String = "",
) {
    val isEmpty: Boolean get() = this == JournalEntry()
}

/** Was eine neuere App-Version gespeichert hat und diese nicht kennt, fällt weg statt zu stören. */
internal fun TradeNote.toEntry(): JournalEntry {
    val names = try {
        Json.decodeFromString<List<String>>(mistakesJson)
    } catch (_: SerializationException) {
        emptyList()
    }
    return JournalEntry(
        setup = Setup.entries.find { it.name == setup },
        mistakes = Mistake.entries.filter { it.name in names }.toSet(),
        text = text,
    )
}

internal fun JournalEntry.toNote(positionId: String, at: Long) = TradeNote(
    positionId = positionId,
    setup = setup?.name,
    // Immer in derselben Reihenfolge, damit gleiche Einträge auch gleich gespeichert sind.
    mistakesJson = Json.encodeToString(mistakes.sorted().map { it.name }),
    text = text.trim(),
    updatedAt = at,
)
