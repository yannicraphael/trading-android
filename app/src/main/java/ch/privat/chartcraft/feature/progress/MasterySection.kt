package ch.privat.chartcraft.feature.progress

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.MasteryLevel
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.ui.components.EmptyState
import ch.privat.chartcraft.ui.components.LabeledValue
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.components.SkeletonBlock
import ch.privat.chartcraft.ui.components.StateContainer
import ch.privat.chartcraft.ui.components.labelRes
import ch.privat.chartcraft.ui.theme.Spacing

private val SkeletonHeight = 64.dp

@get:StringRes
private val MasteryLevel.labelRes: Int
    get() = when (this) {
        MasteryLevel.NEW -> R.string.mastery_new
        MasteryLevel.BUILDING -> R.string.mastery_building
        MasteryLevel.SOLID -> R.string.mastery_solid
        MasteryLevel.SECURE -> R.string.mastery_secure
    }

@Composable
fun MasterySection(state: LoadState<List<TopicMastery>>, onRetry: () -> Unit, onStartQuiz: () -> Unit) {
    StateContainer(state = state, onRetry = onRetry, skeleton = { MasterySkeleton() }) { topics ->
        if (topics.all { it.answers == 0 }) {
            EmptyState(
                text = stringResource(R.string.mastery_empty),
                actionLabel = stringResource(R.string.mastery_first_quiz),
                onAction = onStartQuiz,
            )
        } else {
            Column(
                modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
                verticalArrangement = Arrangement.spacedBy(Spacing.l),
            ) {
                topics.forEach { TopicRow(it) }
                Text(
                    text = stringResource(R.string.mastery_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TopicRow(mastery: TopicMastery) {
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        LabeledValue(label = stringResource(mastery.topic.labelRes), modifier = Modifier.fillMaxWidth()) {
            NumberText(NumberFormat.percent(mastery.fraction))
        }
        LinearProgressIndicator(
            progress = { mastery.fraction?.toFloat() ?: 0f },
            // Der Wert steht schon als Text darüber.
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {},
        )
        LabeledValue(label = stringResource(mastery.level.labelRes), modifier = Modifier.fillMaxWidth()) {
            Text(
                text = pluralStringResource(R.plurals.quiz_answer_count, mastery.answers, mastery.answers),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MasterySkeleton() {
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        repeat(Topic.entries.size) {
            SkeletonBlock(
                Modifier
                    .fillMaxWidth()
                    .height(SkeletonHeight),
            )
        }
    }
}
