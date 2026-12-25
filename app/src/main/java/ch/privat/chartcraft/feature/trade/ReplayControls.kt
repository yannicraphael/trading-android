package ch.privat.chartcraft.feature.trade

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.DateFormat
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.PrimaryButton
import ch.privat.chartcraft.ui.components.SecondaryButton
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneOffset

private val Long.year: Int get() = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).year

/** Leiste unter dem Chart: neues Replay, Datum, Tempo, Abspielen, eine Kerze weiter. */
@Composable
internal fun ReplayBar(replay: ReplayState, actions: TradeActions, onNew: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onNew) {
            Icon(painterResource(R.drawable.ic_shuffle), stringResource(R.string.replay_new))
        }
        TextButton(onClick = actions.onToggleHidden, modifier = Modifier.weight(1f)) {
            val date = replay.time?.takeUnless { replay.isHidden }?.let { DateFormat.minute(it, ZoneOffset.UTC) }
                ?: stringResource(R.string.replay_show_date)
            NumberText(
                text = date,
                style = ChartCraftTheme.numbers.compact,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                contentDescription = date,
            )
        }
        SpeedButton(replay.speed, actions.onSelectSpeed)
        IconButton(onClick = actions.onTogglePlaying, enabled = !replay.isAtEnd) {
            Icon(
                painter = painterResource(if (replay.isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                contentDescription = stringResource(if (replay.isPlaying) R.string.replay_pause else R.string.replay_play),
            )
        }
        IconButton(onClick = actions.onStep, enabled = !replay.isAtEnd) {
            Icon(painterResource(R.drawable.ic_step), stringResource(R.string.replay_step))
        }
    }
}

/** Öffnet die Auswahl des Tempos. */
@Composable
private fun SpeedButton(speed: ReplaySpeed, onSelect: (ReplaySpeed) -> Unit) = Box {
    val label = @Composable { option: ReplaySpeed ->
        Text(stringResource(R.string.replay_speed, option.perSecond), style = ChartCraftTheme.numbers.compact)
    }
    var isOpen by remember { mutableStateOf(false) }
    val spoken = stringResource(R.string.replay_speed_spoken, speed.perSecond)
    TextButton(onClick = { isOpen = true }, modifier = Modifier.semantics { contentDescription = spoken }) {
        LimitedFontScale { label(speed) }
    }
    DropdownMenu(isOpen, onDismissRequest = { isOpen = false }) {
        ReplaySpeed.entries.forEach { option ->
            DropdownMenuItem(
                text = { label(option) },
                onClick = {
                    isOpen = false
                    onSelect(option)
                },
                modifier = Modifier.semantics { selected = option == speed },
                trailingIcon = {
                    if (option == speed) Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                },
            )
        }
    }
}

/** Steht anstelle des Charts, solange noch kein Replay läuft. */
@Composable
internal fun ReplayStart(startTimes: LongRange?, onStart: (Long?) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.m, Alignment.CenterVertically),
    ) {
        Text(stringResource(R.string.replay_intro), style = MaterialTheme.typography.bodyLarge)
        StartButtons(startTimes, onStart)
    }
}

/** Fragt nach, bevor offene Positionen des laufenden Replays abgerechnet werden. */
@Composable
internal fun NewReplayDialog(
    hasOpenTrades: Boolean,
    startTimes: LongRange?,
    onStart: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.replay_new)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Text(stringResource(if (hasOpenTrades) R.string.replay_new_open else R.string.replay_new_text))
                StartButtons(startTimes, onStart)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun StartButtons(startTimes: LongRange?, onStart: (Long?) -> Unit) {
    var showDates by rememberSaveable { mutableStateOf(false) }
    PrimaryButton(stringResource(R.string.replay_random), onClick = { onStart(null) }, enabled = startTimes != null)
    SecondaryButton(
        onClick = { showDates = true },
        enabled = startTimes != null,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touchTarget),
    ) { Text(stringResource(R.string.replay_date)) }
    if (showDates && startTimes != null) {
        StartDateDialog(
            startTimes = startTimes,
            onSelect = {
                showDates = false
                onStart(it)
            },
            onDismiss = { showDates = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartDateDialog(startTimes: LongRange, onSelect: (Long) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(
        initialDisplayedMonthMillis = startTimes.last,
        yearRange = startTimes.first.year..startTimes.last.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis in startTimes
            override fun isSelectableYear(year: Int) = year in startTimes.first.year..startTimes.last.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { state.selectedDateMillis?.let(onSelect) }, enabled = state.selectedDateMillis != null) {
                Text(stringResource(R.string.replay_begin))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) { DatePicker(state) }
}
