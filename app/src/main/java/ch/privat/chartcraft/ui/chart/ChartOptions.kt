package ch.privat.chartcraft.ui.chart

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/** Was die Einstellungen für alle Charts der App festlegen. */
@Immutable
data class ChartOptions(val showsGrid: Boolean = true, val showsLoupe: Boolean = true, val showsEvents: Boolean = true)

val LocalChartOptions = staticCompositionLocalOf { ChartOptions() }
