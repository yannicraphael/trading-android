package ch.privat.chartcraft.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

data class ChecklistItem(val id: String, val text: String, val checked: Boolean)

/** Die ganze Zeile ist antippbar, nicht nur das Kästchen. */
@Composable
fun RuleChecklist(items: List<ChecklistItem>, onToggle: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        items.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.touchTarget)
                    .toggleable(value = item.checked, role = Role.Checkbox, onValueChange = { onToggle(item.id) })
                    .padding(vertical = Spacing.s),
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = item.checked, onCheckedChange = null)
                Text(text = item.text, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
