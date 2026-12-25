package ch.privat.chartcraft.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.launch

/**
 * Blatt von unten, immer ganz offen. Bei «Zurück» gleitet es nur nach unten weg.
 * Material verkleinert es dabei zur Mitte hin, darum behandelt die App die Geste selbst.
 * [showsBehind] lässt den Chart dahinter hell, damit jede Änderung gleich zu sehen ist.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheet(onDismiss: () -> Unit, showsBehind: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        scrimColor = if (showsBehind) Color.Transparent else BottomSheetDefaults.ScrimColor,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
    ) {
        BackHandler { scope.launch { state.hide() }.invokeOnCompletion { onDismiss() } }
        content()
    }
}
