package ch.privat.chartcraft.data.market

import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.feature.trade.nameOfSentiment
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Antworten im Aufbau der echten vom 25. Dezember 2026, mit erfundenen Zahlen. */
class MoodTest {
    private val sentiment = """{"name":"Fear and Greed Index","data":[{"value":"15","timestamp":"1"},{"value":"23"}]}"""
    private val global = """{"data":{"coins":1,"market_cap_percentage":{"btc":54.5,"eth":12.1}}}"""
    private val contracts = """[
        {"market":"A","index_id":"BTC","contract_type":"perpetual","funding_rate":0.01,"open_interest":2000000000.0},
        {"market":"B","index_id":"BTC","contract_type":"perpetual","funding_rate":-0.5,"open_interest":null},
        {"market":"C","index_id":"BTC","contract_type":"perpetual","funding_rate":0.004,"open_interest":500000000},
        {"market":"D","index_id":"BTC","contract_type":"futures","funding_rate":9,"open_interest":9e12},
        {"market":"E","index_id":"ETH","contract_type":"perpetual","funding_rate":9,"open_interest":9e12}
    ]"""
    private var now = 0L
    private var calls = 0

    private fun repository(sentiment: String = this.sentiment, global: String = this.global) = MoodRepository(
        get = { url, _ ->
            calls++
            when {
                "alternative" in url -> sentiment
                "global" in url -> global
                else -> contracts
            }
        },
        now = { now },
    )

    @Test
    fun liestAlleQuellenUndMerktSieSich() = runBlocking {
        val repository = repository()
        val expected = MarketMood(Sentiment(15, 23), Derivatives(0.00004, 2.5e9), 0.545)
        assertEquals(expected, repository.mood())
        repository.mood()
        assertEquals(3, calls)
        now += 16 * MINUTE_MS
        repository.mood()
        assertEquals(6, calls)
    }

    @Test
    fun eineKaputteQuelleNimmtDenAnderenNichts() = runBlocking {
        val mood = repository(sentiment = "<html>", global = """{"data":{"market_cap_percentage":{}}}""").mood()
        assertNull(mood.sentiment)
        assertNull(mood.dominance)
        assertEquals(2.5e9, checkNotNull(mood.derivatives).openInterest, 0.0)
        assertTrue(MarketMood(null, null, null).isEmpty)
    }

    @Test
    fun bezeichnungenUndZahlen() {
        assertEquals(R.string.sentiment_extreme_fear, nameOfSentiment(24))
        assertEquals(R.string.sentiment_neutral, nameOfSentiment(50))
        assertEquals(R.string.sentiment_extreme_greed, nameOfSentiment(76))
        assertEquals("+0.0040\u00A0%", NumberFormat.funding(0.00004))
        assertEquals("2.5\u00A0Mrd.\u00A0USD", NumberFormat.billions(2.5e9))
    }
}
