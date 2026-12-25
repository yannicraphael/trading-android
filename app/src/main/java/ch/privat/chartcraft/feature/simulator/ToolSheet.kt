package ch.privat.chartcraft.feature.simulator

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.DrawingBar
import ch.privat.chartcraft.data.user.MAX_FAVORITES
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.ui.components.BottomSheet
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SwitchRow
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
        DrawingTool.PLAN -> R.string.tool_plan
    }

@get:DrawableRes
internal val DrawingTool.iconRes: Int
    get() = when (this) {
        DrawingTool.TREND_LINE -> R.drawable.ic_tool_trend_line
        DrawingTool.HORIZONTAL_LINE -> R.drawable.ic_tool_horizontal_line
        DrawingTool.RAY -> R.drawable.ic_tool_ray
        DrawingTool.CHANNEL -> R.drawable.ic_tool_channel
        DrawingTool.RECTANGLE -> R.drawable.ic_tool_rectangle
        DrawingTool.MEASURE -> R.drawable.ic_tool_measure
        DrawingTool.FIB_RETRACEMENT -> R.drawable.ic_tool_fib_retracement
        DrawingTool.FIB_EXTENSION -> R.drawable.ic_tool_fib_extension
        DrawingTool.FIB_PROJECTION -> R.drawable.ic_tool_fib_projection
        DrawingTool.FIB_EXPANSION -> R.drawable.ic_tool_fib_expansion
        DrawingTool.PLAN -> R.drawable.ic_tool_plan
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
        DrawingTool.PLAN -> R.string.tool_plan_text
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
        DrawingTool.PLAN -> listOf(R.string.point_entry, R.string.point_stop)
    }

/**
 * [onRead] öffnet das Kapitel zum Werkzeug. Mit [bar] lässt sich wählen, was in der Zeichenleiste steht.
 */
@Composable
internal fun ToolSheet(
    onSelect: (DrawingTool) -> Unit,
    onDismiss: () -> Unit,
    onRead: ((DrawingTool) -> Unit)? = null,
    bar: DrawingBar? = null,
    onChangeBar: (DrawingBar) -> Unit = {},
) {
    BottomSheet(onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = Spacing.l),
        ) {
            SectionTitle(
                stringResource(R.string.draw_choose),
                Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
            )
            if (bar != null) {
                val isFull = bar.favorites.size >= MAX_FAVORITES
                Note(
                    text = stringResource(if (isFull) R.string.favorites_full else R.string.favorites_hint),
                    modifier = Modifier.padding(horizontal = Spacing.l),
                )
            }
            // In den Übungen gibt es kein Auftragsblatt, zu dem ein Plan führen könnte.
            DrawingTool.entries.filter { bar != null || it != DrawingTool.PLAN }.forEach { tool ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ToolText(tool, onSelect, Modifier.weight(1f))
                    if (bar != null) FavoriteButton(tool, bar, onChangeBar)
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
            if (bar != null) {
                SwitchRow(
                    text = stringResource(R.string.keep_tool),
                    checked = bar.keepsTool,
                    onChange = { onChangeBar(bar.copy(keepsTool = it)) },
                    modifier = Modifier.padding(horizontal = Spacing.l),
                )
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
private fun FavoriteButton(tool: DrawingTool, bar: DrawingBar, onChangeBar: (DrawingBar) -> Unit) {
    val isFavorite = tool in bar.favorites
    IconToggleButton(
        checked = isFavorite,
        onCheckedChange = { onChangeBar(bar.toggled(tool)) },
        enabled = isFavorite || bar.favorites.size < MAX_FAVORITES,
    ) {
        Icon(
            painter = painterResource(if (isFavorite) R.drawable.ic_star_filled else R.drawable.ic_star),
            contentDescription = stringResource(R.string.favorite, stringResource(tool.labelRes)),
        )
    }
}

/** Werkzeug mit Stern. Die ganze Zeile ist der Schalter. */
@Composable
internal fun FavoriteRow(tool: DrawingTool, bar: DrawingBar, onChangeBar: (DrawingBar) -> Unit) {
    val isFavorite = tool in bar.favorites
    val enabled = isFavorite || bar.favorites.size < MAX_FAVORITES
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .toggleable(isFavorite, enabled, Role.Checkbox) { onChangeBar(bar.toggled(tool)) }
            .fillMaxWidth()
            .heightIn(min = Sizes.primaryButton)
            .padding(horizontal = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(tool.iconRes), contentDescription = null, tint = colors.onSurfaceVariant)
        Text(
            text = stringResource(tool.labelRes),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) colors.onSurface else colors.onSurfaceVariant,
        )
        Icon(
            painter = painterResource(if (isFavorite) R.drawable.ic_star_filled else R.drawable.ic_star),
            contentDescription = null,
            tint = if (isFavorite) colors.primary else colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun ToolText(tool: DrawingTool, onSelect: (DrawingTool) -> Unit, modifier: Modifier) {
    Row(
        modifier = modifier
            .clickable(role = Role.Button) { onSelect(tool) }
            .heightIn(min = Sizes.touchTarget)
            .padding(start = Spacing.l, end = Spacing.s, top = Spacing.s, bottom = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(tool.iconRes), contentDescription = null)
        Column {
            Text(stringResource(tool.labelRes), style = MaterialTheme.typography.bodyLarge)
            Note(stringResource(tool.textRes))
        }
    }
}
