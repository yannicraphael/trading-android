package ch.privat.chartcraft.feature.trade

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.DateFormat
import ch.privat.chartcraft.domain.EconomicEvent
import ch.privat.chartcraft.domain.EventKind
import ch.privat.chartcraft.domain.nextEvents
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Spacing

private const val SHOWN_EVENTS = 3

@get:StringRes
private val EventKind.labelRes: Int
    get() = when (this) {
        EventKind.RATES -> R.string.event_rates
        EventKind.INFLATION -> R.string.event_inflation
    }

/** Die nächsten Termine in der Zeit des Handys. */
@Composable
internal fun ColumnScope.EventRows(now: Long) {
    SectionTitle(stringResource(R.string.events))
    val events = nextEvents(now, SHOWN_EVENTS)
    events.forEach { EventRow(it, now) }
    Note(stringResource(if (events.isEmpty()) R.string.events_none else R.string.events_note))
}

@Composable
private fun EventRow(event: EconomicEvent, now: Long) = Column(
    modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = Spacing.xs)
        .semantics(mergeDescendants = true) {},
) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = stringResource(event.kind.labelRes),
            modifier = Modifier.padding(end = Spacing.m),
            style = MaterialTheme.typography.bodyLarge,
        )
        val text = when (val days = DateFormat.daysBetween(now, event.time)) {
            0 -> stringResource(R.string.event_today)
            1 -> stringResource(R.string.event_tomorrow)
            else -> pluralStringResource(R.plurals.event_in_days, days, days)
        }
        Text(text, style = ChartCraftTheme.numbers.medium)
    }
    Note(DateFormat.minute(event.time))
}
