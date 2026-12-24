package ch.privat.chartcraft.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalTradingColors = staticCompositionLocalOf { LightTradingColors }
private val LocalNumberStyles = staticCompositionLocalOf { NumberStyles() }

@Composable
fun ChartCraftTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalTradingColors provides if (darkTheme) DarkTradingColors else LightTradingColors,
        LocalNumberStyles provides NumberStyles(),
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

object ChartCraftTheme {
    val trading: TradingColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTradingColors.current

    val numbers: NumberStyles
        @Composable
        @ReadOnlyComposable
        get() = LocalNumberStyles.current
}
