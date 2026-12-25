package ch.privat.chartcraft.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Bedienelemente sind absichtlich grau. Farbe trägt immer eine Bedeutung, siehe [TradingColors]. */
internal val DarkScheme = darkColorScheme(
    primary = Color(0xFFE6E7E9),
    onPrimary = Color(0xFF141517),
    primaryContainer = Color(0xFF2E3135),
    onPrimaryContainer = Color(0xFFF1F2F3),
    secondary = Color(0xFFC4C7CC),
    onSecondary = Color(0xFF1D1F22),
    secondaryContainer = Color(0xFF2E3135),
    onSecondaryContainer = Color(0xFFE6E7E9),
    tertiary = Color(0xFFC4C7CC),
    onTertiary = Color(0xFF1D1F22),
    tertiaryContainer = Color(0xFF2E3135),
    onTertiaryContainer = Color(0xFFE6E7E9),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0D0E10),
    onBackground = Color(0xFFE6E7E9),
    surface = Color(0xFF111214),
    onSurface = Color(0xFFE6E7E9),
    surfaceVariant = Color(0xFF1F2124),
    onSurfaceVariant = Color(0xFFA4A8AF),
    surfaceDim = Color(0xFF0D0E10),
    surfaceBright = Color(0xFF2E3135),
    surfaceContainerLowest = Color(0xFF0D0E10),
    surfaceContainerLow = Color(0xFF141618),
    surfaceContainer = Color(0xFF181A1D),
    surfaceContainerHigh = Color(0xFF1F2124),
    surfaceContainerHighest = Color(0xFF292C30),
    outline = Color(0xFF7F848C),
    outlineVariant = Color(0xFF2E3135),
    inverseSurface = Color(0xFFE6E7E9),
    inverseOnSurface = Color(0xFF141517),
    inversePrimary = Color(0xFF2A2C30),
    surfaceTint = Color(0xFF111214),
    scrim = Color(0xFF000000),
)

internal val LightScheme = lightColorScheme(
    primary = Color(0xFF1B1D20),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE3E5E8),
    onPrimaryContainer = Color(0xFF1B1D20),
    secondary = Color(0xFF4B4F55),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3E5E8),
    onSecondaryContainer = Color(0xFF1B1D20),
    tertiary = Color(0xFF4B4F55),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE3E5E8),
    onTertiaryContainer = Color(0xFF1B1D20),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1B1D20),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1D20),
    surfaceVariant = Color(0xFFEDEEF0),
    onSurfaceVariant = Color(0xFF565A61),
    surfaceDim = Color(0xFFE3E5E8),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFAFB),
    surfaceContainer = Color(0xFFF5F6F7),
    surfaceContainerHigh = Color(0xFFEDEEF0),
    surfaceContainerHighest = Color(0xFFE3E5E8),
    outline = Color(0xFF71767E),
    outlineVariant = Color(0xFFD5D8DC),
    inverseSurface = Color(0xFF1B1D20),
    inverseOnSurface = Color(0xFFFFFFFF),
    inversePrimary = Color(0xFFE6E7E9),
    surfaceTint = Color(0xFFFFFFFF),
    scrim = Color(0xFF000000),
)

/** Farben mit fester Bedeutung. Dazu steht immer auch ein Vorzeichen, Symbol oder Text. */
@Immutable
data class TradingColors(
    val bullish: Color,
    val bullishContainer: Color,
    val onBullishContainer: Color,
    val bearish: Color,
    val bearishContainer: Color,
    val onBearishContainer: Color,
    val fibonacci: Color,
    val fibonacciContainer: Color,
    val onFibonacciContainer: Color,
    /** Liquidation, damit man sie nie mit dem Stop-Loss verwechselt. */
    val liquidation: Color,
    val chartGrid: Color,
    /** Eigene Zeichnungen. */
    val drawing: Color,
    /** Linien der Indikatoren, in fester Zuordnung. */
    val lines: List<Color>,
)

internal val DarkTradingColors = TradingColors(
    bullish = Color(0xFF3CCB8F),
    bullishContainer = Color(0xFF064E3B),
    onBullishContainer = Color(0xFFA7F3D0),
    bearish = Color(0xFFFF8080),
    bearishContainer = Color(0xFF881337),
    onBearishContainer = Color(0xFFFECDD3),
    fibonacci = Color(0xFFFBBF24),
    fibonacciContainer = Color(0xFF78350F),
    onFibonacciContainer = Color(0xFFFDE68A),
    liquidation = Color(0xFFCBA2FF),
    chartGrid = Color(0xFF1F2226),
    drawing = Color(0xFF7FB2FF),
    lines = listOf(Color(0xFF7FB2FF), Color(0xFFF2B27A), Color(0xFF63D2D6), Color(0xFFE79AD0)),
)

internal val LightTradingColors = TradingColors(
    bullish = Color(0xFF046C4E),
    bullishContainer = Color(0xFFD1FAE5),
    onBullishContainer = Color(0xFF064E3B),
    bearish = Color(0xFFC0262D),
    bearishContainer = Color(0xFFFFE4E6),
    onBearishContainer = Color(0xFF881337),
    fibonacci = Color(0xFF92400E),
    fibonacciContainer = Color(0xFFFEF3C7),
    onFibonacciContainer = Color(0xFF78350F),
    liquidation = Color(0xFF7A2BC4),
    chartGrid = Color(0xFFEDEEF0),
    drawing = Color(0xFF1F57C3),
    lines = listOf(Color(0xFF1F57C3), Color(0xFF9A4B00), Color(0xFF006B70), Color(0xFFA32079)),
)
