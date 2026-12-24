package ch.privat.chartcraft.domain

val RETRACEMENT_RATIOS = listOf(0.236, 0.382, 0.5, 0.618, 0.786)
val EXTENSION_RATIOS = listOf(1.272, 1.618, 2.618)
val PROJECTION_RATIOS = listOf(0.618, 1.0, 1.272, 1.618, 2.618)
val EXPANSION_RATIOS = listOf(1.272, 1.618, 2.618)

/**
 * Bewegung von [start] nach [end]. Gilt für Auf- und Abwärtsbewegungen.
 * Über 1.0 ist es eine Extension: Die Korrektur läuft über den Anfang der Bewegung hinaus.
 */
fun retracement(start: Double, end: Double, ratio: Double): Double = end - ratio * (end - start)

/** Drei Punkte: Bewegung [a] nach [b], Korrektur bis [c], Ziel in Richtung der Bewegung. */
fun projection(a: Double, b: Double, c: Double, ratio: Double): Double = c + ratio * (b - a)

/** Verlängert die Bewegung von [start] nach [end] direkt an ihrem Ende. 1.0 ist das Ende selbst. */
fun expansion(start: Double, end: Double, ratio: Double): Double = end + (ratio - 1) * (end - start)

data class FibLevel(val sourceId: String, val ratio: Double, val price: Double)

data class FibCluster(val low: Double, val high: Double, val levels: List<FibLevel>)

/** Zonen von höchstens [tolerance] Breite mit Niveaus aus mindestens zwei verschiedenen Zeichnungen. */
fun findClusters(levels: List<FibLevel>, tolerance: Double): List<FibCluster> {
    val sorted = levels.sortedBy { it.price }
    val result = mutableListOf<FibCluster>()
    var i = 0
    while (i < sorted.size) {
        val group = sorted.drop(i).takeWhile { it.price - sorted[i].price <= tolerance }
        if (group.map { it.sourceId }.distinct().size >= 2) {
            result += FibCluster(group.first().price, group.last().price, group)
            i += group.size
        } else {
            i++
        }
    }
    return result
}
