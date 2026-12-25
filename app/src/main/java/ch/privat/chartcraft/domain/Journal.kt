package ch.privat.chartcraft.domain

/** Warum ein Trade eröffnet wurde. Die Namen sind gespeichert und dürfen nicht ändern. */
enum class Setup { TREND, PULLBACK, BREAKOUT, LEVEL, PATTERN, CANDLE, FIBONACCI, INDICATOR }

/** Was beim Handeln schiefging. Die Namen sind gespeichert und dürfen nicht ändern. */
enum class Mistake {
    NO_PLAN,
    TOO_EARLY,
    TOO_LATE,
    AGAINST_TREND,
    STOP_TOO_TIGHT,
    MOVED_STOP,
    TOO_LARGE,
    CLOSED_TOO_EARLY,
}

/** Alle Trades mit demselben Merkmal. [result] ist die Summe ihrer Ergebnisse. */
data class ResultGroup<T>(val key: T, val count: Int, val result: Double)

/** Fasst Ergebnisse nach Merkmal zusammen, das schlechteste zuerst. */
fun <T> resultsBy(trades: List<Pair<T, Double>>): List<ResultGroup<T>> = trades
    .groupBy({ it.first }, { it.second })
    .map { (key, results) -> ResultGroup(key, results.size, results.sum()) }
    .sortedBy { it.result }
