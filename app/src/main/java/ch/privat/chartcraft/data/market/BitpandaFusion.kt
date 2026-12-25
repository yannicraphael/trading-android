package ch.privat.chartcraft.data.market

import ch.privat.chartcraft.domain.Candle
import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.domain.PriceSpan
import kotlin.math.roundToLong
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val BASE = "https://api.fusion.bitpanda.com/v1"
private const val PAIR = "BTC-CHF"
private const val MINUTE_MS = 60_000L

/** Mehr Kerzen gibt es pro Abruf nicht. */
private const val MAX_BARS = 1440

/** Zeitangaben ab hier sind Millisekunden, darunter Sekunden. Die Anleitung lässt die Einheit offen. */
private const val FIRST_MILLIS = 100_000_000_000L

private val json = Json { ignoreUnknownKeys = true }

@Serializable
private data class Ticker(val pair: String, val price: String)

@Serializable
private data class TradingPair(val pair: String)

@Serializable
private data class Bar(
    val timestamp: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double = 0.0,
) {
    val millis: Long get() = if (timestamp < FIRST_MILLIS) timestamp * 1000 else timestamp
}

private enum class Interval(val label: String, val minutes: Long) {
    MINUTE("1m", 1),
    FIVE_MINUTES("5m", 5),
    QUARTER_HOUR("15m", 15),
    HOUR("1h", 60),
    FOUR_HOURS("4h", 240),
    DAY("1d", 1440),
}

/**
 * Nur Kurse. Aufträge kennt diese Klasse absichtlich nicht, das Demokonto löst nie einen echten Handel aus.
 * Anleitung: docs.fusion.bitpanda.com
 */
class BitpandaFusion(private val apiKey: String, private val get: HttpGet) : MarketData {
    override val source = MarketSource.BITPANDA

    private val headers get() = mapOf("x-api-key" to apiKey)

    /** Ein unbekanntes Paar beantwortet die Kursabfrage laut Anleitung mit demselben Fehler wie falsche Angaben. */
    suspend fun checkPair() = parse {
        val pairs = json.decodeFromString<List<TradingPair>>(get("$BASE/pairs?pair=$PAIR", headers))
        if (pairs.none { it.pair == PAIR }) throw MarketException(MarketProblem.PAIR_MISSING)
    }

    /** Mittelkurs zwischen Kauf und Verkauf. Bitpanda nennt keine Zeit dazu, darum gilt jene der Abfrage. */
    override suspend fun price(): LivePrice = parse {
        val tickers = json.decodeFromString<List<Ticker>>(get("$BASE/tickers?pair=$PAIR", headers))
        val price = tickers.find { it.pair == PAIR }?.price ?: throw MarketException(MarketProblem.PAIR_MISSING)
        LivePrice(price.toDouble(), System.currentTimeMillis())
    }

    override suspend fun candles(range: ChartRange): PriceSeries {
        val (interval, count) = when (range) {
            ChartRange.DAY -> Interval.QUARTER_HOUR to 96
            ChartRange.WEEK -> Interval.HOUR to 168
            ChartRange.MONTH -> Interval.FOUR_HOURS to 180
            ChartRange.YEAR -> Interval.DAY to 365
        }
        val bars = bars(interval, count)
        return PriceSeries(
            // Das Volumen in Franken, weil Bruchteile von Bitcoin gerundet verloren gingen.
            candles = bars.map { Candle(it.open, it.high, it.low, it.close, (it.volume * it.close).roundToLong()) },
            times = bars.map { it.millis },
            stepMs = interval.minutes * MINUTE_MS,
        )
    }

    /** Die feinste Einteilung, die den ganzen Zeitraum mit einem Abruf abdeckt. */
    override suspend fun spans(since: Long, now: Long): List<PriceSpan> {
        val minutes = (now - since) / MINUTE_MS + 1
        val interval = Interval.entries.firstOrNull { minutes < it.minutes * MAX_BARS } ?: Interval.DAY
        val count = (minutes / interval.minutes + 1).coerceAtMost(MAX_BARS.toLong()).toInt()
        // Die Kerze, in der die letzte Prüfung lag, enthält auch ältere Kurse und zählt darum nicht.
        return bars(interval, count).filter { it.millis >= since }
            .map { PriceSpan(it.millis, it.low, it.high, it.close) }
    }

    private suspend fun bars(interval: Interval, count: Int): List<Bar> = parse {
        json.decodeFromString<List<Bar>>(
            get("$BASE/candles/$PAIR?interval=${interval.label}&limit=$count", headers),
        ).sortedBy { it.timestamp }
    }
}
