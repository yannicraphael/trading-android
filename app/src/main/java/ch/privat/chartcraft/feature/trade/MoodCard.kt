package ch.privat.chartcraft.feature.trade

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.market.Derivatives
import ch.privat.chartcraft.data.market.MarketMood
import ch.privat.chartcraft.data.market.Sentiment
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private val SkeletonHeight = 144.dp
private val ScaleHeight = 12.dp
private val TrackHeight = 4.dp

/** Einteilung der Quelle. Ab diesem Wert gilt die Bezeichnung. */
@StringRes
internal fun nameOfSentiment(value: Int): Int = when {
    value < 25 -> R.string.sentiment_extreme_fear
    value < 46 -> R.string.sentiment_fear
    value < 55 -> R.string.sentiment_neutral
    value < 76 -> R.string.sentiment_greed
    else -> R.string.sentiment_extreme_greed
}

/** Stimmung und Funding, auf Wunsch mehr. Jede Zeile führt zu ihrem Kapitel. */
@Composable
internal fun ColumnScope.MoodRows(mood: LoadState<MarketMood>, onRetry: () -> Unit, onRead: (chapterId: String) -> Unit) {
    Text(
        text = stringResource(R.string.mood),
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
    StateContainer(
        state = mood,
        onRetry = onRetry,
        skeleton = {
            SkeletonBlock(
                Modifier
                    .fillMaxWidth()
                    .height(SkeletonHeight),
            )
        },
    ) {
        var showsAll by rememberSaveable { mutableStateOf(false) }
        Column {
            SentimentRow(it.sentiment, showsAll, onRead)
            FundingRow(it.derivatives, showsAll, onRead)
            if (showsAll) {
                MoodRow(
                    labelRes = R.string.mood_open_interest,
                    value = NumberFormat.billions(it.derivatives?.openInterest),
                    note = stringResource(R.string.mood_open_interest_note),
                ) { onRead("on-balance-volume") }
                MoodRow(
                    labelRes = R.string.mood_dominance,
                    value = NumberFormat.percent(it.dominance),
                    note = stringResource(R.string.mood_dominance_note),
                ) { onRead("relative-strength") }
                Note(stringResource(R.string.mood_source), Modifier.padding(top = Spacing.s))
            }
            TextButton(onClick = { showsAll = !showsAll }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (showsAll) R.string.show_less else R.string.show_more))
            }
        }
    }
}

@Composable
private fun SentimentRow(sentiment: Sentiment?, showsNote: Boolean, onRead: (String) -> Unit) {
    val yesterday = sentiment?.yesterday?.let { stringResource(R.string.sentiment_yesterday, it) }
    MoodRow(
        labelRes = R.string.mood_sentiment,
        value = sentiment?.today?.let { "$it, ${stringResource(nameOfSentiment(it))}" } ?: NumberFormat.MISSING,
        note = listOfNotNull(yesterday, stringResource(R.string.sentiment_source)).joinToString(" ").takeIf { showsNote },
        below = { if (sentiment != null) Scale(sentiment.today / 100f) },
    ) { onRead("sentiment") }
}

@Composable
private fun FundingRow(derivatives: Derivatives?, showsNote: Boolean, onRead: (String) -> Unit) = MoodRow(
    labelRes = R.string.mood_funding,
    value = NumberFormat.funding(derivatives?.funding),
    note = stringResource(
        when {
            derivatives == null -> R.string.mood_funding_missing
            derivatives.funding >= 0 -> R.string.mood_funding_long
            else -> R.string.mood_funding_short
        },
    ).takeIf { showsNote },
) { onRead("leverage") }

/** Links Angst, rechts Gier. Bewusst ohne Rot und Grün, denn beides ist kein Signal zum Handeln. */
@Composable
private fun Scale(share: Float) {
    val track = MaterialTheme.colorScheme.outlineVariant
    val marker = MaterialTheme.colorScheme.primary
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(ScaleHeight),
    ) {
        val height = TrackHeight.toPx()
        val radius = size.height / 2
        drawRoundRect(track, Offset(0f, radius - height / 2), Size(size.width, height), CornerRadius(height / 2))
        drawCircle(marker, radius, Offset(radius + (size.width - 2 * radius) * share, radius))
    }
}

@Composable
private fun MoodRow(
    @StringRes labelRes: Int,
    value: String,
    note: String?,
    below: @Composable () -> Unit = {},
    onRead: () -> Unit,
) = Column(
    modifier = Modifier
        .fillMaxWidth()
        .clickable(onClickLabel = stringResource(R.string.read_chapter), role = Role.Button, onClick = onRead)
        .heightIn(min = Sizes.touchTarget)
        .padding(vertical = Spacing.s),
    verticalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterVertically),
) {
    // Bei grosser Schrift rutscht der Wert auf eine eigene Zeile.
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(labelRes), Modifier.padding(end = Spacing.m), style = MaterialTheme.typography.bodyLarge)
        NumberText(value, style = ChartCraftTheme.numbers.medium)
    }
    below()
    if (note != null) Note(note)
}
