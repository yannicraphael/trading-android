package ch.privat.chartcraft

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.domain.*
import ch.privat.chartcraft.ui.components.*
import ch.privat.chartcraft.ui.theme.ChartCraftTheme

class ProbeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { ChartCraftTheme { Surface(Modifier.fillMaxSize()) { Gallery() } } }
    }
}

@Composable
private fun Gallery() = Column(
    Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
) {
    listOf(1111.11, 9888.88, 1234567.5).forEach { NumberText(NumberFormat.price(it)) }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        SignedValue(0.024, NumberFormat::signedPercent); SignedValue(-0.008, NumberFormat::signedPercent)
        SignedValue(0.0, NumberFormat::signedPercent); SignedValue(null, NumberFormat::resultInR)
    }
    NumberText(NumberFormat.price(1234567890.12), Modifier.width(150.dp), ChartCraftTheme.numbers.large)
    NumberText(NumberFormat.price(1234567890.12), Modifier.width(60.dp), ChartCraftTheme.numbers.large)
    LabeledValue("R:R") { NumberText(NumberFormat.riskReward(2.5)) }
    LabeledValue("Durchschnittliches Ergebnis pro Trade") { SignedValue(1.8, NumberFormat::resultInR) }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { DirectionLabel(Direction.LONG); DirectionLabel(Direction.SHORT) }
    var on by remember { mutableStateOf(setOf<String>()) }
    RuleChecklist(listOf("Trend", "Bruch der Nackenlinie mit erhöhtem Volumen bestätigt").map { ChecklistItem(it, it, it in on) }, { on = if (it in on) on - it else on + it })
    Text("Gewählt ${on.size}")
    var t by remember { mutableStateOf("99,80") }
    val p = NumberFormat.parsePrice(t)
    PriceField("Stop-Loss", t, { t = it }, { d -> p?.let { t = NumberFormat.price(it + d * 0.1) } }, if (p == null) "Bitte einen Kurs eingeben." else null)
    StateContainer<String>(LoadState.Error(UiMessage(R.string.number_missing), "IOException: cards.json"), {}, {}) { }
    StateContainer<String>(LoadState.Loading, {}, { SkeletonBlock(Modifier.fillMaxWidth().height(24.dp)) }) { }
    EmptyState("Keine Karte passt zu diesem Filter.", "Filter zurücksetzen", {})
}
