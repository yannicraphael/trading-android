package ch.privat.chartcraft.feature.theory

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.ui.components.DirectionLabel
import ch.privat.chartcraft.ui.theme.Spacing

@get:StringRes
internal val Topic.labelRes: Int
    get() = when (this) {
        Topic.FORMATIONS -> R.string.topic_formations
        Topic.TREND_VOLUME -> R.string.topic_trend_volume
        Topic.FIBONACCI -> R.string.topic_fibonacci
        Topic.ELLIOTT -> R.string.topic_elliott
    }

/** Richtung eines Musters. null heisst, dass es in beide Richtungen auftritt. */
@Composable
internal fun BiasLabel(bias: Direction?) {
    if (bias != null) {
        DirectionLabel(bias)
        return
    }
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_arrow_both), contentDescription = null, tint = color)
        Text(stringResource(R.string.direction_both), style = MaterialTheme.typography.labelLarge, color = color)
    }
}
