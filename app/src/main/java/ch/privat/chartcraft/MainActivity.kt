package ch.privat.chartcraft

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.privat.chartcraft.data.user.Appearance
import ch.privat.chartcraft.ui.navigation.ChartCraftApp
import ch.privat.chartcraft.ui.theme.ChartCraftTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val container = (application as ChartCraftApplication).container
        val sameVersion = container.startedVersion.isSameAsBefore()
        // Der gemerkte Stand einer älteren Version kann Bereiche nennen, die es nicht mehr gibt.
        super.onCreate(savedInstanceState.takeIf { sameVersion })
        setContent {
            val appearance by container.appSettings.appearance.collectAsStateWithLifecycle()
            val isDark = when (appearance) {
                Appearance.DEVICE -> isSystemInDarkTheme()
                Appearance.LIGHT -> false
                Appearance.DARK -> true
            }
            // Uhrzeit und Akku oben müssen auf dem gewählten Grund lesbar sein, nicht auf jenem des Handys.
            LaunchedEffect(isDark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            ChartCraftTheme(isDark) { ChartCraftApp(container.appSettings) }
        }
    }
}
