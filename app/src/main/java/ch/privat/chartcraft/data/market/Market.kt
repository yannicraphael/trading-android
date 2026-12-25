package ch.privat.chartcraft.data.market

import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.domain.PriceSpan

/** Zeitraum des Live-Charts. */
enum class ChartRange { DAY, WEEK, MONTH, YEAR }

/** Bitcoin-Kurs in Franken. */
data class LivePrice(val price: Double, val time: Long)

enum class MarketSource { COINGECKO, BITPANDA }

enum class MarketProblem {
    OFFLINE,
    TOO_MANY_REQUESTS,
    KEY_REJECTED,
    RIGHT_MISSING,
    PAIR_MISSING,
    UNREADABLE,
}

class MarketException(val problem: MarketProblem, cause: Throwable? = null) :
    Exception("Kursabfrage fehlgeschlagen: $problem", cause)

/** Alle Abfragen werfen bei einem Fehler [MarketException]. Kurse bleiben nur im Arbeitsspeicher. */
interface MarketData {
    val source: MarketSource

    suspend fun price(): LivePrice

    /** Die älteste Kerze zuerst. */
    suspend fun candles(range: ChartRange): PriceSeries

    /** Kursspannen seit [since], so fein wie die Quelle sie liefert. */
    suspend fun spans(since: Long, now: Long): List<PriceSpan>
}
