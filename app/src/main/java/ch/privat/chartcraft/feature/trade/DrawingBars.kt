package ch.privat.chartcraft.feature.trade

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.SavedDrawing
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.Magnet
import ch.privat.chartcraft.domain.hasStyle
import ch.privat.chartcraft.feature.simulator.Sketch
import ch.privat.chartcraft.feature.simulator.ToolSheet
import ch.privat.chartcraft.feature.simulator.hints
import ch.privat.chartcraft.feature.simulator.iconRes
import ch.privat.chartcraft.feature.simulator.labelRes
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing
import kotlin.math.abs

/** Platz für das längste Wort unter dem Magnet. */
private val MagnetWidth = 64.dp
private val GripWidth = 32.dp

/** So weit muss man die Leiste ziehen, damit sie an den anderen Rand springt. */
private val SwitchDistance = 48.dp

private enum class DrawingSheet { TOOLS, LIST, STYLE }

/**
 * Leiste über dem Chart: zur gewählten Zeichnung, sonst mit den liebsten Werkzeugen.
 * [onShow] rückt eine Zeichnung aus der Liste ins Bild.
 */
@Composable
internal fun DrawingBars(state: TradeUiState, actions: TradeActions, onShow: (id: String) -> Unit) {
    // Mit der Auswahl schliesst auch das Blatt, sonst öffnete es sich bei der nächsten Zeichnung von selbst.
    var sheet by rememberSaveable(state.selectedDrawing) { mutableStateOf<DrawingSheet?>(null) }
    val selected = state.selected
    if (selected != null) {
        SelectionBar(selected, actions, onStyle = { sheet = DrawingSheet.STYLE })
    } else if (state.bar.isShown) {
        FavoritesBar(state, actions, onOpen = { sheet = it })
    }
    when (sheet) {
        DrawingSheet.TOOLS -> ToolSheet(
            onSelect = {
                sheet = null
                actions.onSelectTool(it)
            },
            onDismiss = { sheet = null },
            onRead = {
                sheet = null
                actions.onOpenChapter(it.chapterId)
            },
            bar = state.bar,
            onChangeBar = actions.onChangeBar,
        )
        DrawingSheet.LIST -> DrawingListSheet(
            state = state,
            actions = actions,
            onSelect = {
                sheet = null
                actions.onSelectDrawing(it)
                onShow(it)
            },
            onDismiss = { sheet = null },
        )
        DrawingSheet.STYLE -> selected?.let { DrawingStyleSheet(it, actions, onDismiss = { sheet = null }) }
        null -> Unit
    }
}

@Composable
private fun FloatingBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) = Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) { Row(verticalAlignment = Alignment.CenterVertically, content = content) }

@Composable
private fun FavoritesBar(state: TradeUiState, actions: TradeActions, onOpen: (DrawingSheet) -> Unit) {
    var dragged by remember { mutableFloatStateOf(0f) }
    val bar = state.bar
    val move = { actions.onChangeBar(bar.copy(isOnTop = !bar.isOnTop)) }
    FloatingBar(Modifier.graphicsLayer { translationY = dragged }) {
        Box(
            modifier = Modifier
                .width(GripWidth)
                .heightIn(min = Sizes.touchTarget)
                .pointerInput(bar) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            val isTowardsOtherEdge = if (bar.isOnTop) dragged > 0 else dragged < 0
                            if (isTowardsOtherEdge && abs(dragged) > SwitchDistance.toPx()) move()
                            dragged = 0f
                        },
                        onDragCancel = { dragged = 0f },
                    ) { change, distance ->
                        change.consume()
                        dragged += distance
                    }
                }
                .clickable(role = Role.Button, onClick = move),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_grip),
                contentDescription = stringResource(if (bar.isOnTop) R.string.bar_down else R.string.bar_up),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        bar.favorites.forEach { tool ->
            IconToggleButton(
                checked = state.sketch?.tool == tool,
                onCheckedChange = { actions.onSelectTool(tool.takeIf { _ -> it }) },
            ) { Icon(painterResource(tool.iconRes), stringResource(tool.labelRes)) }
        }
        IconButton(onClick = { onOpen(DrawingSheet.TOOLS) }) {
            Icon(painterResource(R.drawable.ic_grid), stringResource(R.string.all_tools))
        }
        IconButton(onClick = { onOpen(DrawingSheet.LIST) }) {
            Icon(painterResource(R.drawable.ic_list), stringResource(R.string.drawing_list))
        }
    }
}

/** Eigener Text oder der Name des Werkzeugs. */
@Composable
internal fun drawingName(label: String?, tool: String): String = label?.takeIf { it.isNotBlank() }
    ?: DrawingTool.entries.find { it.name == tool }?.let { stringResource(it.labelRes) }.orEmpty()

internal val SavedDrawing.name: String @Composable get() = drawingName(label, tool)

/** Was sich mit der gewählten Zeichnung tun lässt. */
@Composable
private fun SelectionBar(drawing: SavedDrawing, actions: TradeActions, onStyle: () -> Unit) =
    FloatingBar(Modifier.fillMaxWidth()) {
        Text(
            text = drawing.name,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = Spacing.m)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        val hasStyle = DrawingTool.entries.find { it.name == drawing.tool }?.hasStyle == true
        if (hasStyle) BarButton(R.drawable.ic_style, R.string.style, onClick = onStyle)
        if (drawing.canHalt) {
            BarButton(
                iconRes = if (drawing.haltsReplay) R.drawable.ic_bell_filled else R.drawable.ic_bell,
                labelRes = if (drawing.haltsReplay) R.string.halt_off else R.string.halt_on,
            ) { actions.onChangeDrawing(drawing.withHalt(!drawing.haltsReplay)) }
        }
        if (drawing.tool == DrawingTool.PLAN.name) {
            TextButton(onClick = { actions.onOpenPlan(drawing.id) }) {
                LimitedFontScale { Text(stringResource(R.string.plan_order), maxLines = 1) }
            }
        }
        // Sonst steht «Duplizieren» beim Aussehen, neben der Glocke fehlte hier der Platz für den Namen.
        if (!hasStyle) BarButton(R.drawable.ic_copy, R.string.duplicate) { actions.onDuplicateDrawing(drawing.id) }
        BarButton(
            iconRes = if (drawing.locked) R.drawable.ic_lock else R.drawable.ic_lock_open,
            labelRes = if (drawing.locked) R.string.unlock else R.string.lock,
        ) { actions.onChangeDrawing(drawing.copy(locked = !drawing.locked)) }
        BarButton(R.drawable.ic_delete, R.string.draw_delete, !drawing.locked) { actions.onDeleteDrawing(drawing.id) }
        BarButton(R.drawable.ic_close, R.string.draw_deselect) { actions.onSelectDrawing(null) }
    }

@Composable
internal fun BarButton(
    @DrawableRes iconRes: Int,
    @StringRes labelRes: Int,
    enabled: Boolean = true,
    onClick: () -> Unit,
) = IconButton(onClick = onClick, enabled = enabled) { Icon(painterResource(iconRes), stringResource(labelRes)) }

@get:StringRes
private val Magnet.labelRes: Int
    get() = when (this) {
        Magnet.OFF -> R.string.magnet_off
        Magnet.WEAK -> R.string.magnet_weak
        Magnet.STRONG -> R.string.magnet_strong
    }

/** Sagt, welcher Punkt als Nächstes anzutippen ist. */
@Composable
internal fun SketchBar(sketch: Sketch, magnet: Magnet, actions: TradeActions, modifier: Modifier) = Surface(modifier) {
    Row(Modifier.padding(start = Spacing.l, end = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(
                R.string.draw_next_point,
                stringResource(sketch.tool.labelRes),
                stringResource(sketch.tool.hints[sketch.points.size]),
            ),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        MagnetButton(magnet, actions.onNextMagnet)
        IconButton(onClick = actions.onRemoveLastPoint, enabled = sketch.points.isNotEmpty()) {
            Icon(painterResource(R.drawable.ic_undo), stringResource(R.string.draw_undo_point))
        }
        IconButton(onClick = { actions.onSelectTool(null) }) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.draw_cancel))
        }
    }
}

/** Jeder Tipp schaltet eine Stufe weiter. */
@Composable
private fun MagnetButton(magnet: Magnet, onNext: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.magnet)
    Column(
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onNext)
            .heightIn(min = Sizes.touchTarget)
            .width(MagnetWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_magnet),
            contentDescription = description,
            tint = if (magnet == Magnet.OFF) colors.onSurfaceVariant else colors.primary,
        )
        LimitedFontScale {
            Text(stringResource(magnet.labelRes), style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
