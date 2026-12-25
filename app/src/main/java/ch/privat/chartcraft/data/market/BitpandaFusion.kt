package ch.privat.chartcraft.data.market

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val BASE = "https://api.fusion.bitpanda.com/v1"
private const val DOLLAR_PAIR = "BTC-USD"
private const val FRANC_PAIR = "BTC-CHF"
private const val RATE_MAX_AGE_MS = 30 * MINUTE_MS

private val json = Json { ignoreUnknownKeys = true }

@Serializable
private data class Ticker(val pair: String, val price: String)

@Serializable
private data class TradingPair(val pair: String)

/**
 * Kurs in Dollar. Führt Bitpanda Bitcoin nur in Franken, rechnet die Klasse ihn um. Den Wechselkurs nennt CoinGecko.
 *
 * Nur Kurse. Aufträge kennt diese Klasse absichtlich nicht, das Demokonto löst nie einen echten Handel aus.
 * Anleitung: docs.fusion.bitpanda.com
 */
class BitpandaFusion(
    private val apiKey: String,
    private val get: HttpGet,
    private val now: () -> Long = System::currentTimeMillis,
) : MarketData {
    override val source = MarketSource.BITPANDA

    private val headers get() = mapOf("x-api-key" to apiKey)

    private val coinGecko = CoinGecko(get)
    private var hasDollars: Boolean? = null
    private var rate: LivePrice? = null
    private var ratedAt = 0L

    suspend fun checkPair() {
        if (pair() == FRANC_PAIR && !isListed(FRANC_PAIR)) throw MarketException(MarketProblem.PAIR_MISSING)
    }

    private suspend fun pair(): String {
        val dollars = hasDollars ?: isListed(DOLLAR_PAIR).also { hasDollars = it }
        return if (dollars) DOLLAR_PAIR else FRANC_PAIR
    }

    /** Ein unbekanntes Paar beantwortet Bitpanda laut Anleitung mit demselben Fehler wie falsche Angaben. */
    private suspend fun isListed(pair: String): Boolean = try {
        parse { json.decodeFromString<List<TradingPair>>(get("$BASE/pairs?pair=$pair", headers)) }.any { it.pair == pair }
    } catch (e: MarketException) {
        if (e.problem != MarketProblem.PAIR_MISSING && e.problem != MarketProblem.UNREADABLE) throw e
        false
    }

    /** Wert eines Dollars in Franken. Er ändert langsam, darum genügt bei einem Fehler auch ein älterer. */
    private suspend fun francs(): Double {
        val known = rate
        if (known != null && now() - ratedAt < RATE_MAX_AGE_MS) return known.francs
        return try {
            coinGecko.price().also {
                rate = it
                ratedAt = now()
            }.francs
        } catch (e: MarketException) {
            known?.francs ?: throw e
        }
    }

    /** Mittelkurs zwischen Kauf und Verkauf. Bitpanda nennt keine Zeit dazu, darum gilt jene der Abfrage. */
    override suspend fun price(): LivePrice {
        val pair = pair()
        val francs = francs()
        val price = parse {
            json.decodeFromString<List<Ticker>>(get("$BASE/tickers?pair=$pair", headers)).find { it.pair == pair }
                ?.price?.toDouble()
        } ?: throw MarketException(MarketProblem.PAIR_MISSING)
        val isConverted = pair == FRANC_PAIR
        return LivePrice(if (isConverted) price / francs else price, now(), francs, isConverted)
    }
}
