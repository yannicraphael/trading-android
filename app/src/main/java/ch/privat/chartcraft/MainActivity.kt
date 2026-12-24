package ch.privat.chartcraft

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ch.privat.chartcraft.ui.navigation.ChartCraftApp
import ch.privat.chartcraft.ui.theme.ChartCraftTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        val sameVersion = (application as ChartCraftApplication).container.startedVersion.isSameAsBefore()
        // Der gemerkte Stand einer älteren Version kann Bereiche nennen, die es nicht mehr gibt.
        super.onCreate(savedInstanceState.takeIf { sameVersion })
        setContent {
            ChartCraftTheme {
                ChartCraftApp()
            }
        }
    }
}
