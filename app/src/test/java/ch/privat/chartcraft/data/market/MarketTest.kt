package ch.privat.chartcraft.data.market

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Antworten im Aufbau der Anleitungen, mit erfundenen Zahlen. */
class MarketTest {
    private val rate = "simple/price" to """{"bitcoin":{"usd":50000.0,"chf":40000.0,"last_updated_at":1}}"""
    private val requests = mutableListOf<Pair<String, Map<String, String>>>()

    private fun answering(vararg answers: Pair<String, String>): HttpGet = { url, headers ->
        requests += url to headers
        answers.first { (part, _) -> part in url }.second
    }

    @Test
    fun coinGeckoLiefertKurs() = runBlocking {
        val market = CoinGecko(
            answering(
                "simple/price" to """{"bitcoin":{"usd":80000.0,"chf":64000.0,"last_updated_at":1766600000,"neu":1}}""",
            ),
        )
        assertEquals(LivePrice(80000.0, 1_766_600_000_000, francs = 0.8), market.price())
        assertTrue(requests.all { (url, headers) -> "usd" in url && headers.isEmpty() })
    }

    @Test
    fun bitpandaLiefertKurs() = runBlocking {
        val ticker = """[{"pair":"BTC-USD","price":"61500.00","high":"62000.00","low":"60000.00","volume":"25"}]"""
        val pairs = """[{"pair":"BTC-USD"}]"""
        val market = BitpandaFusion("geheim", answering("pairs" to pairs, "tickers" to ticker, rate)) { 5 }
        assertEquals(LivePrice(61500.0, 5, francs = 0.8), market.price())
        assertTrue(requests.all { (url, headers) -> ("bitpanda" in url) == (headers["x-api-key"] == "geheim") && "geheim" !in url })
        assertEquals("Paar und Wechselkurs nur einmal", 2, requests.count { "pairs" in it.first || "coingecko" in it.first })
    }

    @Test
    fun ohneDollarPaarWirdDerKursUmgerechnet() = runBlocking {
        val market = BitpandaFusion(
            "geheim",
            answering(
                "pairs?pair=BTC-USD" to "[]",
                "tickers?pair=BTC-CHF" to """[{"pair":"BTC-CHF","price":"48000"}]""",
                rate,
            ),
        ) { 5 }
        assertEquals(LivePrice(60000.0, 5, francs = 0.8, isConverted = true), market.price())
        assertTrue(requests.all { (url, headers) -> "coingecko" !in url || headers.isEmpty() })
    }

    @Test
    fun unerwarteteAntwortenWerdenErkannt() {
        listOf("", "{}", "[]", """{"bitcoin":{}}""", "<html>").forEach { text ->
            assertEquals(text, MarketProblem.UNREADABLE, problem { CoinGecko(answering("" to text)).price() })
        }
        assertEquals(MarketProblem.UNREADABLE, problem { Bitstamp(answering("" to "[[1,2]]")).candles(60_000, 1) })
        assertEquals(MarketProblem.PAIR_MISSING, problem { BitpandaFusion("k", answering(rate, "" to "[]")).price() })
        assertEquals(MarketProblem.TOO_MANY_REQUESTS, problemOf(429))
        assertEquals(MarketProblem.KEY_REJECTED, problemOf(401))
    }

    @Test
    fun paarWirdVorDemSpeichernGeprueft() = runBlocking {
        BitpandaFusion("geheim", answering("pairs?pair=BTC-USD" to """[{"pair":"BTC-USD","quoteAsset":"USD"}]""")).checkPair()
        assertEquals("geheim", requests.single().second["x-api-key"])
        assertEquals(MarketProblem.PAIR_MISSING, problem { BitpandaFusion("k", answering("" to "[]")).checkPair() })
        assertEquals(MarketProblem.PAIR_MISSING, problem { BitpandaFusion("k", answering("" to "{}")).checkPair() })
        val offline: HttpGet = { _, _ -> throw MarketException(MarketProblem.OFFLINE) }
        assertEquals(MarketProblem.OFFLINE, problem { BitpandaFusion("k", offline).checkPair() })
    }

    private fun problem(block: suspend () -> Unit): MarketProblem? =
        (runCatching { runBlocking { block() } }.exceptionOrNull() as? MarketException)?.problem
}
