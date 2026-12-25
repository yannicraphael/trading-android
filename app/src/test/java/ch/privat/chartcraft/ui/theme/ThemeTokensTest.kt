package ch.privat.chartcraft.ui.theme

import ch.privat.chartcraft.data.user.CandleColors
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import ch.privat.chartcraft.domain.DrawingColor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sichert die Kontraste aus Kapitel 2.2 des Briefs (WCAG AA). */
class ThemeTokensTest {

    @Test
    fun kontrasteImDarkMode() = CandleColors.entries.forEach {
        checkContrasts(DarkScheme, tradingColors(isDark = true, it))
    }

    @Test
    fun kontrasteImLightMode() = CandleColors.entries.forEach {
        checkContrasts(LightScheme, tradingColors(isDark = false, it))
    }

    @Test
    fun zahlenStilHatImmerTnum() {
        val numbers = NumberStyles()
        listOf(numbers.large, numbers.medium, numbers.compact, numbers.small).forEach {
            assertEquals("tnum", it.fontFeatureSettings)
        }
    }

    private fun checkContrasts(scheme: ColorScheme, trading: TradingColors) {
        val surfaces = listOf(
            scheme.background,
            scheme.surface,
            scheme.surfaceContainer,
            scheme.surfaceContainerHigh,
            scheme.surfaceContainerHighest,
        )
        val textColors = mapOf(
            "onSurface" to scheme.onSurface,
            "onSurfaceVariant" to scheme.onSurfaceVariant,
            "primary" to scheme.primary,
            "error" to scheme.error,
            "bullish" to trading.bullish,
            "bearish" to trading.bearish,
            "fibonacci" to trading.fibonacci,
            "liquidation" to trading.liquidation,
            "drawing" to trading.drawing,
        )
        textColors.forEach { (name, color) ->
            surfaces.forEach { assertContrast(name, color, it, TEXT_MINIMUM) }
        }
        trading.lines.forEach { assertContrast("Linie", it, scheme.surface, TEXT_MINIMUM) }
        assertEquals(DrawingColor.entries.size, trading.drawingColors.size)
        trading.drawingColors.zip(DrawingColor.entries).forEach { (color, name) ->
            assertContrast("Zeichnung $name", color, scheme.surface, TEXT_MINIMUM)
        }
        assertEquals("Vorgabe für Linien", trading.drawing, trading.drawingColors[DrawingColor.BLUE.ordinal])
        assertEquals("Vorgabe für Niveaus", trading.fibonacci, trading.drawingColors[DrawingColor.AMBER.ordinal])
        surfaces.forEach { assertContrast("outline", scheme.outline, it, GRAPHIC_MINIMUM) }

        assertContrast("onPrimary", scheme.onPrimary, scheme.primary, TEXT_MINIMUM)
        assertContrast("onSecondary", scheme.onSecondary, scheme.secondary, TEXT_MINIMUM)
        assertContrast("onError", scheme.onError, scheme.error, TEXT_MINIMUM)
        assertContrast("onPrimaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer, TEXT_MINIMUM)
        assertContrast("onSecondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer, TEXT_MINIMUM)
        assertContrast("onErrorContainer", scheme.onErrorContainer, scheme.errorContainer, TEXT_MINIMUM)
        assertContrast("onBullish", trading.onBullish, trading.bullish, TEXT_MINIMUM)
        assertContrast("onBearish", trading.onBearish, trading.bearish, TEXT_MINIMUM)
        assertContrast("onFibonacciContainer", trading.onFibonacciContainer, trading.fibonacciContainer, TEXT_MINIMUM)
    }

    private fun assertContrast(name: String, foreground: Color, background: Color, minimum: Double) {
        val a = luminance(foreground)
        val b = luminance(background)
        val contrast = (max(a, b) + 0.05) / (min(a, b) + 0.05)
        assertTrue("$name: Kontrast $contrast ist kleiner als $minimum", contrast >= minimum)
    }

    private fun luminance(color: Color): Double =
        0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)

    private fun linear(channel: Float): Double {
        val value = channel.toDouble()
        return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
    }

    private companion object {
        const val TEXT_MINIMUM = 4.5
        const val GRAPHIC_MINIMUM = 3.0
    }
}
