package ch.privat.chartcraft.data.market

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val BASE = "https://api.coingecko.com/api/v3"

private val json = Json { ignoreUnknownKeys = true }

@Serializable
private data class PriceAnswer(val bitcoin: Price) {
    @Serializable
    data class Price(val usd: Double, val chf: Double, @SerialName("last_updated_at") val updatedAt: Long)
}

/** Funktioniert ohne Schlüssel, erlaubt aber nur wenige Abrufe pro Minute. */
class CoinGecko(private val get: HttpGet) : MarketData {
    override val source = MarketSource.COINGECKO

    override suspend fun price(): LivePrice {
        val url = "$BASE/simple/price?ids=bitcoin&vs_currencies=usd,chf&include_last_updated_at=true"
        val answer = parse { json.decodeFromString<PriceAnswer>(get(url, emptyMap())) }.bitcoin
        if (answer.usd <= 0 || answer.chf <= 0) throw MarketException(MarketProblem.UNREADABLE)
        return LivePrice(answer.usd, answer.updatedAt * 1000, francs = answer.chf / answer.usd)
    }
}

/** Ein unerwarteter Aufbau der Antwort wird zu [MarketProblem.UNREADABLE]. */
internal inline fun <T> parse(read: () -> T): T = try {
    read()
} catch (e: IllegalArgumentException) {
    throw MarketException(MarketProblem.UNREADABLE, e)
} catch (e: IndexOutOfBoundsException) {
    throw MarketException(MarketProblem.UNREADABLE, e)
}
