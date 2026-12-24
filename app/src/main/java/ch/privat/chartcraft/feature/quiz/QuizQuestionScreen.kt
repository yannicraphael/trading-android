package ch.privat.chartcraft.feature.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.ui.chart.CandleChart
import ch.privat.chartcraft.ui.chart.chartDescription
import ch.privat.chartcraft.ui.chart.rememberChartViewport
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

internal val QuizChartHeight = 260.dp

/** Ab dieser Breite steht der Chart im Querformat neben den Antworten. */
private val SideBySideWidth = 560.dp

@Composable
internal fun QuizQuestionScreen(question: QuizUiState.Question, actions: QuizActions, onClose: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        QuizHeader(question, onClose)
        BoxWithConstraints(Modifier.weight(1f)) {
            if (maxWidth > maxHeight && maxWidth >= SideBySideWidth) {
                Row(Modifier.padding(horizontal = Spacing.l), horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
                    QuestionChart(
                        question,
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(bottom = Spacing.s),
                    )
                    Column(Modifier.weight(1f)) {
                        ScrollingContent(question.id, question.result != null, Modifier.weight(1f)) {
                            QuestionContent(question, actions)
                        }
                        if (question.result != null) NextButton(actions.onNext)
                    }
                }
            } else {
                Column(Modifier.padding(horizontal = Spacing.l)) {
                    ScrollingContent(question.id, question.result != null, Modifier.weight(1f)) {
                        QuestionChart(
                            question,
                            Modifier
                                .fillMaxWidth()
                                .height(QuizChartHeight),
                        )
                        QuestionContent(question, actions)
                    }
                    if (question.result != null) NextButton(actions.onNext)
                }
            }
        }
    }
}

/** Beginnt bei jeder neuen Frage und bei der Auflösung wieder oben. */
@Composable
private fun ScrollingContent(
    questionId: String,
    answered: Boolean,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    key(questionId, answered) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
            content = content,
        )
    }
}

@Composable
private fun QuizHeader(question: QuizUiState.Question, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Spacing.xs, end = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.quiz_abort_confirm))
        }
        NumberText(
            text = stringResource(R.string.quiz_position, question.index + 1, question.total),
            contentDescription = stringResource(R.string.quiz_position_spoken, question.index + 1, question.total),
        )
        LinearProgressIndicator(
            progress = { (question.index + 1f) / question.total },
            // Steht schon als Text daneben.
            modifier = Modifier
                .weight(1f)
                .clearAndSetSemantics {},
        )
    }
}

@Composable
private fun QuestionChart(question: QuizUiState.Question, modifier: Modifier) {
    var viewport by rememberChartViewport(question.chart.candles.size, key = question.id)
    CandleChart(
        data = question.chart,
        viewport = viewport,
        onViewportChange = { viewport = it },
        description = listOfNotNull(chartDescription(question.chart.candles), question.spoken).joinToString(" "),
        modifier = modifier,
    )
}

@Composable
private fun QuestionContent(question: QuizUiState.Question, actions: QuizActions) {
    if (question.result == null) {
        Text(
            text = question.prompt,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        question.choices.forEach { choice ->
            OutlinedButton(
                onClick = { actions.onAnswer(choice.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.touchTarget),
                shape = MaterialTheme.shapes.medium,
            ) { Text(choice.label) }
        }
        TextButton(onClick = { actions.onAnswer(null) }, modifier = Modifier.heightIn(min = Sizes.touchTarget)) {
            Text(stringResource(R.string.quiz_unknown))
        }
    } else {
        Resolution(question, question.result, onOpenCard = { actions.onOpenCard(question.result.cardId) })
    }
}

@Composable
private fun Resolution(question: QuizUiState.Question, result: AnswerResult, onOpenCard: () -> Unit) {
    ResultTitle(result)
    if (!result.isCorrect) {
        Text(
            text = stringResource(R.string.quiz_correct_answer, result.correctLabel),
            style = MaterialTheme.typography.titleMedium,
        )
    }
    Text(text = result.rule, style = MaterialTheme.typography.bodyLarge)
    val chosen = question.choices.find { it.id == result.chosenId }
    if (chosen != null && result.whyNot != null) {
        Text(
            text = stringResource(R.string.quiz_why_not, chosen.label),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(text = result.whyNot, style = MaterialTheme.typography.bodyLarge)
    }
    TextButton(onClick = onOpenCard, modifier = Modifier.heightIn(min = Sizes.touchTarget)) {
        Text(stringResource(R.string.open_card))
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
    }
}

/** Richtig und falsch sind auch ohne Farbe an Symbol und Text erkennbar. */
@Composable
private fun ResultTitle(result: AnswerResult) {
    val color = if (result.isCorrect) ChartCraftTheme.trading.bullish else ChartCraftTheme.trading.bearish
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {
            heading()
            liveRegion = LiveRegionMode.Polite
        },
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(if (result.isCorrect) R.drawable.ic_check else R.drawable.ic_close),
            contentDescription = null,
            tint = color,
        )
        Text(
            text = stringResource(
                when {
                    result.isCorrect -> R.string.quiz_right
                    result.chosenId == null -> R.string.quiz_not_known
                    else -> R.string.quiz_wrong
                },
            ),
            style = MaterialTheme.typography.titleMedium,
            color = color,
        )
    }
}

/** Bleibt unten stehen, damit der Knopf mit dem Daumen erreichbar ist. */
@Composable
private fun NextButton(onNext: () -> Unit) {
    Button(
        onClick = onNext,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.s)
            .heightIn(min = Sizes.primaryButton),
    ) { Text(stringResource(R.string.next)) }
}
