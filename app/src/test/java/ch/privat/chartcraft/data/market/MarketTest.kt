package ch.privat.chartcraft.data.market

import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.PriceSpan
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Antworten im Aufbau der Anleitungen, mit erfundenen Zahlen. */
class MarketTest {
    private val requests = mutableListOf<Pair<String, Map<String, String>>>()

    private fun answering(vararg answers: Pair<String, String>): HttpGet = { url, headers ->
        requests += url to headers
        answers.first { (part, _) -> part in url }.second
    }

    @Test
    fun coinGeckoLiefertKursKerzenUndVerlauf() = runBlocking {
        val market = CoinGecko(
            answering(
                "simple/price" to """{"bitcoin":{"chf":70000.5,"last_updated_at":1766600000,"neu":1}}""",
                "ohlc" to "[[1766600000000,1.0,4.0,0.5,3.0],[1766601800000,3.0,5.0,2.0,2.5]]",
                "market_chart" to """{"prices":[[1000,10.0],[2000,11]],"market_caps":[],"total_volumes":[]}""",
            ),
        )
        assertEquals(LivePrice(70000.5, 1_766_600_000_000), market.price())
        val series = market.candles(ChartRange.DAY)
        assertEquals(listOf(Candle(1.0, 4.0, 0.5, 3.0, 0), Candle(3.0, 5.0, 2.0, 2.5, 0)), series.candles)
        assertEquals("Beginn der Kerze", listOf(1_766_598_200_000, 1_766_600_000_000), series.times)
        assertEquals(listOf(PriceSpan(2000, 11.0)), market.spans(since = 1000, now = 3000))
        assertTrue(requests.all { (url, headers) -> "chf" in url && headers.isEmpty() })
        assertTrue(requests.last().first.endsWith("days=1"))
    }

    @Test
    fun bitpandaLiefertKursKerzenUndVerlauf() = runBlocking {
        val bars = """[
            {"timestamp":1766600060,"open":2,"high":4,"low":1,"close":3,"volume":0.5},
            {"timestamp":1766600000,"open":1,"high":3,"low":1,"close":2,"volume":10}
        ]"""
        val ticker = """[{"pair":"BTC-CHF","price":"61500.00","high":"62000.00","low":"60000.00","volume":"25"}]"""
        val market = BitpandaFusion("geheim", answering("tickers" to ticker, "candles" to bars))
        assertEquals(61500.0, market.price().price, 0.0)
        val series = market.candles(ChartRange.WEEK)
        assertEquals(listOf(Candle(1.0, 3.0, 1.0, 2.0, 20), Candle(2.0, 4.0, 1.0, 3.0, 2)), series.candles)
        assertEquals(listOf(1_766_600_000_000, 1_766_600_060_000), series.times)
        val spans = market.spans(since = 1_766_600_030_000, now = 1_766_600_090_000)
        assertEquals(listOf(PriceSpan(1_766_600_060_000, 1.0, 4.0, 3.0)), spans)
        assertTrue("interval=1m" in requests.last().first)
        assertTrue(requests.all { (url, headers) -> headers["x-api-key"] == "geheim" && "geheim" !in url })
    }

    @Test
    fun langerVerlaufPasstInEinenAbruf() = runBlocking {
        val market = BitpandaFusion("k", answering("candles" to "[]"))
        val day = 86_400_000L
        market.spans(since = 0, now = 30 * day)
        assertTrue(requests.last().first, "interval=1h&limit=721" in requests.last().first)
        market.spans(since = 0, now = 5000 * day)
        assertTrue(requests.last().first, "interval=1d&limit=1440" in requests.last().first)
    }

    @Test
    fun unerwarteteAntwortenWerdenErkannt() {
        listOf("", "{}", "[]", """{"bitcoin":{}}""", "<html>").forEach { text ->
            assertEquals(text, MarketProblem.UNREADABLE, problem { CoinGecko(answering("" to text)).price() })
        }
        assertEquals(MarketProblem.UNREADABLE, problem { CoinGecko(answering("" to "[[1,2]]")).candles(ChartRange.DAY) })
        assertEquals(MarketProblem.PAIR_MISSING, problem { BitpandaFusion("k", answering("" to "[]")).price() })
        assertEquals(MarketProblem.TOO_MANY_REQUESTS, problemOf(429))
        assertEquals(MarketProblem.KEY_REJECTED, problemOf(401))
    }

    @Test
    fun paarWirdVorDemSpeichernGeprueft() = runBlocking {
        BitpandaFusion("geheim", answering("pairs?pair=BTC-CHF" to """[{"pair":"BTC-CHF","quoteAsset":"CHF"}]""")).checkPair()
        assertEquals("geheim", requests.single().second["x-api-key"])
        assertEquals(MarketProblem.PAIR_MISSING, problem { BitpandaFusion("k", answering("" to "[]")).checkPair() })
        assertEquals(MarketProblem.UNREADABLE, problem { BitpandaFusion("k", answering("" to "{}")).checkPair() })
    }

    private fun problem(block: suspend () -> Unit): MarketProblem? =
        (runCatching { runBlocking { block() } }.exceptionOrNull() as? MarketException)?.problem
}
