package ch.privat.chartcraft.data.market

import ch.privat.chartcraft.domain.PriceSpan
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val BASE = "https://api.coingecko.com/api/v3"
private const val DAY_MS = 86_400_000L
private const val MAX_DAYS = 365L

private val json = Json { ignoreUnknownKeys = true }

@Serializable
private data class PriceAnswer(val bitcoin: Price) {
    @Serializable
    data class Price(val usd: Double, val chf: Double, @SerialName("last_updated_at") val updatedAt: Long)
}

@Serializable
private data class ChartAnswer(val prices: List<List<Double>>)

/** Funktioniert ohne Schlüssel, erlaubt aber nur wenige Abrufe pro Minute. */
class CoinGecko(private val get: HttpGet) : MarketData {
    override val source = MarketSource.COINGECKO

    override suspend fun price(): LivePrice {
        val url = "$BASE/simple/price?ids=bitcoin&vs_currencies=usd,chf&include_last_updated_at=true"
        val answer = parse { json.decodeFromString<PriceAnswer>(get(url, emptyMap())) }.bitcoin
        if (answer.usd <= 0 || answer.chf <= 0) throw MarketException(MarketProblem.UNREADABLE)
        return LivePrice(answer.usd, answer.updatedAt * 1000, francs = answer.chf / answer.usd)
    }

    /** Liefert einzelne Kurse: am letzten Tag alle 5 Minuten, bis 90 Tage stündlich. */
    override suspend fun spans(since: Long, now: Long): List<PriceSpan> {
        val days = ((now - since) / DAY_MS + 1).coerceIn(1, MAX_DAYS)
        return parse {
            json.decodeFromString<ChartAnswer>(
                get("$BASE/coins/bitcoin/market_chart?vs_currency=usd&days=$days", emptyMap()),
            ).prices.map { (time, price) -> PriceSpan(time.toLong(), price) }
        }.filter { it.time > since }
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
