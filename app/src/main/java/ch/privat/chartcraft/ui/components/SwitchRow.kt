package ch.privat.chartcraft.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

/** Zeile mit Schalter. Die ganze Zeile ist antippbar. */
@Composable
fun SwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) = Row(
    modifier = Modifier
        .toggleable(checked, role = Role.Switch, onValueChange = onChange)
        .then(modifier)
        .fillMaxWidth()
        .heightIn(min = Sizes.touchTarget),
    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    Switch(checked, onCheckedChange = null)
}
