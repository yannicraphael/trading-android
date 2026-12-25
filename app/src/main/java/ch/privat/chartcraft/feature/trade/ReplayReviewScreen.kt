package ch.privat.chartcraft.feature.trade

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.ui.components.LabeledValue
import ch.privat.chartcraft.ui.components.MoneyChange
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.PrimaryButton
import ch.privat.chartcraft.ui.components.ScreenHeader
import ch.privat.chartcraft.ui.components.SecondaryButton
import ch.privat.chartcraft.ui.components.SignedValue
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private val CurveHeight = 150.dp
private val DotSize = 12.dp
private val LegendRowHeight = 40.dp

/** Bilanz des laufenden Replays, bevor ein neues beginnt. */
@Composable
fun ReplayReviewRoot(onBack: () -> Unit, onOpenTrades: (replayId: String) -> Unit, viewModel: TradeViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.pausePlaying() }
    val review = remember(state.ledger, state.replay.id, state.replay.time) { viewModel.review() }
    ReplayReviewScreen(
        state = state,
        review = review,
        onBack = onBack,
        onOpenTrades = { state.replay.id?.let(onOpenTrades) },
        onStart = {
            viewModel.startReplay(it)
            onBack()
        },
    )
}

@Composable
fun ReplayReviewScreen(
    state: TradeUiState,
    review: ReplayReview?,
    onBack: () -> Unit,
    onOpenTrades: () -> Unit,
    onStart: (time: Long?) -> Unit,
) {
    var showNew by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.review), onBack = onBack)
        val ledger = state.ledger
        // Nach dem Beenden durch Android ist das Replay kurz noch nicht geladen.
        if (review == null || ledger == null) return
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.l, vertical = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Column {
                Note(pluralStringResource(R.plurals.review_days, review.days, review.days))
                MoneyChange(review.result, ledger.currency, style = ChartCraftTheme.numbers.large)
            }
            Comparison(review)
            Figures(review)
            PrimaryButton(stringResource(R.string.replay_new), onClick = { showNew = true })
            SecondaryButton(
                onClick = onOpenTrades,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.touchTarget),
            ) { Text(stringResource(R.string.review_show_trades)) }
        }
    }
    if (showNew) {
        NewReplayDialog(
            hasOpenTrades = state.hasOpenTrades,
            startTimes = state.replay.startTimes,
            onStart = onStart,
            onDismiss = { showNew = false },
        )
    }
}

@Composable
private fun Comparison(review: ReplayReview) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor = MaterialTheme.colorScheme.onSurface,
) {
    val own = MaterialTheme.colorScheme.primary
    val held = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Curves(review, own, held)
        Column {
            LegendRow(R.string.review_you, review.own.last(), own)
            LegendRow(R.string.review_held, review.held.last(), held)
        }
        Note(stringResource(review.verdict))
        if (review.hasOpen) Note(stringResource(R.string.review_open))
    }
}

private val ReplayReview.verdict: Int
    get() = when {
        isAhead && isCalmer -> R.string.review_ahead_calmer
        isAhead -> R.string.review_ahead_wilder
        isCalmer -> R.string.review_behind_calmer
        else -> R.string.review_behind_wilder
    }

@Composable
private fun LegendRow(labelRes: Int, change: Double, color: Color) = Row(
    modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = LegendRowHeight)
        .semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    verticalAlignment = Alignment.CenterVertically,
) {
    Surface(Modifier.size(DotSize), shape = CircleShape, color = color) {}
    LabeledValue(stringResource(labelRes), Modifier.weight(1f)) { SignedValue(change, NumberFormat::signedPercent) }
}

/** Die waagrechte Linie ist der Beginn. «Nur gehalten» ist gestrichelt, damit es nicht nur an der Farbe liegt. */
@Composable
private fun Curves(review: ReplayReview, own: Color, held: Color) {
    val zero = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(CurveHeight),
    ) {
        val top = maxOf(review.own.max(), review.held.max(), 0.0)
        val low = minOf(review.own.min(), review.held.min(), 0.0)
        val margin = Spacing.s.toPx()
        val range = (top - low).takeIf { it > 0 } ?: 1.0
        fun y(value: Double) = margin + ((top - value) / range * (size.height - 2 * margin)).toFloat()
        fun path(values: List<Double>) = Path().apply {
            values.forEachIndexed { index, value ->
                val x = size.width * index / (values.size - 1).coerceAtLeast(1)
                if (index == 0) moveTo(x, y(value)) else lineTo(x, y(value))
            }
        }
        drawLine(zero, Offset(0f, y(0.0)), Offset(size.width, y(0.0)), 1.dp.toPx())
        val dashes = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
        drawPath(path(review.held), held, style = Stroke(2.dp.toPx(), pathEffect = dashes))
        val line = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(path(review.own), own, style = line)
    }
}

@Composable
private fun Figures(review: ReplayReview) {
    val stats = review.stats
    ValueGrid(
        { Value(R.string.trades) { Compact("${stats.count}") } },
        { Value(R.string.stats_hit_rate) { Compact(NumberFormat.wholePercent(stats.hitRate)) } },
        { Value(R.string.trades_average) { Compact(NumberFormat.averageInR(review.average)) } },
        { Value(R.string.review_best) { Compact(NumberFormat.signedPrice(review.best)) } },
        { Value(R.string.review_worst) { Compact(NumberFormat.signedPrice(review.worst)) } },
        { Value(R.string.review_drop) { Compact(NumberFormat.signedPrice(-stats.maxDrawdown)) } },
    )
}
