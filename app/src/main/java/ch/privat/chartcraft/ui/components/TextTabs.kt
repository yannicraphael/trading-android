package ch.privat.chartcraft.ui.components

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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private val Underline = 2.dp

/** Umschalter als Text mit Strich darunter. [equalWidth] verteilt die Reiter über die ganze Breite. */
@Composable
fun <T> TextTabs(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    equalWidth: Boolean = false,
    isEnabled: (T) -> Boolean = { true },
) {
    Row(modifier.selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
        options.forEach { option ->
            Tab(
                text = label(option),
                isSelected = option == selected,
                enabled = isEnabled(option),
                modifier = if (equalWidth) Modifier.weight(1f) else Modifier,
                onClick = { onSelect(option) },
            )
        }
    }
}

@Composable
private fun Tab(
    text: String,
    isSelected: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val color = when {
        !enabled -> colors.outline
        isSelected -> colors.onSurface
        else -> colors.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .selectable(selected = isSelected, enabled = enabled, role = Role.Tab, onClick = onClick)
            .heightIn(min = Sizes.touchTarget)
            .widthIn(min = Sizes.touchTarget)
            .drawBehind {
                val line = Underline.toPx()
                if (isSelected) drawRect(colors.onSurface, Offset(0f, size.height - line), Size(size.width, line))
            },
        contentAlignment = Alignment.Center,
    ) {
        LimitedFontScale {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = color,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = Spacing.s),
            )
        }
    }
}

/** Trennlinie zwischen flachen Zeilen. */
@Composable
fun RowDivider(modifier: Modifier = Modifier) =
    HorizontalDivider(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.outlineVariant)
