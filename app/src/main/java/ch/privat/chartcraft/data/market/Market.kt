package ch.privat.chartcraft.data.market

import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.domain.PriceSpan

/** Zeitraum des Live-Charts. */
enum class ChartRange { DAY, WEEK, MONTH, YEAR }

/**
 * Bitcoin-Kurs in Dollar. [francs] ist der Wert eines Dollars in Franken, mit ihm rechnet das Live-Konto.
 * [isConverted]: Der Anbieter nennt nur einen Kurs in Franken, der Dollar-Kurs ist umgerechnet.
 */
data class LivePrice(val price: Double, val time: Long, val francs: Double, val isConverted: Boolean = false)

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
