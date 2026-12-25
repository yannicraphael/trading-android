package ch.privat.chartcraft.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R

/** Drei Punkte mit einem selten gebrauchten Befehl dahinter. */
@Composable
fun MoreMenu(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { isOpen = true }, enabled = enabled) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.account_more))
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            DropdownMenuItem(
                text = { Text(label) },
                onClick = {
                    isOpen = false
                    onClick()
                },
            )
        }
    }
}
