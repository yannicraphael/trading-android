package ch.privat.chartcraft.data.content

import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val FORMAT_VERSION = 1

@Serializable
private data class CardFile(val formatVersion: Int, val cards: List<TheoryCard>)

@Serializable
private data class QuestionFile(val formatVersion: Int, val questions: List<QuizQuestion>)

/** Liest die mitgelieferten Lerninhalte. [open] öffnet eine Datei im Ordner `assets`. */
class ContentRepository(private val open: (path: String) -> InputStream) {

    /** Fehler wie bei [read]. */
    suspend fun loadCards(): List<TheoryCard> = read("content/cards.json", ::parseCards)

    /** Fehler wie bei [read]. */
    suspend fun loadQuestions(): List<QuizQuestion> = read("content/questions.json", ::parseQuestions)

    /**
     * @throws java.io.IOException wenn die Datei fehlt
     * @throws IllegalArgumentException wenn der Inhalt nicht dem erwarteten Format entspricht
     */
    private suspend fun <T> read(path: String, parse: (String) -> T): T = withContext(Dispatchers.IO) {
        parse(open(path).use { it.readBytes().decodeToString() })
    }
}

internal fun parseCards(json: String): List<TheoryCard> {
    val file = Json.decodeFromString<CardFile>(json)
    requireKnownVersion(file.formatVersion)
    return file.cards
}

internal fun parseQuestions(json: String): List<QuizQuestion> {
    val file = Json.decodeFromString<QuestionFile>(json)
    requireKnownVersion(file.formatVersion)
    return file.questions
}

private fun requireKnownVersion(version: Int) =
    require(version == FORMAT_VERSION) { "Unbekannte formatVersion $version" }
