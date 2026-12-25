package ch.privat.chartcraft.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Spacing

private val IconSize = 16.dp

/** Richtung mit Farbe, Pfeil und Text, damit sie auch ohne Farbe erkennbar ist. */
@Composable
fun DirectionLabel(
    direction: Direction,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelLarge,
) {
    val isLong = direction == Direction.LONG
    val color = if (isLong) ChartCraftTheme.trading.bullish else ChartCraftTheme.trading.bearish
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(if (isLong) R.drawable.ic_rising else R.drawable.ic_falling),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(IconSize),
        )
        Text(
            text = stringResource(if (isLong) R.string.direction_long else R.string.direction_short),
            style = style,
            color = color,
        )
    }
}
