package ch.privat.chartcraft.data.market

import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.domain.PriceSpan
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val BASE = "https://api.coingecko.com/api/v3"
private const val HALF_HOUR_MS = 1_800_000L
private const val FOUR_HOURS_MS = 14_400_000L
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

/** Funktioniert ohne Schlüssel, erlaubt aber nur wenige Abrufe pro Minute und liefert kein Volumen. */
class CoinGecko(private val get: HttpGet) : MarketData {
    override val source = MarketSource.COINGECKO

    override suspend fun price(): LivePrice {
        val url = "$BASE/simple/price?ids=bitcoin&vs_currencies=usd,chf&include_last_updated_at=true"
        val answer = parse { json.decodeFromString<PriceAnswer>(get(url, emptyMap())) }.bitcoin
        if (answer.usd <= 0 || answer.chf <= 0) throw MarketException(MarketProblem.UNREADABLE)
        return LivePrice(answer.usd, answer.updatedAt * 1000, francs = answer.chf / answer.usd)
    }

    override suspend fun candles(range: ChartRange): PriceSeries {
        val (days, stepMs) = when (range) {
            ChartRange.DAY -> 1 to HALF_HOUR_MS
            ChartRange.WEEK -> 7 to FOUR_HOURS_MS
            ChartRange.MONTH -> 30 to FOUR_HOURS_MS
            ChartRange.YEAR -> 365 to 4 * DAY_MS
        }
        return parse {
            val rows = json.decodeFromString<List<List<Double>>>(
                get("$BASE/coins/bitcoin/ohlc?vs_currency=usd&days=$days", emptyMap()),
            )
            PriceSeries(
                candles = rows.map { (_, open, high, low, close) -> Candle(open, high, low, close, volume = 0) },
                // CoinGecko nennt laut Anleitung das Ende jeder Kerze.
                times = rows.map { it.first().toLong() - stepMs },
                stepMs = stepMs,
            )
        }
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
