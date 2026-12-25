package ch.privat.chartcraft.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Ab dieser Schriftgrösse stehen Werte untereinander statt nebeneinander. */
const val LARGE_FONT = 1.2f

private const val MAX_FONT_SCALE = 1.5f

/** Schrift wächst nur bis zum 1.5-Fachen mit. Nur für kurze Beschriftungen, die sonst abgeschnitten wären. */
@Composable
fun LimitedFontScale(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val limited = Density(density.density, fontScale = density.fontScale.coerceAtMost(MAX_FONT_SCALE))
    CompositionLocalProvider(LocalDensity provides limited, content = content)
}
