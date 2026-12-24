package ch.privat.chartcraft.feature.quiz

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private const val SKELETON_ANSWERS = 4

/** Alles, was der Quiz-Screen auslösen kann. */
class QuizActions(
    val onToggleTopic: (Topic) -> Unit,
    val onClearTopics: () -> Unit,
    val onStart: () -> Unit,
    val onAnswer: (String?) -> Unit,
    val onNext: () -> Unit,
    val onAbort: () -> Unit,
    val onRepeatMistakes: () -> Unit,
    val onCloseSummary: () -> Unit,
    val onOpenCard: (String) -> Unit,
    val onRetry: () -> Unit,
)

@Composable
fun QuizRoot(onOpenCard: (String) -> Unit, viewModel: QuizViewModel = viewModel(factory = QuizViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saveFailed by viewModel.saveFailed.collectAsStateWithLifecycle()
    QuizScreen(
        state = state,
        saveFailed = saveFailed,
        actions = QuizActions(
            onToggleTopic = viewModel::toggleTopic,
            onClearTopics = viewModel::clearTopics,
            onStart = viewModel::start,
            onAnswer = viewModel::answer,
            onNext = viewModel::next,
            onAbort = viewModel::abort,
            onRepeatMistakes = viewModel::repeatMistakes,
            onCloseSummary = viewModel::closeSummary,
            onOpenCard = onOpenCard,
            onRetry = viewModel::load,
        ),
    )
}

@Composable
fun QuizScreen(state: LoadState<QuizUiState>, saveFailed: Boolean, actions: QuizActions) {
    StateContainer(
        state = state,
        onRetry = actions.onRetry,
        skeleton = { QuizSkeleton() },
        modifier = Modifier.fillMaxSize(),
    ) { quiz ->
        Column {
            if (saveFailed) SaveError()
            when (quiz) {
                is QuizUiState.Setup -> QuizSetup(quiz, actions)
                is QuizUiState.Question -> RunningQuiz(quiz, actions)
                is QuizUiState.Summary -> {
                    BackHandler(onBack = actions.onCloseSummary)
                    QuizSummary(quiz, actions)
                }
            }
        }
    }
}

/** Abbrechen fragt nach, weil ein Quiz danach nicht weitergeführt werden kann. */
@Composable
private fun RunningQuiz(question: QuizUiState.Question, actions: QuizActions) {
    var confirmAbort by rememberSaveable { mutableStateOf(false) }
    BackHandler { confirmAbort = true }
    QuizQuestionScreen(question, actions, onClose = { confirmAbort = true })
    if (confirmAbort) {
        AlertDialog(
            onDismissRequest = { confirmAbort = false },
            title = { Text(stringResource(R.string.quiz_abort_title)) },
            text = { Text(stringResource(R.string.quiz_abort_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmAbort = false
                        actions.onAbort()
                    },
                ) { Text(stringResource(R.string.quiz_abort_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmAbort = false }) { Text(stringResource(R.string.quiz_abort_dismiss)) }
            },
        )
    }
}

@Composable
private fun SaveError() {
    Text(
        text = stringResource(R.string.save_error),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier
            .padding(horizontal = Spacing.l, vertical = Spacing.s)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun QuizSkeleton() {
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        SkeletonBlock(
            Modifier
                .fillMaxWidth()
                .height(QuizChartHeight),
        )
        repeat(SKELETON_ANSWERS) {
            SkeletonBlock(
                Modifier
                    .fillMaxWidth()
                    .height(Sizes.primaryButton),
            )
        }
    }
}
