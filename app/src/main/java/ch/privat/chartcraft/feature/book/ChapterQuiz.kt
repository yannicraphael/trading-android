package ch.privat.chartcraft.feature.book

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.QuizQuestion
import ch.privat.chartcraft.domain.pointAndFigure
import ch.privat.chartcraft.ui.chart.CandleChart
import ch.privat.chartcraft.ui.chart.ChartData
import ch.privat.chartcraft.ui.chart.FigureChart
import ch.privat.chartcraft.ui.chart.chartDescription
import ch.privat.chartcraft.ui.chart.rememberChartViewport
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.SecondaryButton
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing
import kotlin.random.Random

private val QuizChartHeight = 260.dp

/** Fragen am Kapitelende. Die Antworten werden nicht gespeichert und nicht gezählt. */
@Composable
internal fun ChapterQuiz(questions: List<QuizQuestion>) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    var chosenId by rememberSaveable { mutableStateOf<String?>(null) }
    val question = questions.getOrNull(index)

    fun show(next: Int) {
        chosenId = null
        index = next
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(stringResource(R.string.quiz_title), Modifier.weight(1f))
            if (question != null) {
                NumberText(
                    text = stringResource(R.string.quiz_position, index + 1, questions.size),
                    contentDescription = stringResource(R.string.quiz_position_spoken, index + 1, questions.size),
                )
            }
        }
        if (question == null) {
            Text(stringResource(R.string.quiz_finished), style = MaterialTheme.typography.bodyLarge)
            QuizButton(stringResource(R.string.quiz_again), onClick = { show(0) })
        } else {
            QuestionChart(question, answered = chosenId != null)
            Text(question.prompt, style = MaterialTheme.typography.titleMedium)
            val chosen = chosenId
            question.shuffledChoices().forEach { choice ->
                val isRight = when {
                    chosen == null -> null
                    choice.id == question.correctId -> true
                    choice.id == chosen -> false
                    else -> null
                }
                Answer(choice.label, isRight, onClick = { chosenId = choice.id }.takeIf { chosen == null })
            }
            if (chosen != null) {
                Resolution(question, chosen)
                QuizButton(
                    label = stringResource(
                        if (index < questions.lastIndex) R.string.quiz_next else R.string.quiz_finish,
                    ),
                    onClick = { show(index + 1) },
                )
            }
        }
    }
}

/** Nötige Gegenbewegung in Kästchen für eine neue Säule. */
private const val FIGURE_REVERSAL = 3

/** Vor der Antwort fehlen die Kerzen und Zeichnungen, welche die Lösung verraten. */
internal fun QuizQuestion.chartData(answered: Boolean): ChartData {
    val candles = chart.candles()
    return if (answered) {
        ChartData(candles, chart.drawings + chart.solution, indicators = chart.indicators)
    } else {
        ChartData(candles.take(chart.visible), chart.drawings, indicators = chart.indicators)
    }
}

/** Die richtige Antwort steht in den Daten oft zuerst. Die Reihenfolge bleibt pro Frage immer gleich. */
internal fun QuizQuestion.shuffledChoices() = choices.shuffled(Random(id.hashCode()))

@Composable
private fun QuestionChart(question: QuizQuestion, answered: Boolean) {
    val data = remember(question, answered) { question.chartData(answered) }
    val modifier = Modifier
        .fillMaxWidth()
        .height(QuizChartHeight)
    question.chart.box?.let { box ->
        val columns = remember(data) { pointAndFigure(data.candles.map { it.close }, box, FIGURE_REVERSAL) }
        FigureChart(columns, box, data.drawings, modifier)
        return
    }
    var viewport by rememberChartViewport(data.candles.size, key = question.id)
    CandleChart(
        data = data,
        viewport = { viewport },
        onViewportChange = { viewport = it },
        description = listOfNotNull(chartDescription(data), question.spoken).joinToString(" "),
        modifier = modifier,
    )
}

@Composable
private fun QuizButton(label: String, onClick: () -> Unit) {
    SecondaryButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touchTarget),
    ) { Text(label) }
}

/** Bleibt nach der Antwort stehen, damit sich alle nochmals vergleichen lassen. [isRight] ist null ohne Urteil. */
@Composable
private fun Answer(label: String, isRight: Boolean?, onClick: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    val color = when (isRight) {
        true -> ChartCraftTheme.trading.bullish
        false -> ChartCraftTheme.trading.bearish
        null -> if (onClick == null) colors.outlineVariant else colors.outline
    }
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, color, shape)
            .then(
                if (onClick == null) {
                    Modifier.semantics(mergeDescendants = true) {}
                } else {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                },
            )
            .heightIn(min = Sizes.touchTarget)
            .padding(Spacing.m),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (isRight != null) {
            Icon(
                painter = painterResource(if (isRight) R.drawable.ic_check else R.drawable.ic_close),
                contentDescription = stringResource(if (isRight) R.string.quiz_mark_right else R.string.quiz_mark_wrong),
                tint = color,
            )
        }
    }
}

@Composable
private fun Resolution(question: QuizQuestion, chosenId: String) {
    val chosen = question.choices.first { it.id == chosenId }
    ResultTitle(isCorrect = chosenId == question.correctId)
    Text(question.rule, style = MaterialTheme.typography.bodyLarge)
    chosen.whyNot?.let {
        Text(stringResource(R.string.quiz_why_not, chosen.label), style = MaterialTheme.typography.titleMedium)
        Text(it, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Richtig und falsch sind auch ohne Farbe an Symbol und Text erkennbar. */
@Composable
private fun ResultTitle(isCorrect: Boolean) {
    val color = if (isCorrect) ChartCraftTheme.trading.bullish else ChartCraftTheme.trading.bearish
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(if (isCorrect) R.drawable.ic_check else R.drawable.ic_close),
            contentDescription = null,
            tint = color,
        )
        Text(
            text = stringResource(if (isCorrect) R.string.quiz_right else R.string.quiz_wrong),
            style = MaterialTheme.typography.titleMedium,
            color = color,
        )
    }
}
