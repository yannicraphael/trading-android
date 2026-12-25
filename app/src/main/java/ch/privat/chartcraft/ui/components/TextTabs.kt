package ch.privat.chartcraft.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private val TabInset = 6.dp

/**
 * Umschalter mit Fläche hinter dem gewählten Reiter. [equalWidth] verteilt die Reiter über die ganze Breite und
 * legt eine gemeinsame Fläche darunter.
 */
@Composable
fun <T> TextTabs(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    equalWidth: Boolean = false,
    hasTrack: Boolean = equalWidth,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    isEnabled: (T) -> Boolean = { true },
    /** Zeichen vor dem Text, in dessen Farbe. */
    icon: (@Composable (T, Color) -> Unit)? = null,
) {
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = modifier
            .selectableGroup()
            .then(if (hasTrack) Modifier.background(trackColor, shape) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { option ->
            TextTab(
                text = label(option),
                isSelected = option == selected,
                enabled = isEnabled(option),
                // Bei vielen gleich breiten Reitern zählt jeder Punkt Breite.
                background = if (hasTrack) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                padding = if (equalWidth) Spacing.xs else Spacing.m,
                modifier = if (equalWidth) Modifier.weight(1f) else Modifier,
                icon = icon?.let { draw -> { color -> draw(option, color) } },
                onClick = { onSelect(option) },
            )
        }
    }
}

/** Ein einzelner Reiter, für Leisten, die sich selbst verschieben. */
@Composable
internal fun TextTab(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    padding: Dp = Spacing.m,
    background: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    icon: (@Composable (Color) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val color = when {
        !enabled -> colors.outline
        isSelected -> colors.onSecondaryContainer
        else -> colors.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = isSelected, enabled = enabled, role = Role.Tab, onClick = onClick)
            .heightIn(min = Sizes.touchTarget)
            .widthIn(min = Sizes.touchTarget)
            .drawBehind {
                if (!isSelected) return@drawBehind
                // Die Fläche ist kleiner als das Ziel für den Finger, damit die Reiter nicht aneinanderkleben.
                val inset = TabInset.toPx()
                val area = Size(size.width - inset, size.height - 2 * inset)
                drawRoundRect(background, Offset(inset / 2, inset), area, CornerRadius(8.dp.toPx()))
            },
        contentAlignment = Alignment.Center,
    ) {
        LimitedFontScale {
            Row(Modifier.padding(horizontal = padding), verticalAlignment = Alignment.CenterVertically) {
                icon?.invoke(color)
                Text(text, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
            }
        }
    }
}

/** Trennlinie zwischen flachen Zeilen. */
@Composable
fun RowDivider(modifier: Modifier = Modifier) =
    HorizontalDivider(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.outlineVariant)
