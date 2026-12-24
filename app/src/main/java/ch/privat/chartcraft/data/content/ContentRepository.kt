package ch.privat.chartcraft.data.content

import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val FORMAT_VERSION = 1

@Serializable
private data class CardFile(val formatVersion: Int, val cards: List<TheoryCard>)

/** Liest die mitgelieferten Lerninhalte. [open] öffnet eine Datei im Ordner `assets`. */
class ContentRepository(private val open: (path: String) -> InputStream) {

    /**
     * @throws java.io.IOException wenn die Datei fehlt
     * @throws IllegalArgumentException wenn der Inhalt nicht dem erwarteten Format entspricht
     */
    suspend fun loadCards(): List<TheoryCard> = withContext(Dispatchers.IO) {
        parseCards(open("content/cards.json").use { it.readBytes().decodeToString() })
    }
}

internal fun parseCards(json: String): List<TheoryCard> {
    val file = Json.decodeFromString<CardFile>(json)
    require(file.formatVersion == FORMAT_VERSION) { "Unbekannte formatVersion ${file.formatVersion}" }
    return file.cards
}
