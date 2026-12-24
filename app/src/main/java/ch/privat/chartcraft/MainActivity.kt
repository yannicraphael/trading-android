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
        super.onCreate(savedInstanceState)
        setContent {
            ChartCraftTheme {
                ChartCraftApp()
            }
        }
    }
}
