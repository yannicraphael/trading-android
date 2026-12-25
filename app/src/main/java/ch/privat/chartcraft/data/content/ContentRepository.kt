package ch.privat.chartcraft.data.content

import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val FORMAT_VERSION = 1
internal const val SCENARIO_COUNT = 12
internal const val BITCOIN_COUNT = 12
internal val QUESTION_PATHS = listOf("content/questions.json", "content/bitcoin-questions.json", "content/practice-questions.json")

@Serializable
private data class CardFile(val formatVersion: Int, val cards: List<TheoryCard>)

@Serializable
private data class QuestionFile(val formatVersion: Int, val questions: List<QuizQuestion>)

@Serializable
private data class ScenarioFile(val formatVersion: Int, val scenario: Scenario)

/** Liest die mitgelieferten Lerninhalte. [open] öffnet eine Datei im Ordner `assets`. */
class ContentRepository(private val open: (path: String) -> InputStream) {

    /** Fehler wie bei [read]. */
    suspend fun loadCards(): List<TheoryCard> = read("content/cards.json", ::parseCards)

    /** Fehler wie bei [read]. */
    suspend fun loadQuestions(): List<QuizQuestion> = QUESTION_PATHS.flatMap { read(it, ::parseQuestions) }

    /** Zuerst die Übungen mit echten Kursen. Fehler wie bei [read]. */
    suspend fun loadScenarios(): List<Scenario> =
        scenarioPaths().map { read(it, ::parseScenario) }

    /** Bitcoin in US-Dollar ab 2013. Fehler wie bei [read]. */
    suspend fun loadBitcoin(): CandleArchive = read(BITCOIN_4H_PATH, ::parseCandleArchive)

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

internal fun scenarioPaths(): List<String> =
    (1..BITCOIN_COUNT).map(::bitcoinPath) + (1..SCENARIO_COUNT).map(::scenarioPath)

internal fun bitcoinPath(number: Int) = "content/scenarios/bitcoin-${number.toString().padStart(2, '0')}.json"

internal fun scenarioPath(number: Int) = "content/scenarios/uebung-${number.toString().padStart(2, '0')}.json"

internal fun parseScenario(json: String): Scenario {
    val file = Json.decodeFromString<ScenarioFile>(json)
    requireKnownVersion(file.formatVersion)
    return file.scenario
}

private fun requireKnownVersion(version: Int) =
    require(version == FORMAT_VERSION) { "Unbekannte formatVersion $version" }
