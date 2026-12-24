package ch.privat.chartcraft.feature.theory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.ui.components.DirectionLabel
import ch.privat.chartcraft.ui.theme.Spacing

/** Richtung eines Musters. null heisst, dass es in beide Richtungen auftritt. */
@Composable
internal fun BiasLabel(bias: Direction?) {
    if (bias != null) {
        DirectionLabel(bias)
        return
    }
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_arrow_both), contentDescription = null, tint = color)
        Text(stringResource(R.string.direction_both), style = MaterialTheme.typography.labelLarge, color = color)
    }
}
