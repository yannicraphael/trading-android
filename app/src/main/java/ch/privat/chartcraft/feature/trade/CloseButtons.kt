package ch.privat.chartcraft.feature.trade

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.SecondaryButton
import ch.privat.chartcraft.ui.theme.Spacing
import kotlinx.coroutines.delay

/** Welche Anteile einer Position in Prozent sich einzeln schliessen lassen. */
private val PART_SHARES = listOf(25, 50, 75)

/** So lange wartet «Wirklich schliessen?» auf den zweiten Tipp. */
private const val ASK_MILLIS = 5_000L

@Composable
internal fun RowButton(labelRes: Int, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    SecondaryButton(onClick, modifier, enabled) {
        LimitedFontScale { Text(stringResource(labelRes), maxLines = 1) }
    }

/** Mit [asks] fragt der erste Tipp nach, der zweite schliesst. Nach kurzer Zeit gilt wieder der Anfang. */
@Composable
internal fun CloseButton(asks: Boolean, enabled: Boolean, modifier: Modifier = Modifier, onClose: () -> Unit) {
    var isAsking by remember { mutableStateOf(false) }
    LaunchedEffect(isAsking) {
        delay(ASK_MILLIS)
        isAsking = false
    }
    RowButton(if (isAsking) R.string.position_close_ask else R.string.position_close, modifier, enabled) {
        if (isAsking || !asks) onClose()
        isAsking = asks && !isAsking
    }
}

/** Schliesst einen Teil der Position. Mit [hasAll] steht daneben auch die ganze zur Wahl. */
@Composable
internal fun PartShares(enabled: Boolean, hasAll: Boolean, onClose: (share: Double) -> Unit) {
    Note(stringResource(R.string.position_part_ask))
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        PART_SHARES.forEach { percent ->
            SecondaryButton({ onClose(percent / 100.0) }, Modifier.weight(1f), enabled) {
                LimitedFontScale { Text("$percent %", maxLines = 1) }
            }
        }
        if (hasAll) RowButton(R.string.position_all, Modifier.weight(1f), enabled) { onClose(1.0) }
    }
}
