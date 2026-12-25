package ch.privat.chartcraft.ui.theme

import ch.privat.chartcraft.data.user.CandleColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import ch.privat.chartcraft.domain.DrawingColor

/** Nachtblau mit einem einzigen Akzent für das, was man antippen kann. Kursfarben stehen in [TradingColors]. */
internal val DarkScheme = darkColorScheme(
    primary = Color(0xFF5CD3E6),
    onPrimary = Color(0xFF04202A),
    primaryContainer = Color(0xFF17404F),
    onPrimaryContainer = Color(0xFFC6F1F9),
    secondary = Color(0xFFB9C5DB),
    onSecondary = Color(0xFF101A2E),
    secondaryContainer = Color(0xFF22304C),
    onSecondaryContainer = Color(0xFFEEF2FA),
    tertiary = Color(0xFFB9C5DB),
    onTertiary = Color(0xFF101A2E),
    tertiaryContainer = Color(0xFF22304C),
    onTertiaryContainer = Color(0xFFEEF2FA),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF7A1B22),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0A1020),
    onBackground = Color(0xFFEEF2FA),
    surface = Color(0xFF0A1020),
    onSurface = Color(0xFFEEF2FA),
    // Nicht gleich wie surfaceContainer: Material leitet die Textfarbe aus dem Wert der Fläche ab.
    surfaceVariant = Color(0xFF151E32),
    onSurfaceVariant = Color(0xFF9DAAC3),
    surfaceDim = Color(0xFF070C18),
    surfaceBright = Color(0xFF28334D),
    surfaceContainerLowest = Color(0xFF070C18),
    surfaceContainerLow = Color(0xFF0F1728),
    surfaceContainer = Color(0xFF131B2E),
    surfaceContainerHigh = Color(0xFF18223A),
    surfaceContainerHighest = Color(0xFF202B45),
    outline = Color(0xFF7C8AA6),
    outlineVariant = Color(0xFF28334D),
    inverseSurface = Color(0xFFEEF2FA),
    inverseOnSurface = Color(0xFF0A1020),
    inversePrimary = Color(0xFF0B6B7D),
    surfaceTint = Color(0xFF0A1020),
    scrim = Color(0xFF000000),
)

internal val LightScheme = lightColorScheme(
    primary = Color(0xFF0B6B7D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD2EFF5),
    onPrimaryContainer = Color(0xFF053842),
    secondary = Color(0xFF3E4E6B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E9F3),
    onSecondaryContainer = Color(0xFF0F1A30),
    tertiary = Color(0xFF3E4E6B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE2E9F3),
    onTertiaryContainer = Color(0xFF0F1A30),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF0F1A30),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F1A30),
    surfaceVariant = Color(0xFFEFF3F9),
    onSurfaceVariant = Color(0xFF51607B),
    surfaceDim = Color(0xFFE2E9F3),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFD),
    surfaceContainer = Color(0xFFF1F5FA),
    surfaceContainerHigh = Color(0xFFEAF0F7),
    surfaceContainerHighest = Color(0xFFE2E9F3),
    outline = Color(0xFF66758F),
    outlineVariant = Color(0xFFD3DBE8),
    inverseSurface = Color(0xFF0F1A30),
    inverseOnSurface = Color(0xFFFFFFFF),
    inversePrimary = Color(0xFF5CD3E6),
    surfaceTint = Color(0xFFFFFFFF),
    scrim = Color(0xFF000000),
)

/** Farben mit fester Bedeutung. Dazu steht immer auch ein Vorzeichen, Symbol oder Text. */
@Immutable
data class TradingColors(
    val bullish: Color,
    /** Schrift auf [bullish], für Knöpfe und Preisschilder. */
    val onBullish: Color,
    val bearish: Color,
    val onBearish: Color,
    val fibonacci: Color,
    val fibonacciContainer: Color,
    val onFibonacciContainer: Color,
    /** Liquidation, damit man sie nie mit dem Stop-Loss verwechselt. */
    val liquidation: Color,
    val chartGrid: Color,
    /** Eigene Zeichnungen. */
    val drawing: Color,
    /** Wählbare Farben für Zeichnungen, in der Reihenfolge von [DrawingColor]. */
    val drawingColors: List<Color>,
    /** Linien der Indikatoren, in fester Zuordnung. */
    val lines: List<Color>,
)

internal val DarkTradingColors = TradingColors(
    bullish = Color(0xFF2CC295),
    onBullish = Color(0xFF06130E),
    bearish = Color(0xFFFF6B7A),
    onBearish = Color(0xFF22060A),
    fibonacci = Color(0xFFF2B84B),
    fibonacciContainer = Color(0xFF5C3A0A),
    onFibonacciContainer = Color(0xFFFCE3AE),
    liquidation = Color(0xFFC9A2FF),
    chartGrid = Color(0xFF17213A),
    drawing = Color(0xFF86B4FF),
    drawingColors = listOf(
        Color(0xFF86B4FF), Color(0xFF5CD3E6), Color(0xFFF2B84B), Color(0xFFF58F54),
        Color(0xFFF08CC8), Color(0xFFC8A07E), Color(0xFF9DAAC3), Color(0xFFEEF2FA),
    ),
    lines = listOf(Color(0xFF86B4FF), Color(0xFFF2B27A), Color(0xFF63D2D6), Color(0xFFE79AD0)),
)

internal val LightTradingColors = TradingColors(
    bullish = Color(0xFF08704F),
    onBullish = Color(0xFFFFFFFF),
    bearish = Color(0xFFBE2A38),
    onBearish = Color(0xFFFFFFFF),
    fibonacci = Color(0xFF8A5300),
    fibonacciContainer = Color(0xFFFCEFD2),
    onFibonacciContainer = Color(0xFF5C3700),
    liquidation = Color(0xFF7A2BC4),
    chartGrid = Color(0xFFEAF0F7),
    drawing = Color(0xFF1F57C3),
    drawingColors = listOf(
        Color(0xFF1F57C3), Color(0xFF0B6B7D), Color(0xFF8A5300), Color(0xFFB4430A),
        Color(0xFFA32079), Color(0xFF6B4A32), Color(0xFF66758F), Color(0xFF0F1A30),
    ),
    lines = listOf(Color(0xFF1F57C3), Color(0xFF9A4B00), Color(0xFF006B70), Color(0xFFA32079)),
)

internal fun tradingColors(isDark: Boolean, candleColors: CandleColors): TradingColors = when (candleColors) {
    CandleColors.GREEN_RED -> if (isDark) DarkTradingColors else LightTradingColors
    CandleColors.BLUE_ORANGE -> if (isDark) DarkBlueOrange else LightBlueOrange
}

private val DarkBlueOrange = DarkTradingColors.copy(
    bullish = Color(0xFF5FA2FF),
    onBullish = Color(0xFF04101F),
    bearish = Color(0xFFFF9A3D),
    onBearish = Color(0xFF241000),
)

private val LightBlueOrange = LightTradingColors.copy(
    bullish = Color(0xFF1556B8),
    bearish = Color(0xFFA04400),
)
