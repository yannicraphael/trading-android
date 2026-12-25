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

/** Derselbe Ausschnitt nach neuen Kerzen. Links können welche wegfallen, dann rutscht alles nach links. */
internal fun ChartViewport.stay(old: PriceSeries, new: PriceSeries, total: Int): ChartViewport =
    panBy(((old.times.first() - new.times.first()) / new.stepMs).toFloat(), total)

/** Ab diesem Tempo wäre eine Kerze schon da, bevor die Bewegung zur vorherigen endet. */
private const val FAST = 4

internal val ReplayState.isFast: Boolean get() = isPlaying && speed.perSecond >= FAST

/** Eine einzelne neue Kerze gleitet herein. Bei schnellem Abspielen und grösseren Sprüngen steht sie sofort da. */
internal fun ReplayState.glides(from: ChartViewport, to: ChartViewport): Boolean =
    !isFast && abs(to.firstIndex - from.firstIndex) in 0.01f..1.5f
