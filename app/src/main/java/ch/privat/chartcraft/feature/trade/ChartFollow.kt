package ch.privat.chartcraft.feature.trade

import ch.privat.chartcraft.domain.PriceSeries
import ch.privat.chartcraft.ui.chart.ChartViewport

/**
 * Ausschnitt nach neuen Kerzen, ohne die Vergrösserung zu ändern. War die neueste Kerze zu sehen, läuft er mit,
 * sonst bleibt er an derselben Zeit stehen.
 */
internal fun ChartViewport.follow(old: PriceSeries, new: PriceSeries, total: Int): ChartViewport {
    if (old.times.isEmpty() || new.times.isEmpty()) return ChartViewport.latest(total)
    val moved = if (lastIndex >= old.times.size) {
        new.times.size - old.times.size
    } else {
        // Am Anfang können Kerzen wegfallen, dann rutscht alles nach links.
        ((old.times.first() - new.times.first()) / new.stepMs).toInt()
    }
    return panBy(moved.toFloat(), total)
}
