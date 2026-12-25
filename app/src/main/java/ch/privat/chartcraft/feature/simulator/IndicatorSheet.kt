package ch.privat.chartcraft.feature.simulator

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.ui.chart.label
import ch.privat.chartcraft.ui.components.ChecklistItem
import ch.privat.chartcraft.ui.components.PrimaryButton
import ch.privat.chartcraft.ui.components.RuleChecklist
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

@get:StringRes
private val Indicator.textRes: Int
    get() = when (this) {
        Indicator.SMA_10 -> R.string.indicator_sma_10
        Indicator.SMA_20 -> R.string.indicator_sma_20
        Indicator.EMA_50 -> R.string.indicator_ema_50
        Indicator.EMA_200 -> R.string.indicator_ema_200
        Indicator.SMA_50 -> R.string.indicator_sma_50
        Indicator.SMA_200 -> R.string.indicator_sma_200
        Indicator.BOLLINGER -> R.string.indicator_bollinger
        Indicator.RSI -> R.string.indicator_rsi
        Indicator.STOCHASTIC -> R.string.indicator_stochastic
        Indicator.MACD -> R.string.indicator_macd
    }

/** [onRead] öffnet das Kapitel zu einem gewählten Indikator. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun IndicatorSheet(
    selected: List<Indicator>,
    onToggle: (Indicator) -> Unit,
    onDismiss: () -> Unit,
    onRead: ((Indicator) -> Unit)? = null,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.l),
        ) {
            SectionTitle(stringResource(R.string.indicators))
            Text(
                text = stringResource(R.string.indicators_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            RuleChecklist(
                items = Indicator.entries.map { ChecklistItem(it.name, stringResource(it.textRes), it in selected) },
                onToggle = { onToggle(Indicator.valueOf(it)) },
            )
            if (onRead != null) {
                selected.forEach { indicator ->
                    TextButton(onClick = { onRead(indicator) }, Modifier.heightIn(min = Sizes.touchTarget)) {
                        Text(stringResource(R.string.read_about, indicator.label))
                    }
                }
            }
        }
        PrimaryButton(
            label = stringResource(R.string.done),
            onClick = onDismiss,
            modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
        )
    }
}
