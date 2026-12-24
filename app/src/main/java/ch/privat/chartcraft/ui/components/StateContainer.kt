package ch.privat.chartcraft.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing
import kotlinx.coroutines.delay

private const val SKELETON_DELAY_MS = 150L

/** Zeigt je nach Zustand Skeleton, Fehler oder Inhalt. */
@Composable
fun <T> StateContainer(
    state: LoadState<T>,
    onRetry: () -> Unit,
    skeleton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    Box(modifier) {
        when (state) {
            LoadState.Loading -> DelayedSkeleton(skeleton)
            is LoadState.Error -> ErrorState(state, onRetry)
            is LoadState.Ready -> content(state.data)
        }
    }
}

/** Ist der Inhalt in 150 ms da, erscheint kein Skeleton und nichts flackert. */
@Composable
private fun DelayedSkeleton(skeleton: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SKELETON_DELAY_MS)
        visible = true
    }
    if (visible) skeleton()
}

/** Ruhige Platzhalterfläche ohne Animation. Die Grösse kommt über [modifier]. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.medium))
}

/** Ein Satz, was fehlt, und ein Knopf zur Lösung. */
@Composable
fun EmptyState(text: String, actionLabel: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
        Button(onClick = onAction, modifier = Modifier.heightIn(min = Sizes.touchTarget)) { Text(actionLabel) }
    }
}

@Composable
private fun ErrorState(error: LoadState.Error, onRetry: () -> Unit) {
    var showDetails by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Icon(
                painter = painterResource(R.drawable.ic_warning),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
            Text(text = error.message.text(), style = MaterialTheme.typography.bodyLarge)
        }
        Button(onClick = onRetry, modifier = Modifier.heightIn(min = Sizes.touchTarget)) {
            Text(stringResource(R.string.retry))
        }
        if (error.details != null) {
            TextButton(
                onClick = { showDetails = !showDetails },
                modifier = Modifier.heightIn(min = Sizes.touchTarget),
            ) {
                Text(stringResource(if (showDetails) R.string.hide_details else R.string.show_details))
            }
            if (showDetails) {
                SelectionContainer {
                    Text(
                        text = error.details,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
