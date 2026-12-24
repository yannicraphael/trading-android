package ch.privat.chartcraft.feature.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.MIN_TRADES_FOR_STATS
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.TradeGroup
import ch.privat.chartcraft.domain.TradeStats
import ch.privat.chartcraft.ui.components.LabeledValue
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SignedValue
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Spacing

private val CurveHeight = 96.dp

/** Mit weniger Trades wäre der Verlauf nur ein einzelner Strich. */
private const val MIN_CURVE_TRADES = 3

/** Steht getrennt vom Lernstand, weil Glück das Ergebnis eines einzelnen Trades stark beeinflusst. */
@Composable
fun SimulatorSection(state: LoadState<TradeStats?>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        when (state) {
            // Laden zeigt schon der Lernstand darüber.
            LoadState.Loading -> return@Column
            is LoadState.Error -> {
                SectionTitle(stringResource(R.string.tab_simulator))
                Note(stringResource(state.message.textRes))
            }
            is LoadState.Ready -> {
                SectionTitle(stringResource(R.string.tab_simulator))
                if (state.data == null) Note(stringResource(R.string.simulator_stats_empty)) else Stats(state.data)
            }
        }
    }
}

@Composable
private fun Stats(stats: TradeStats) {
    ValueRow(tradeCount(stats.count)) {
        SignedValue(stats.sum, NumberFormat::resultInR, style = ChartCraftTheme.numbers.large)
    }
    if (stats.count >= MIN_CURVE_TRADES) ResultCurve(stats)
    ValueRow(stringResource(R.string.after_fees)) { SignedValue(stats.sumAfterFees, NumberFormat::resultInR) }
    ValueRow(stringResource(R.string.stats_hit_rate)) { NumberText(NumberFormat.percent(stats.hitRate)) }
    ValueRow(stringResource(R.string.stats_average)) { SignedValue(stats.average, NumberFormat::resultInR) }
    ValueRow(stringResource(R.string.stats_profit_factor)) { NumberText(NumberFormat.price(stats.profitFactor)) }
    ValueRow(stringResource(R.string.stats_drawdown)) { SignedValue(-stats.maxDrawdown, NumberFormat::resultInR) }
    SectionTitle(stringResource(R.string.stats_plan), Modifier.padding(top = Spacing.s))
    stats.clean?.let { GroupRow(R.string.stats_clean, it) }
    stats.withGaps?.let { GroupRow(R.string.stats_gaps, it) }
    if (stats.count < MIN_TRADES_FOR_STATS) Note(stringResource(R.string.simulator_stats_few, MIN_TRADES_FOR_STATS))
    Note(stringResource(R.string.simulator_stats_note))
}

@Composable
private fun GroupRow(labelRes: Int, group: TradeGroup) {
    ValueRow(stringResource(labelRes, tradeCount(group.count))) {
        SignedValue(group.average, NumberFormat::resultInR)
    }
}

@Composable
private fun tradeCount(count: Int): String = pluralStringResource(R.plurals.sim_trade_count, count, count)

@Composable
private fun ValueRow(label: String, value: @Composable () -> Unit) =
    LabeledValue(label, Modifier.fillMaxWidth(), value)

/** Zwischenstand nach jedem Trade. Die waagrechte Linie ist der Start bei 0. */
@Composable
private fun ResultCurve(stats: TradeStats) {
    val line = MaterialTheme.colorScheme.primary
    val zero = MaterialTheme.colorScheme.outlineVariant
    val description = stringResource(R.string.stats_curve, stats.count, NumberFormat.resultInR(stats.sum))
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(CurveHeight)
            .padding(vertical = Spacing.s)
            .semantics { contentDescription = description },
    ) {
        val top = stats.curve.max()
        val range = (top - stats.curve.min()).takeIf { it > 0 } ?: 1.0
        fun y(value: Double) = ((top - value) / range * size.height).toFloat()
        drawLine(zero, Offset(0f, y(0.0)), Offset(size.width, y(0.0)), strokeWidth = 1.dp.toPx())
        val path = Path()
        stats.curve.forEachIndexed { index, value ->
            val x = size.width * index / stats.count
            if (index == 0) path.moveTo(x, y(value)) else path.lineTo(x, y(value))
        }
        drawPath(path, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
