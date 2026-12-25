package ch.privat.chartcraft.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import androidx.compose.ui.semantics.Role
import ch.privat.chartcraft.ui.components.LARGE_FONT
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.res.painterResource
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.theme.Sizes
import androidx.compose.foundation.layout.ColumnScope
import androidx.annotation.StringRes
import ch.privat.chartcraft.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.platform.LocalDensity
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SwitchRow
import ch.privat.chartcraft.ui.components.BottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import ch.privat.chartcraft.ui.theme.Spacing

/** Fläche für zusammengehörende Zeilen. Zwischen zwei Zeilen gehört ein [RowDivider]. */
@Composable
internal fun Group(@StringRes titleRes: Int, content: @Composable ColumnScope.() -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        RowCard(content)
    }

@Composable
internal fun RowCard(content: @Composable ColumnScope.() -> Unit) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor = MaterialTheme.colorScheme.onSurface,
) { Column(content = content) }

/** Name links, Wert rechts. Bei grosser Schrift steht der Wert unter dem Namen. */
@Composable
internal fun ValueRow(@StringRes nameRes: Int, value: String, onClick: () -> Unit) = Row(
    modifier = Modifier
        .clickable(role = Role.Button, onClick = onClick)
        .fillMaxWidth()
        .heightIn(min = Sizes.primaryButton)
        .padding(start = Spacing.l, end = Spacing.m),
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    verticalAlignment = Alignment.CenterVertically,
) {
    val name = @Composable { modifier: Modifier ->
        Text(stringResource(nameRes), modifier, style = MaterialTheme.typography.bodyLarge)
    }
    val shownValue = @Composable {
        Text(value, style = ChartCraftTheme.numbers.compact, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (LocalDensity.current.fontScale > LARGE_FONT) {
        Column(
            Modifier
                .weight(1f)
                .padding(vertical = Spacing.s),
        ) {
            name(Modifier)
            shownValue()
        }
    } else {
        name(Modifier.weight(1f))
        shownValue()
    }
    Icon(
        painter = painterResource(R.drawable.ic_chevron_right),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun ToggleRow(@StringRes nameRes: Int, checked: Boolean, onChange: (Boolean) -> Unit) = SwitchRow(
    text = stringResource(nameRes),
    checked = checked,
    onChange = onChange,
    modifier = Modifier
        .heightIn(min = Sizes.primaryButton)
        .padding(start = Spacing.l, top = Spacing.xs, end = Spacing.m, bottom = Spacing.xs),
)

/** Auswahl aus wenigen Möglichkeiten. Ein Tipp wählt und schliesst das Blatt. */
@Composable
internal fun <T> ChoiceSheet(
    @StringRes titleRes: Int,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    note: String? = null,
) = BottomSheet(onDismiss) {
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(bottom = Spacing.l),
    ) {
        SectionTitle(stringResource(titleRes), Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s))
        Column(Modifier.selectableGroup()) {
            options.forEach { option ->
                ChoiceRow(label(option), option == selected) {
                    onSelect(option)
                    onDismiss()
                }
            }
        }
        note?.let { Note(it, Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s)) }
    }
}

@Composable
private fun ChoiceRow(text: String, isSelected: Boolean, onClick: () -> Unit) = Row(
    modifier = Modifier
        .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
        .fillMaxWidth()
        .heightIn(min = Sizes.primaryButton)
        .padding(horizontal = Spacing.l),
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    if (isSelected) {
        Icon(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}
