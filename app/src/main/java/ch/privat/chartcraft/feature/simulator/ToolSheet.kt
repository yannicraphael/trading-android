package ch.privat.chartcraft.feature.simulator

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

@get:StringRes
internal val DrawingTool.labelRes: Int
    get() = when (this) {
        DrawingTool.TREND_LINE -> R.string.tool_trend_line
        DrawingTool.HORIZONTAL_LINE -> R.string.tool_horizontal_line
        DrawingTool.RAY -> R.string.tool_ray
        DrawingTool.CHANNEL -> R.string.tool_channel
        DrawingTool.RECTANGLE -> R.string.tool_rectangle
        DrawingTool.MEASURE -> R.string.tool_measure
        DrawingTool.FIB_RETRACEMENT -> R.string.tool_fib_retracement
        DrawingTool.FIB_EXTENSION -> R.string.tool_fib_extension
        DrawingTool.FIB_PROJECTION -> R.string.tool_fib_projection
        DrawingTool.FIB_EXPANSION -> R.string.tool_fib_expansion
    }

@get:StringRes
private val DrawingTool.textRes: Int
    get() = when (this) {
        DrawingTool.TREND_LINE -> R.string.tool_trend_line_text
        DrawingTool.HORIZONTAL_LINE -> R.string.tool_horizontal_line_text
        DrawingTool.RAY -> R.string.tool_ray_text
        DrawingTool.CHANNEL -> R.string.tool_channel_text
        DrawingTool.RECTANGLE -> R.string.tool_rectangle_text
        DrawingTool.MEASURE -> R.string.tool_measure_text
        DrawingTool.FIB_RETRACEMENT -> R.string.tool_fib_retracement_text
        DrawingTool.FIB_EXTENSION -> R.string.tool_fib_extension_text
        DrawingTool.FIB_PROJECTION -> R.string.tool_fib_projection_text
        DrawingTool.FIB_EXPANSION -> R.string.tool_fib_expansion_text
    }

/** Was der jeweilige Punkt bedeutet, in der Reihenfolge des Antippens. */
internal val DrawingTool.hints: List<Int>
    get() = when (this) {
        DrawingTool.TREND_LINE, DrawingTool.RAY, DrawingTool.MEASURE ->
            listOf(R.string.point_first, R.string.point_second)
        DrawingTool.RECTANGLE -> listOf(R.string.point_corner, R.string.point_other_corner)
        DrawingTool.CHANNEL -> listOf(R.string.point_first, R.string.point_second, R.string.point_parallel)
        DrawingTool.HORIZONTAL_LINE -> listOf(R.string.point_price)
        DrawingTool.FIB_PROJECTION ->
            listOf(R.string.point_swing_start, R.string.point_swing_end, R.string.point_correction_end)
        DrawingTool.FIB_RETRACEMENT, DrawingTool.FIB_EXTENSION, DrawingTool.FIB_EXPANSION ->
            listOf(R.string.point_swing_start, R.string.point_swing_end)
    }

@OptIn(ExperimentalMaterial3Api::class)
/**
 * [onUndo] entfernt die letzte Zeichnung und fehlt, wenn es keine gibt oder der Knopf anderswo steht.
 * [onRead] öffnet das Kapitel zum Werkzeug.
 */
@Composable
internal fun ToolSheet(
    onSelect: (DrawingTool) -> Unit,
    onDismiss: () -> Unit,
    onUndo: (() -> Unit)? = null,
    onRead: ((DrawingTool) -> Unit)? = null,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = Spacing.l),
        ) {
            SectionTitle(
                stringResource(R.string.draw_choose),
                Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
            )
            DrawingTool.entries.forEach { tool ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ToolText(tool, onSelect, Modifier.weight(1f))
                    if (onRead != null) {
                        IconButton(onClick = { onRead(tool) }, Modifier.padding(end = Spacing.xs)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_tab_book),
                                contentDescription = stringResource(R.string.read_about, stringResource(tool.labelRes)),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (onUndo != null) {
                TextButton(
                    onClick = onUndo,
                    modifier = Modifier
                        .padding(horizontal = Spacing.s)
                        .heightIn(min = Sizes.touchTarget),
                ) { Text(stringResource(R.string.draw_undo)) }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .padding(horizontal = Spacing.s)
                    .heightIn(min = Sizes.touchTarget),
            ) { Text(stringResource(R.string.cancel)) }
        }
    }
}

@Composable
private fun ToolText(tool: DrawingTool, onSelect: (DrawingTool) -> Unit, modifier: Modifier) {
    Column(
        modifier
            .clickable(role = Role.Button) { onSelect(tool) }
            .heightIn(min = Sizes.touchTarget)
            .padding(horizontal = Spacing.l, vertical = Spacing.s),
    ) {
        Text(stringResource(tool.labelRes), style = MaterialTheme.typography.bodyLarge)
        Text(
            text = stringResource(tool.textRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
