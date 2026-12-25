package ch.privat.chartcraft.domain

private const val TENKAN = 9
private const val KIJUN = 26
private const val SENKOU = 52

/** Werkzeuge, die nur in den Grafiken der Kapitel vorkommen. Die Namen stehen so in `cards.json`. */
enum class Study { VWAP, ICHIMOKU }

/** Eine Linie im Kursfeld. [name] steht über dem Chart. */
data class StudyLine(val name: String, val values: List<Double?>)

/** [cloud] sind die beiden Ränder der Ichimoku-Wolke. Sie reicht über die letzte Kerze hinaus. */
data class StudyValues(val lines: List<StudyLine>, val cloud: Pair<List<Double?>, List<Double?>>? = null) {
    /** Lässt die ersten [count] Kerzen weg, in denen die Linien noch nicht vollständig sind. */
    fun drop(count: Int) = StudyValues(
        lines = lines.map { it.copy(values = it.values.drop(count)) },
        cloud = cloud?.let { (a, b) -> a.drop(count) to b.drop(count) },
    )
}

/** So viele Kerzen braucht das Werkzeug, bis alle Linien da sind. */
val Study.warmUp: Int
    get() = when (this) {
        Study.VWAP -> 0
        Study.ICHIMOKU -> SENKOU + KIJUN - 1
    }

/** So viele Kerzen ragt das Werkzeug in die Zukunft. */
val Study.lead: Int
    get() = when (this) {
        Study.VWAP -> 0
        Study.ICHIMOKU -> KIJUN
    }

fun Study.valuesFor(candles: List<Candle>): StudyValues = when (this) {
    Study.VWAP -> StudyValues(listOf(StudyLine("VWAP", volumeWeightedAverage(candles))))
    Study.ICHIMOKU -> ichimoku(candles)
}

/** Alle Kerzen zählen als ein Tag, die Rechnung beginnt bei der ersten. */
internal fun volumeWeightedAverage(candles: List<Candle>): List<Double?> {
    var amount = 0.0
    var volume = 0L
    return candles.map { candle ->
        amount += (candle.high + candle.low + candle.close) / 3 * candle.volume
        volume += candle.volume
        if (volume > 0) amount / volume else null
    }
}

private fun ichimoku(candles: List<Candle>): StudyValues {
    val tenkan = rangeMiddle(candles, TENKAN)
    val kijun = rangeMiddle(candles, KIJUN)
    val shift = List<Double?>(KIJUN) { null }
    val first = shift + tenkan.zip(kijun) { a, b -> if (a != null && b != null) (a + b) / 2 else null }
    val second = shift + rangeMiddle(candles, SENKOU)
    return StudyValues(listOf(StudyLine("Tenkan $TENKAN", tenkan), StudyLine("Kijun $KIJUN", kijun)), first to second)
}

/** Mitte zwischen dem höchsten Hoch und dem tiefsten Tief der letzten [period] Kerzen. */
internal fun rangeMiddle(candles: List<Candle>, period: Int): List<Double?> = candles.indices.map { index ->
    if (index < period - 1) return@map null
    val window = candles.subList(index - period + 1, index + 1)
    (window.maxOf { it.high } + window.minOf { it.low }) / 2
}
