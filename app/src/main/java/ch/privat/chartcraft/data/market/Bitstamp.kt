package ch.privat.chartcraft.data.market

import ch.privat.chartcraft.domain.Candle
import kotlin.math.roundToLong
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val BASE = "https://www.bitstamp.net/api/v2/ohlc/btcusd/"

/** Mehr Kerzen gibt es pro Abruf nicht. */
internal const val BITSTAMP_PAGE = 1_000

private val json = Json { ignoreUnknownKeys = true }

@Serializable
private data class OhlcAnswer(val data: Data) {
    @Serializable
    data class Data(val ohlc: List<Row>)

    @Serializable
    data class Row(
        val timestamp: Long,
        val open: Double,
        val high: Double,
        val low: Double,
        val close: Double,
        val volume: Double,
    )
}

/** Kerze mit ihrem Beginn in UTC-Millisekunden. */
internal data class TimedCandle(val time: Long, val candle: Candle)

/**
 * Kerzen in Dollar von der Börse Bitstamp, ohne Schlüssel. Von dort stammt auch die mitgelieferte Kursgeschichte,
 * darum passen beide ohne Sprung aneinander.
 */
internal class Bitstamp(private val get: HttpGet) {
    /**
     * Die neusten [limit] Kerzen bis und mit [end], die älteste zuerst. Die laufende Kerze gehört dazu.
     * Fehler wie bei [MarketData].
     */
    suspend fun candles(stepMs: Long, limit: Int, end: Long? = null): List<TimedCandle> = parse {
        val until = if (end == null) "" else "&end=${end / 1000}"
        json.decodeFromString<OhlcAnswer>(get("$BASE?step=${stepMs / 1000}&limit=$limit$until", emptyMap())).data.ohlc
            // Das Volumen steht wie in der mitgelieferten Geschichte in Hundertstel-Bitcoin.
            .map {
                val candle = Candle(it.open, it.high, it.low, it.close, (it.volume * 100).roundToLong())
                TimedCandle(it.timestamp * 1000, candle)
            }
            // Vor dem ersten Handel nennt die Quelle leere Kerzen.
            .filter { it.candle.low > 0 }
            .sortedBy { it.time }
    }
}
