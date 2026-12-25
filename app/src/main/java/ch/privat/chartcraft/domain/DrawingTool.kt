package ch.privat.chartcraft.domain

import kotlin.math.abs

/** So viele Kerzen links und rechts vom Finger zählen beim Einrasten mit. */
private const val SNAP_CANDLES = 2
private const val CLUSTER_IN_RANGES = 0.25

/** Weiter entfernte Cluster würden den Chart zusammendrücken. */
private const val CLUSTER_REACH = 0.35

/** Abstand des vorgeschlagenen Ziels vom Einstieg, gemessen am Stop-Loss, und Breite des Plans in Kerzen. */
private const val PLAN_REWARD = 2
private const val PLAN_CANDLES = 12
private const val LOWEST_TARGET = 0.1

/** Werkzeuge im Chart. [points] ist die Anzahl Punkte einer fertigen Zeichnung, [taps] die Anzahl, die man antippt. */
enum class DrawingTool(val points: Int, val taps: Int = points) {
    TREND_LINE(2),
    HORIZONTAL_LINE(1),
    RAY(2),
    CHANNEL(3),
    RECTANGLE(2),
    MEASURE(2),
    FIB_RETRACEMENT(2),
    FIB_EXTENSION(2),
    FIB_PROJECTION(3),
    FIB_EXPANSION(2),

    /** Das Ziel ergibt sich aus den ersten zwei Punkten und lässt sich danach ziehen. */
    PLAN(3, taps = 2),
    ;

    /** Alle Punkte der Zeichnung aus den angetippten. */
    fun completed(tapped: List<Anchor>): List<Anchor> {
        if (this != PLAN || tapped.size != taps) return tapped
        val (entry, stop) = tapped
        val target = entry.price + PLAN_REWARD * (entry.price - stop.price)
        // Bei einem sehr weiten Short läge das Ziel sonst unter null.
        return listOf(entry, stop, Anchor(entry.index + PLAN_CANDLES, target.coerceAtLeast(entry.price * LOWEST_TARGET)))
    }

    /** null, wenn die Punkte keine sinnvolle Zeichnung ergeben, zum Beispiel zweimal derselbe Kurs. */
    fun create(id: String, at: List<Anchor>): Drawing? {
        if (at.size != points || (this != HORIZONTAL_LINE && !isUsable(at))) return null
        return when (this) {
            TREND_LINE -> Drawing.TrendLine(id, at[0], at[1])
            HORIZONTAL_LINE -> Drawing.HorizontalLine(id, at[0].price)
            RAY -> Drawing.Ray(id, at[0], at[1])
            CHANNEL -> Drawing.Channel(id, at[0], at[1], at[2])
            RECTANGLE -> Drawing.Rectangle(id, at[0], at[1])
            MEASURE -> Drawing.Measure(id, at[0], at[1])
            FIB_RETRACEMENT -> Drawing.FibRetracement(id, at[0], at[1])
            FIB_EXTENSION -> Drawing.FibExtension(id, at[0], at[1])
            FIB_PROJECTION -> Drawing.FibProjection(id, at[0], at[1], at[2])
            FIB_EXPANSION -> Drawing.FibExpansion(id, at[0], at[1])
            PLAN -> Drawing.Plan(id, at[0], at[1].copy(index = at[0].index), at[2])
        }
    }

    private fun isUsable(at: List<Anchor>): Boolean = when (this) {
        TREND_LINE, RAY, CHANNEL -> at[0].index != at[1].index
        MEASURE -> at[0] != at[1]
        // Stop-Loss und Ziel liegen auf verschiedenen Seiten des Einstiegs, und kein Preis ist negativ.
        PLAN -> (at[2].price - at[0].price) * (at[0].price - at[1].price) > 0 && at.all { it.price > 0 }
        else -> at[0].price != at[1].price
    }
}

/** Rückt einen angetippten Punkt auf das nächste Hoch oder Tief in seiner Umgebung. */
fun snapToExtreme(at: Anchor, candles: List<Candle>): Anchor {
    val near = (at.index - SNAP_CANDLES..at.index + SNAP_CANDLES).filter { it in candles.indices }
    val high = near.maxByOrNull { candles[it].high } ?: return at
    val low = near.minBy { candles[it].low }
    val top = Anchor(high, candles[high].high)
    val bottom = Anchor(low, candles[low].low)
    return if (abs(top.price - at.price) <= abs(bottom.price - at.price)) top else bottom
}

/** Wie stark Punkte an Eröffnung, Hoch, Tief und Schluss haften. */
enum class Magnet {
    OFF,
    WEAK,
    STRONG,
    ;

    fun next(): Magnet = entries[(ordinal + 1) % entries.size]
}

/** Haftet am nächsten Kurs derselben Kerze. Schwach nur, wenn er höchstens [reach] entfernt ist. */
fun Anchor.snapped(candles: List<Candle>, magnet: Magnet, reach: Double): Anchor {
    val candle = candles.getOrNull(index)
    if (candle == null || magnet == Magnet.OFF) return this
    val nearest = listOf(candle.high, candle.low, candle.close, candle.open).minBy { abs(it - price) }
    return if (magnet == Magnet.STRONG || abs(nearest - price) <= reach) copy(price = nearest) else this
}

/** Zonen in der Nähe des Kurses, in denen Niveaus aus mehreren Zeichnungen zusammenfallen. */
fun clusterZones(drawings: List<Drawing>, visible: List<Candle>, label: String): List<Drawing.Zone> {
    if (visible.isEmpty()) return emptyList()
    val low = visible.minOf { it.low }
    val high = visible.maxOf { it.high }
    val reach = (high - low) * CLUSTER_REACH
    val levels = drawings.flatMap { it.fibLevels() }.filter { it.price in low - reach..high + reach }
    return findClusters(levels, averageTrueRange(visible) * CLUSTER_IN_RANGES)
        .mapIndexed { index, cluster -> Drawing.Zone("cluster-$index", cluster.low, cluster.high, label) }
}
