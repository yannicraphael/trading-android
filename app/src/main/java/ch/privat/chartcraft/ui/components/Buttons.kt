package ch.privat.chartcraft.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private val TightPadding = PaddingValues(horizontal = Spacing.m, vertical = Spacing.s)

/** Wichtigster Schritt eines Screens. */
@Composable
fun PrimaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        contentPadding = TightPadding,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.primaryButton),
    ) { Text(label) }
}

@Composable
fun SecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        // Der Rahmen muss auch bei einem gesperrten Knopf zu erkennen sein.
        border = BorderStroke(ButtonDefaults.outlinedButtonBorder(enabled).width, MaterialTheme.colorScheme.outline),
        contentPadding = TightPadding,
        modifier = modifier.heightIn(min = Sizes.touchTarget),
        content = content,
    )
}

/** Führt weiter, ohne sich vor Long und Short zu drängen. */
@Composable
fun TonalButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) = FilledTonalButton(
    onClick = onClick,
    shape = MaterialTheme.shapes.medium,
    contentPadding = TightPadding,
    modifier = modifier
        .fillMaxWidth()
        .heightIn(min = Sizes.touchTarget),
) { Text(label, style = MaterialTheme.typography.titleSmall) }

/** Long und Short sind die einzigen farbigen Knöpfe der App. */
@Composable
fun DirectionButton(
    direction: Direction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String = stringResource(if (direction == Direction.LONG) R.string.direction_long else R.string.direction_short),
) {
    val trading = ChartCraftTheme.trading
    val color = if (direction == Direction.LONG) trading.bullish else trading.bearish
    val textColor = if (direction == Direction.LONG) trading.onBullish else trading.onBearish
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = textColor),
        contentPadding = TightPadding,
        modifier = modifier.heightIn(min = Sizes.primaryButton),
    ) {
        Text(label, color = if (enabled) textColor else Color.Unspecified, style = MaterialTheme.typography.titleMedium)
    }
}
