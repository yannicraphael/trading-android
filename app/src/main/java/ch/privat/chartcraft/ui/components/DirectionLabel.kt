package ch.privat.chartcraft.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Spacing

/** Richtung mit Farbe, Pfeil und Text, damit sie auch ohne Farbe erkennbar ist. */
@Composable
fun DirectionLabel(direction: Direction, modifier: Modifier = Modifier) {
    val isLong = direction == Direction.LONG
    val color = if (isLong) ChartCraftTheme.trading.bullish else ChartCraftTheme.trading.bearish
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(if (isLong) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
            contentDescription = null,
            tint = color,
        )
        Text(
            text = stringResource(if (isLong) R.string.direction_long else R.string.direction_short),
            style = MaterialTheme.typography.labelLarge,
            color = color,
        )
    }
}
