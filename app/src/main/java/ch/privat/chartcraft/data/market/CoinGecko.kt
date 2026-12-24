package ch.privat.chartcraft.data.market

import ch.privat.chartcraft.domain.Candle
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
    data class Price(val chf: Double, @SerialName("last_updated_at") val updatedAt: Long)
}

@Serializable
private data class ChartAnswer(val prices: List<List<Double>>)

/** Funktioniert ohne Schlüssel, erlaubt aber nur wenige Abrufe pro Minute und liefert kein Volumen. */
class CoinGecko(private val get: HttpGet) : MarketData {
    override val source = MarketSource.COINGECKO

    override suspend fun price(): LivePrice {
        val url = "$BASE/simple/price?ids=bitcoin&vs_currencies=chf&include_last_updated_at=true"
        val answer = parse { json.decodeFromString<PriceAnswer>(get(url, emptyMap())) }.bitcoin
        return LivePrice(answer.chf, answer.updatedAt * 1000)
    }

    override suspend fun candles(range: ChartRange): List<Candle> {
        val days = when (range) {
            ChartRange.DAY -> 1
            ChartRange.WEEK -> 7
            ChartRange.MONTH -> 30
            ChartRange.YEAR -> 365
        }
        return parse {
            json.decodeFromString<List<List<Double>>>(
                get("$BASE/coins/bitcoin/ohlc?vs_currency=chf&days=$days", emptyMap()),
            ).map { (_, open, high, low, close) -> Candle(open, high, low, close, volume = 0) }
        }
    }

    /** Liefert einzelne Kurse: am letzten Tag alle 5 Minuten, bis 90 Tage stündlich. */
    override suspend fun spans(since: Long, now: Long): List<PriceSpan> {
        val days = ((now - since) / DAY_MS + 1).coerceIn(1, MAX_DAYS)
        return parse {
            json.decodeFromString<ChartAnswer>(
                get("$BASE/coins/bitcoin/market_chart?vs_currency=chf&days=$days", emptyMap()),
            ).prices.map { (time, price) -> PriceSpan(time.toLong(), price, price) }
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
