package ch.privat.chartcraft.feature.simulator

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Anchor
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.IndicatorSettings
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.TradePlan
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.MoneyChange
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.PrimaryButton
import ch.privat.chartcraft.ui.components.RowDivider
import ch.privat.chartcraft.ui.components.SaveError
import ch.privat.chartcraft.ui.components.ScreenHeader
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SignedValue
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private val SkeletonRow = 64.dp
private const val SKELETON_ROWS = 6

/** So viele Kerzen deckt der zweite Knopf auf. */
internal const val CANDLES_AT_ONCE = 5

/** Alles, was der Simulator auslösen kann. */
class SimulatorActions(
    val onOpen: (scenarioId: String) -> Unit,
    val onRepeat: (scenarioId: String) -> Unit,
    val onReveal: () -> Unit,
    val onRevealMany: () -> Unit,
    val onToggleIndicator: (Indicator) -> Unit,
    val onChangeIndicator: (Indicator, IndicatorSettings) -> Unit,
    val onCloseTrade: () -> Unit,
    val onOrder: (TradePlan, Set<String>) -> Unit,
    val onSelectRisk: (Double) -> Unit,
    val onSelectTool: (DrawingTool?) -> Unit,
    val onTapChart: (Anchor, snap: Boolean) -> Unit,
    val onUndo: () -> Unit,
    val onShowReview: () -> Unit,
    val onLeave: () -> Unit,
    val onOpenCard: (String) -> Unit,
    val onRetry: () -> Unit,
)

@Composable
fun SimulatorRoot(onOpenCard: (String) -> Unit, onBack: () -> Unit, viewModel: SimulatorViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val stake by viewModel.stake.collectAsStateWithLifecycle()
    val saveFailed by viewModel.saveFailed.collectAsStateWithLifecycle()
    SimulatorScreen(
        state = state,
        stake = stake,
        saveFailed = saveFailed,
        actions = SimulatorActions(
            onOpen = viewModel::open,
            onRepeat = viewModel::repeat,
            onReveal = { viewModel.reveal() },
            onRevealMany = { viewModel.revealMany(CANDLES_AT_ONCE) },
            onToggleIndicator = viewModel::toggleIndicator,
            onChangeIndicator = viewModel::changeIndicator,
            onCloseTrade = { viewModel.reveal(close = true) },
            onOrder = viewModel::order,
            onSelectRisk = viewModel::selectRisk,
            onSelectTool = viewModel::selectTool,
            onTapChart = viewModel::tapChart,
            onUndo = viewModel::undo,
            onShowReview = viewModel::showReview,
            onLeave = viewModel::leave,
            onOpenCard = onOpenCard,
            onRetry = viewModel::load,
        ),
        onBack = onBack,
    )
}

@Composable
fun SimulatorScreen(
    state: LoadState<SimulatorUiState>,
    stake: Stake?,
    saveFailed: Boolean,
    actions: SimulatorActions,
    onBack: () -> Unit,
) {
    StateContainer(
        state = state,
        onRetry = actions.onRetry,
        skeleton = { SimulatorSkeleton() },
        modifier = Modifier.fillMaxSize(),
    ) { simulator ->
        Column {
            if (saveFailed) SaveError()
            when (simulator) {
                is SimulatorUiState.Overview -> ExerciseList(simulator, actions, onBack)
                is SimulatorUiState.Running -> {
                    BackHandler(onBack = actions.onLeave)
                    RunningExercise(simulator, stake, actions)
                }
                is SimulatorUiState.Review -> {
                    BackHandler(onBack = actions.onLeave)
                    ExerciseReview(simulator, actions)
                }
            }
        }
    }
}

@Composable
private fun ExerciseList(overview: SimulatorUiState.Overview, actions: SimulatorActions, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.exercises), onBack = onBack)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = Spacing.l)) {
            item(key = "intro") {
                Note(
                    text = stringResource(
                        if (overview.next == null) R.string.simulator_all_done else R.string.simulator_intro,
                    ),
                    modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
                )
            }
            val (bitcoin, artificial) = overview.exercises.partition { it.name.isBitcoin }
            exerciseGroup(R.string.simulator_bitcoin, R.string.simulator_bitcoin_note, bitcoin, actions.onOpen)
            exerciseGroup(R.string.simulator_artificial, R.string.simulator_artificial_note, artificial, actions.onOpen)
        }
        overview.next?.let { next ->
            PrimaryButton(
                label = stringResource(
                    if (next.status == ExerciseStatus.New) R.string.simulator_new else R.string.simulator_resume,
                ),
                onClick = { actions.onOpen(next.scenarioId) },
                modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
            )
        }
    }
}

private fun LazyListScope.exerciseGroup(
    @StringRes title: Int,
    @StringRes note: Int,
    exercises: List<ExerciseItem>,
    onOpen: (scenarioId: String) -> Unit,
) {
    item(key = title) {
        Column(Modifier.padding(start = Spacing.l, top = Spacing.l, end = Spacing.l, bottom = Spacing.s)) {
            SectionTitle(stringResource(title))
            Text(
                text = stringResource(note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    items(exercises, key = { it.scenarioId }) { exercise ->
        ExerciseRow(exercise, onClick = { onOpen(exercise.scenarioId) })
    }
}

@Composable
private fun ExerciseRow(exercise: ExerciseItem, onClick: () -> Unit) {
    RowDivider()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = Sizes.row)
            .padding(horizontal = Spacing.l, vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(exerciseName(exercise.name), style = MaterialTheme.typography.labelLarge)
            Text(
                text = statusText(exercise.status),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        (exercise.status as? ExerciseStatus.Done)?.let { TradeResult(it.sum, it.money) }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
    }
}

@Composable
private fun statusText(status: ExerciseStatus): String = when (status) {
    ExerciseStatus.New -> stringResource(R.string.exercise_new)
    is ExerciseStatus.InProgress -> stringResource(R.string.exercise_in_progress, status.visible, status.total)
    is ExerciseStatus.Done -> {
        val done = stringResource(if (status.sum == null) R.string.exercise_done_no_trade else R.string.exercise_done)
        if (status.repeated) "$done. ${stringResource(R.string.exercise_repeated)}" else done
    }
}

/** Dollar, wenn der Trade im Replay-Konto steht, sonst R. Ohne Trade bleibt der Platz leer. */
@Composable
internal fun TradeResult(inR: Double?, money: Double?, style: TextStyle = ChartCraftTheme.numbers.medium) {
    when {
        money != null -> MoneyChange(money, Currency.USD, style = style)
        inR != null -> SignedValue(inR, NumberFormat::resultInR, style = style)
    }
}

/** Immer zweistellig, damit die Namen in der Liste bündig stehen. */
@Composable
internal fun exerciseName(name: ExerciseName): String = stringResource(
    if (name.isBitcoin) R.string.exercise_name_bitcoin else R.string.exercise_name,
    name.number.toString().padStart(2, '0'),
)

@Composable
private fun SimulatorSkeleton() {
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        repeat(SKELETON_ROWS) {
            SkeletonBlock(
                Modifier
                    .fillMaxWidth()
                    .height(SkeletonRow),
            )
        }
    }
}
