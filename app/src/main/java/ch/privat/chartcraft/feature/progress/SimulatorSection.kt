package ch.privat.chartcraft.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.ui.components.LabeledValue
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SignedValue
import ch.privat.chartcraft.ui.theme.Spacing

/** Steht getrennt vom Lernstand, weil Glück das Ergebnis eines einzelnen Trades stark beeinflusst. */
@Composable
fun SimulatorSection(state: LoadState<SimulatorStats>, modifier: Modifier = Modifier) {
    // Laden und Fehler zeigt schon der Lernstand darüber.
    val stats = (state as? LoadState.Ready)?.data ?: return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SectionTitle(stringResource(R.string.tab_simulator))
        LabeledValue(
            label = pluralStringResource(R.plurals.sim_trade_count, stats.trades, stats.trades),
            modifier = Modifier.fillMaxWidth(),
        ) { SignedValue(stats.sum, NumberFormat::resultInR) }
        Text(
            text = stringResource(R.string.simulator_stats_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
