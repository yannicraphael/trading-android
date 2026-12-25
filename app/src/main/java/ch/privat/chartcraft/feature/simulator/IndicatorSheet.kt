package ch.privat.chartcraft.feature.simulator

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.IndicatorSettings
import ch.privat.chartcraft.ui.chart.label
import ch.privat.chartcraft.ui.components.BottomSheet
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.PrimaryButton
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

/** Eine Übung verrät ihre Zeit nicht, darum gibt es dort weder Vortag noch Vorwoche. */
internal val UNKNOWN_IN_EXERCISES = Indicator.KEY_LEVELS

/** Gruppen im Blatt, in der Reihenfolge, in der sie erscheinen. */
private enum class IndicatorGroup(@StringRes val titleRes: Int, val indicators: List<Indicator>) {
    AVERAGES(
        R.string.indicators_averages,
        listOf(
            Indicator.SMA_10,
            Indicator.SMA_20,
            Indicator.SMA_50,
            Indicator.SMA_200,
            Indicator.EMA_50,
            Indicator.EMA_200,
        ),
    ),
    CHANNELS(
        R.string.indicators_channels,
        listOf(
            Indicator.BOLLINGER,
            Indicator.KELTNER,
            Indicator.DONCHIAN,
            Indicator.PARABOLIC_SAR,
            Indicator.SUPERTREND,
        ),
    ),
    LEVELS(R.string.indicators_levels, listOf(Indicator.KEY_LEVELS, Indicator.VOLUME_PROFILE, Indicator.VECTOR_CANDLES)),
    PANES(R.string.indicators_panes, Indicator.entries.filter { it.ownPane }),
}

@get:StringRes
private val Indicator.textRes: Int
    get() = when (this) {
        Indicator.SMA_10, Indicator.SMA_20, Indicator.SMA_50, Indicator.SMA_200 -> R.string.indicator_sma
        Indicator.EMA_50, Indicator.EMA_200 -> R.string.indicator_ema
        Indicator.BOLLINGER -> R.string.indicator_bollinger
        Indicator.DONCHIAN -> R.string.indicator_donchian
        Indicator.PARABOLIC_SAR -> R.string.indicator_sar
        Indicator.RSI -> R.string.indicator_rsi
        Indicator.STOCHASTIC -> R.string.indicator_stochastic
        Indicator.MACD -> R.string.indicator_macd
        Indicator.ADX -> R.string.indicator_adx
        Indicator.CCI -> R.string.indicator_cci
        Indicator.MOMENTUM -> R.string.indicator_momentum
        Indicator.ON_BALANCE_VOLUME -> R.string.indicator_obv
        Indicator.ATR -> R.string.indicator_atr
        Indicator.KELTNER -> R.string.indicator_keltner
        Indicator.SUPERTREND -> R.string.indicator_supertrend
        Indicator.KEY_LEVELS -> R.string.indicator_key_levels
        Indicator.VOLUME_PROFILE -> R.string.indicator_volume_profile
        Indicator.VECTOR_CANDLES -> R.string.indicator_vector_candles
    }

/** [onRead] öffnet das Kapitel zu einem Indikator. [hidden] steht nicht zur Wahl. */
@Composable
internal fun IndicatorSheet(
    selected: List<Indicator>,
    settings: Map<Indicator, IndicatorSettings>,
    onToggle: (Indicator) -> Unit,
    onChange: (Indicator, IndicatorSettings) -> Unit,
    onDismiss: () -> Unit,
    onRead: ((Indicator) -> Unit)? = null,
    hidden: Indicator? = null,
) {
    var open by rememberSaveable { mutableStateOf<Indicator?>(null) }
    // Beim Einstellen bleibt der Chart hell, damit jede Änderung gleich zu sehen ist.
    BottomSheet(onDismiss, showsBehind = open != null) {
        val indicator = open
        if (indicator == null) {
            IndicatorList(selected, settings, onToggle, onDismiss, onRead, onOpen = {
                // Wer einstellt, will das Ergebnis sehen.
                if (it !in selected) onToggle(it)
                open = it
            }, hidden = hidden)
        } else {
            IndicatorOptions(
                indicator = indicator,
                settings = settings[indicator] ?: IndicatorSettings(),
                onChange = { onChange(indicator, it) },
                onBack = { open = null },
            )
        }
    }
}

@Composable
internal fun ColumnScope.IndicatorList(
    selected: List<Indicator>,
    settings: Map<Indicator, IndicatorSettings>,
    onToggle: (Indicator) -> Unit,
    onDone: () -> Unit,
    onRead: ((Indicator) -> Unit)?,
    onOpen: (Indicator) -> Unit,
    hidden: Indicator? = null,
) {
    Column(
        Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
    ) {
        IndicatorGroup.entries.forEach { group ->
            SectionTitle(
                text = stringResource(group.titleRes),
                modifier = Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.m, bottom = Spacing.xs),
            )
            if (group == IndicatorGroup.PANES) {
                Note(stringResource(R.string.indicators_note), Modifier.padding(horizontal = Spacing.l))
            }
            group.indicators.filter { it != hidden }.forEach {
                val label = it.label(settings[it] ?: IndicatorSettings())
                IndicatorRow(it, label, it in selected, { onToggle(it) }, onRead, onOpen)
            }
        }
    }
    PrimaryButton(
        label = stringResource(R.string.done),
        onClick = onDone,
        modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
    )
}

@Composable
private fun IndicatorRow(
    indicator: Indicator,
    label: String,
    isSelected: Boolean,
    onToggle: () -> Unit,
    onRead: ((Indicator) -> Unit)?,
    onOpen: (Indicator) -> Unit,
) {
    Row(Modifier.padding(end = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .toggleable(isSelected, role = Role.Checkbox) { onToggle() }
                .heightIn(min = Sizes.row)
                .padding(start = Spacing.l, top = Spacing.xs, bottom = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Die ganze Zeile ist antippbar, das Kästchen zeigt nur den Stand.
            Checkbox(isSelected, onCheckedChange = null)
            Column {
                Text(label, style = MaterialTheme.typography.labelLarge)
                Note(stringResource(indicator.textRes))
            }
        }
        IconButton(onClick = { onOpen(indicator) }) {
            Icon(
                painter = painterResource(R.drawable.ic_settings),
                contentDescription = stringResource(R.string.indicator_adjust, label),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onRead != null) {
            IconButton(onClick = { onRead(indicator) }) {
                Icon(
                    painter = painterResource(R.drawable.ic_tab_book),
                    contentDescription = stringResource(R.string.read_about, label),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
