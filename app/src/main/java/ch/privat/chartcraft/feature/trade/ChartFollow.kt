package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.ui.chart.ChartViewport
import kotlin.math.abs

/**
 * Ausschnitt nach neuen Kerzen, ohne die Vergrösserung zu ändern. War die neueste Kerze zu sehen, läuft er mit,
 * sonst bleibt er an derselben Zeit stehen.
 */
internal fun ChartViewport.follow(old: PriceSeries, new: PriceSeries, total: Int): ChartViewport {
    if (old.times.isEmpty() || new.times.isEmpty()) return ChartViewport.latest(total)
    if (lastIndex < old.times.size) return stay(old, new, total)
    return panBy((new.times.size - old.times.size).toFloat(), total)
}

/** Derselbe Ausschnitt nach neuen Kerzen. Links können welche wegfallen oder dazukommen, dann rutscht er mit. */
internal fun ChartViewport.stay(old: PriceSeries, new: PriceSeries, total: Int): ChartViewport {
    // Monate sind ungleich lang, darum zählt wenn möglich die Nummer und nicht die Zeit.
    val before = new.times.binarySearch(old.times.first())
    val removed = old.times.binarySearch(new.times.first())
    val shift = when {
        before >= 0 -> before
        removed >= 0 -> -removed
        else -> ((old.times.first() - new.times.first()) / new.stepMs).toInt()
    }
    return panBy(shift.toFloat(), total)
}

/** Ab diesem Tempo wäre eine Kerze schon da, bevor die Bewegung zur vorherigen endet. */
private const val FAST = 4

internal val ReplayState.isFast: Boolean get() = isPlaying && speed.perSecond >= FAST

/** Eine einzelne neue Kerze gleitet herein. Bei schnellem Abspielen und grösseren Sprüngen steht sie sofort da. */
internal fun ReplayState.glides(from: ChartViewport, to: ChartViewport): Boolean =
    !isFast && abs(to.firstIndex - from.firstIndex) in 0.01f..1.5f
