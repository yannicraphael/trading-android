package ch.privat.chartcraft.feature.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import ch.privat.chartcraft.R
import ch.privat.chartcraft.ui.components.LabeledValue
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.TopicChips
import ch.privat.chartcraft.ui.components.labelRes
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

@Composable
internal fun QuizSetup(setup: QuizUiState.Setup, actions: QuizActions) {
    ScreenWithButtons(
        title = stringResource(R.string.tab_quiz),
        content = {
            Text(stringResource(R.string.quiz_intro), style = MaterialTheme.typography.bodyLarge)
            SectionTitle(stringResource(R.string.quiz_topics))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                TopicChips(setup.selected, actions.onToggleTopic, actions.onClearTopics)
            }
            Text(
                text = pluralStringResource(R.plurals.question_count, setup.length, setup.length),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        buttons = { PrimaryButton(stringResource(R.string.quiz_start), actions.onStart) },
    )
}

@Composable
internal fun QuizSummary(summary: QuizUiState.Summary, actions: QuizActions) {
    ScreenWithButtons(
        title = stringResource(R.string.quiz_result),
        content = {
            NumberText(
                text = stringResource(R.string.quiz_score, summary.correct, summary.total),
                style = ChartCraftTheme.numbers.large,
                contentDescription = stringResource(R.string.quiz_score_spoken, summary.correct, summary.total),
            )
            if (summary.unknown > 0) {
                Text(
                    text = stringResource(R.string.quiz_unknown_count, summary.unknown),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            summary.byTopic.forEach { (topic, score) ->
                LabeledValue(label = stringResource(topic.labelRes), modifier = Modifier.fillMaxWidth()) {
                    NumberText(
                        text = stringResource(R.string.quiz_score, score.correct, score.total),
                        contentDescription = stringResource(R.string.quiz_score_spoken, score.correct, score.total),
                    )
                }
            }
            if (summary.mistakes.isNotEmpty()) SectionTitle(stringResource(R.string.quiz_mistakes))
            summary.mistakes.forEach { MistakeRow(it, onClick = { actions.onOpenCard(it.cardId) }) }
        },
        buttons = {
            if (summary.mistakes.isNotEmpty()) {
                OutlinedButton(
                    onClick = actions.onRepeatMistakes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.touchTarget),
                ) { Text(stringResource(R.string.quiz_repeat_mistakes)) }
            }
            PrimaryButton(stringResource(R.string.done), actions.onCloseSummary)
        },
    )
}

/** Führt zur passenden Regelkarte. */
@Composable
private fun MistakeRow(mistake: Mistake, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = stringResource(R.string.quiz_correct_answer, mistake.correctLabel),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = mistake.prompt,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Inhalt scrollt, die Knöpfe bleiben unten im Daumenbereich. */
@Composable
private fun ScreenWithButtons(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
    buttons: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
        Column(
            modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
            content = buttons,
        )
    }
}

@Composable
private fun PrimaryButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.primaryButton),
    ) { Text(label) }
}
