package ch.privat.chartcraft.feature.trade

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.Ledger
import ch.privat.chartcraft.data.user.TradeGroup
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.MIN_TRADES_FOR_STATS
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.ResultGroup
import ch.privat.chartcraft.domain.RiskStats
import ch.privat.chartcraft.domain.TradeStats
import ch.privat.chartcraft.ui.components.LabeledValue
import ch.privat.chartcraft.ui.components.MoneyChange
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.RiskAverage
import ch.privat.chartcraft.ui.components.RiskChange
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private val CurveHeight = 96.dp

/** Mit weniger Trades wäre der Verlauf nur ein einzelner Strich. */
private const val MIN_CURVE_TRADES = 3

/** Kennzahlen aller abgeschlossenen Trades eines Kontos. */
@Composable
internal fun AccountStats(stats: TradeStats, currency: Currency, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SectionTitle(stringResource(R.string.stats_title))
        if (stats.count >= MIN_CURVE_TRADES) BalanceCurve(stats, currency)
        ValueRow(stringResource(R.string.stats_count)) { NumberText(stats.count.toString()) }
        ValueRow(stringResource(R.string.stats_hit_rate)) { NumberText(NumberFormat.percent(stats.hitRate)) }
        ValueRow(stringResource(R.string.stats_average)) { MoneyChange(stats.average, currency) }
        ValueRow(stringResource(R.string.stats_profit_factor)) { NumberText(NumberFormat.price(stats.profitFactor)) }
        ValueRow(stringResource(R.string.stats_drawdown)) { MoneyChange(-stats.maxDrawdown, currency) }
        if (stats.count < MIN_TRADES_FOR_STATS) Note(stringResource(R.string.stats_few, MIN_TRADES_FOR_STATS))
    }
}

/** Trades im Verhältnis zu ihrem Risiko. So lassen sich kleine und grosse Trades vergleichen. */
@Composable
internal fun RiskStats(stats: RiskStats, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SectionTitle(stringResource(R.string.risk_title))
        ValueRow(stringResource(R.string.risk_average)) { RiskAverage(stats.average) }
        if (stats.losers > 0) {
            ValueRow(stringResource(R.string.risk_missed)) {
                NumberText(stringResource(R.string.risk_missed_value, stats.missed, stats.losers))
            }
        }
        stats.winnersWorst?.let { ValueRow(stringResource(R.string.risk_winners_worst)) { RiskChange(it) } }
        Note(pluralStringResource(R.plurals.risk_note, stats.count, stats.count))
    }
}

/** Was die Setups gebracht und die Fehler gekostet haben. */
@Composable
internal fun JournalStats(ledger: Ledger, onOpen: (TradeGroup) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
        if (ledger.mistakes.isNotEmpty()) {
            ResultGroups(R.string.stats_mistakes, ledger.mistakes, ledger.currency, { it.labelRes }) {
                onOpen(TradeGroup.ByMistake(it))
            }
        }
        if (ledger.setups.isNotEmpty()) {
            ResultGroups(R.string.stats_setups, ledger.setups, ledger.currency, { it.labelRes }) {
                onOpen(TradeGroup.BySetup(it))
            }
        }
    }
}

@Composable
private fun <T> ResultGroups(
    @StringRes titleRes: Int,
    groups: List<ResultGroup<T>>,
    currency: Currency,
    labelRes: (T) -> Int,
    onOpen: (T) -> Unit,
) = Column {
    SectionTitle(stringResource(titleRes))
    groups.forEach {
        val count = pluralStringResource(R.plurals.sim_trade_count, it.count, it.count)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { onOpen(it.key) }
                .heightIn(min = Sizes.touchTarget),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LabeledValue(stringResource(labelRes(it.key)), Modifier.weight(1f), "($count)") {
                MoneyChange(it.result, currency)
            }
            Chevron()
        }
    }
}

@Composable
private fun ValueRow(label: String, value: @Composable () -> Unit) =
    LabeledValue(label, Modifier.fillMaxWidth(), value = value)

/** Kontostand nach jedem Trade. Die waagrechte Linie ist der Startbetrag. */
@Composable
private fun BalanceCurve(stats: TradeStats, currency: Currency) {
    val line = MaterialTheme.colorScheme.primary
    val startLine = MaterialTheme.colorScheme.outlineVariant
    val description = stringResource(
        R.string.stats_curve,
        pluralStringResource(R.plurals.sim_trade_count, stats.count, stats.count),
        NumberFormat.money(stats.curve.first(), currency),
        NumberFormat.money(stats.curve.last(), currency),
    )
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
        val start = y(stats.curve.first())
        drawLine(startLine, Offset(0f, start), Offset(size.width, start), strokeWidth = 1.dp.toPx())
        val path = Path()
        stats.curve.forEachIndexed { index, value ->
            val x = size.width * index / stats.count
            if (index == 0) path.moveTo(x, y(value)) else path.lineTo(x, y(value))
        }
        drawPath(path, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
