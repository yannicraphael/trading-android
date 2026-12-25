package ch.privat.chartcraft.data.market

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val MOOD_URL = "https://api.alternative.me/fng/?limit=2"
private const val GLOBAL_URL = "https://api.coingecko.com/api/v3/global"
private const val DERIVATIVES_URL = "https://api.coingecko.com/api/v3/derivatives"
private const val MAX_AGE_MS = 15 * MINUTE_MS

private val json = Json { ignoreUnknownKeys = true }

/** Angst und Gier von 0 bis 100. [yesterday] ist null, wenn der Vortag fehlt. */
data class Sentiment(val today: Int, val yesterday: Int?)

/** Mittelwerte und Summen über alle Börsen, deren Bitcoin-Kontrakte ohne Verfall CoinGecko kennt. */
data class Derivatives(
    /** Mittlerer Funding-Satz als Anteil der Position. */
    val funding: Double,
    /** Offene Positionen in Dollar. */
    val openInterest: Double,
)

/** Lage am Markt. Fehlt eine Quelle, ist nur ihr Wert null. */
data class MarketMood(
    val sentiment: Sentiment?,
    val derivatives: Derivatives?,
    /** Anteil von Bitcoin am Wert aller Kryptowährungen. */
    val dominance: Double?,
) {
    val isEmpty: Boolean get() = sentiment == null && derivatives == null && dominance == null
}

@Serializable
private data class SentimentAnswer(val data: List<Day>) {
    @Serializable
    data class Day(val value: Int)
}

@Serializable
private data class GlobalAnswer(val data: Data) {
    @Serializable
    data class Data(@SerialName("market_cap_percentage") val shares: Map<String, Double>)
}

@Serializable
private data class Contract(
    @SerialName("index_id") val index: String? = null,
    @SerialName("contract_type") val type: String? = null,
    @SerialName("funding_rate") val fundingPercent: Double? = null,
    @SerialName("open_interest") val openInterest: Double? = null,
)

/** Stimmung, Funding, offene Positionen und Dominanz, ohne Schlüssel. Alles bleibt nur im Arbeitsspeicher. */
class MoodRepository(
    private val get: HttpGet = httpGet,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private var known: Pair<Long, MarketMood>? = null

    /** Fragt höchstens alle 15 Minuten ab, solange beim letzten Mal alles da war. */
    suspend fun mood(): MarketMood {
        known?.takeIf { now() - it.first < MAX_AGE_MS }?.let { return it.second }
        val mood = coroutineScope {
            val sentiment = async { orNull { sentiment() } }
            val derivatives = async { orNull { derivatives() } }
            val dominance = async { orNull { dominance() } }
            MarketMood(sentiment.await(), derivatives.await(), dominance.await())
        }
        if (mood.sentiment != null && mood.derivatives != null && mood.dominance != null) known = now() to mood
        return mood
    }

    private suspend fun sentiment(): Sentiment? {
        val days = json.decodeFromString<SentimentAnswer>(get(MOOD_URL, emptyMap())).data.map { it.value }
        return days.firstOrNull()?.takeIf { it in 0..100 }?.let { Sentiment(it, days.getOrNull(1)) }
    }

    private suspend fun dominance(): Double? =
        json.decodeFromString<GlobalAnswer>(get(GLOBAL_URL, emptyMap())).data.shares["btc"]?.let { it / 100 }

    private suspend fun derivatives(): Derivatives? {
        val contracts = json.decodeFromString<List<Contract>>(get(DERIVATIVES_URL, emptyMap()))
            .filter { it.index == "BTC" && it.type == "perpetual" }
        // Der mittlere Wert, weil einzelne kleine Börsen weit daneben liegen.
        val rates = contracts.mapNotNull { it.fundingPercent }.sorted().ifEmpty { return null }
        val middle = (rates[(rates.size - 1) / 2] + rates[rates.size / 2]) / 2
        return Derivatives(middle / 100, contracts.sumOf { it.openInterest ?: 0.0 })
    }

    private suspend fun <T> orNull(read: suspend () -> T?): T? = try {
        parse { read() }
    } catch (_: MarketException) {
        null
    }
}
