package ch.privat.chartcraft

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.privat.chartcraft.alert.OPEN_LIVE
import ch.privat.chartcraft.data.user.Appearance
import ch.privat.chartcraft.ui.chart.ChartOptions
import ch.privat.chartcraft.ui.chart.LocalChartOptions
import ch.privat.chartcraft.ui.navigation.ChartCraftApp
import ch.privat.chartcraft.ui.theme.ChartCraftTheme

class MainActivity : ComponentActivity() {
    /** Nach dem Tipp auf einen gemeldeten Alarm, bis der Live-Chart offen ist. */
    private var opensLive by mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(OPEN_LIVE, false)) opensLive = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val container = (application as ChartCraftApplication).container
        val sameVersion = container.startedVersion.isSameAsBefore()
        // Der gemerkte Stand einer älteren Version kann Bereiche nennen, die es nicht mehr gibt.
        super.onCreate(savedInstanceState.takeIf { sameVersion })
        // Beim Drehen kommt derselbe Auftrag nochmals an.
        if (savedInstanceState == null && intent.getBooleanExtra(OPEN_LIVE, false)) opensLive = true
        setContent {
            val options by container.appSettings.options.collectAsStateWithLifecycle()
            val isDark = when (options.appearance) {
                Appearance.DEVICE -> isSystemInDarkTheme()
                Appearance.LIGHT -> false
                Appearance.DARK -> true
            }
            // Uhrzeit und Akku oben müssen auf dem gewählten Grund lesbar sein, nicht auf jenem des Handys.
            LaunchedEffect(isDark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            val haptics = if (options.vibrates) LocalHapticFeedback.current else Still
            val chart = remember(options) { ChartOptions(options.showsGrid, options.showsLoupe, options.showsEvents) }
            CompositionLocalProvider(LocalHapticFeedback provides haptics, LocalChartOptions provides chart) {
                ChartCraftTheme(isDark, options.candleColors) {
                    ChartCraftApp(container.appSettings, opensLive, onOpenedLive = { opensLive = false })
                }
            }
        }
    }
}

/** Für alle, die in den Einstellungen keine Vibration wollen. */
private object Still : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}
