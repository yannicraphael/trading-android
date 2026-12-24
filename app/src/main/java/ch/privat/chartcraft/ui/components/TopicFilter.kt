package ch.privat.chartcraft.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Topic

@get:StringRes
val Topic.labelRes: Int
    get() = when (this) {
        Topic.FORMATIONS -> R.string.topic_formations
        Topic.CANDLESTICKS -> R.string.topic_candlesticks
        Topic.TREND_VOLUME -> R.string.topic_trend_volume
        Topic.INDICATORS -> R.string.topic_indicators
        Topic.FIBONACCI -> R.string.topic_fibonacci
        Topic.ELLIOTT -> R.string.topic_elliott
        Topic.RISK -> R.string.topic_risk
    }

/** «Alle» und ein Chip pro Thema. Eine leere Auswahl bedeutet «Alle». Die Anordnung bestimmt der Aufrufer. */
@Composable
fun TopicChips(selected: Set<Topic>, onToggle: (Topic) -> Unit, onClear: () -> Unit) {
    TopicChip(stringResource(R.string.filter_all), selected.isEmpty(), onClear)
    Topic.entries.forEach { topic ->
        TopicChip(stringResource(topic.labelRes), topic in selected) { onToggle(topic) }
    }
}

/** Das Häkchen zeigt die Auswahl auch ohne Farbe. */
@Composable
private fun TopicChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) {
            {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            }
        } else {
            null
        },
    )
}
