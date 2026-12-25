package ch.privat.chartcraft.feature.trade

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.SavedDrawing
import ch.privat.chartcraft.data.user.look
import ch.privat.chartcraft.domain.DrawingStyle
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.LINE_WIDTHS
import ch.privat.chartcraft.domain.LineDash
import ch.privat.chartcraft.domain.Magnet
import ch.privat.chartcraft.domain.hasStyle
import ch.privat.chartcraft.domain.toJson
import ch.privat.chartcraft.feature.simulator.Sketch
import ch.privat.chartcraft.feature.simulator.ToolSheet
import ch.privat.chartcraft.feature.simulator.hints
import ch.privat.chartcraft.feature.simulator.iconRes
import ch.privat.chartcraft.feature.simulator.labelRes
import ch.privat.chartcraft.ui.chart.dashEffect
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing
import kotlin.math.abs

/** Platz für das längste Wort unter dem Magnet. */
private val MagnetWidth = 64.dp
private val GripWidth = 24.dp
private val SwatchSize = 24.dp
private val SampleWidth = 28.dp
private val ColorMenuWidth = 344.dp

/** So weit muss man die Leiste ziehen, damit sie an den anderen Rand springt. */
private val SwitchDistance = 48.dp

internal enum class DrawingSheet { TOOLS, LIST, STYLE }

/** Blätter zu den Leisten. [onShow] rückt eine Zeichnung aus der Liste ins Bild. */
@Composable
internal fun DrawingSheets(
    sheet: DrawingSheet?,
    state: TradeUiState,
    actions: TradeActions,
    onDismiss: () -> Unit,
    onShow: (id: String) -> Unit,
) {
    when (sheet) {
        DrawingSheet.TOOLS -> ToolSheet(
            onSelect = {
                onDismiss()
                actions.onSelectTool(it)
            },
            onDismiss = onDismiss,
            onRead = {
                onDismiss()
                actions.onOpenChapter(it.chapterId)
            },
            bar = state.bar,
            onChangeBar = actions.onChangeBar,
        )
        DrawingSheet.LIST -> DrawingListSheet(
            state = state,
            actions = actions,
            onSelect = {
                onDismiss()
                actions.onSelectDrawing(it)
                onShow(it)
            },
            onDismiss = onDismiss,
        )
        DrawingSheet.STYLE -> state.selected?.let { DrawingStyleSheet(it, actions, onDismiss = onDismiss) }
        null -> Unit
    }
}

@Composable
private fun FloatingBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) = Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) { Row(verticalAlignment = Alignment.CenterVertically, content = content) }

/** Die liebsten Werkzeuge in einer eigenen Zeile, damit sie Kerzen und Volumen nicht verdecken. */
@Composable
internal fun FavoritesBar(state: TradeUiState, actions: TradeActions, onOpen: (DrawingSheet) -> Unit) {
    var dragged by remember { mutableFloatStateOf(0f) }
    val bar = state.bar
    val move = { actions.onChangeBar(bar.copy(isOnTop = !bar.isOnTop)) }
    FloatingBar(
        Modifier
            .padding(horizontal = Spacing.m, vertical = Spacing.xs)
            .graphicsLayer { translationY = dragged },
    ) {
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
            FilledIconToggleButton(
                checked = state.sketch?.tool == tool,
                onCheckedChange = { actions.onSelectTool(tool.takeIf { _ -> it }) },
                modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.medium,
                colors = IconButtonDefaults.filledIconToggleButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    checkedContainerColor = MaterialTheme.colorScheme.primary,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) { Icon(painterResource(tool.iconRes), stringResource(tool.labelRes)) }
        }
        IconButton(onClick = { onOpen(DrawingSheet.TOOLS) }, Modifier.weight(1f)) {
            Icon(painterResource(R.drawable.ic_grid), stringResource(R.string.all_tools))
        }
        IconButton(onClick = { onOpen(DrawingSheet.LIST) }, Modifier.weight(1f)) {
            Icon(painterResource(R.drawable.ic_list), stringResource(R.string.drawing_list))
        }
    }
}

/** Eigener Text oder der Name des Werkzeugs. */
@Composable
internal fun drawingName(label: String?, tool: String): String = label?.takeIf { it.isNotBlank() }
    ?: DrawingTool.entries.find { it.name == tool }?.let { stringResource(it.labelRes) }.orEmpty()

internal val SavedDrawing.name: String @Composable get() = drawingName(label, tool)

/** Was sich mit der gewählten Zeichnung tun lässt. Das Aussehen ist direkt zu sehen und zu ändern. */
@Composable
internal fun SelectionBar(drawing: SavedDrawing, actions: TradeActions, onMore: () -> Unit) {
    val name = drawing.name
    val tool = DrawingTool.entries.find { it.name == drawing.tool }
    // Der Knopf braucht den Platz von Stärke und Strichart. Beide stehen auch beim Aussehen.
    val canScale = tool == DrawingTool.FIB_RETRACEMENT
    FloatingBar(
        Modifier
            .fillMaxWidth()
            .semantics {
                liveRegion = LiveRegionMode.Polite
                paneTitle = name
            },
    ) {
        val each = Modifier.weight(1f)
        if (tool?.hasStyle == true) {
            QuickStyle(tool, drawing.look().style, each, hasLine = !canScale) { actions.onChangeDrawing(drawing.copy(styleJson = it.toJson())) }
        }
        if (tool == DrawingTool.PLAN) {
            TextButton(onClick = { actions.onOpenPlan(drawing.id) }) {
                LimitedFontScale { Text(stringResource(R.string.plan_order), maxLines = 1) }
            }
        }
        if (drawing.canHalt) {
            BarButton(
                iconRes = if (drawing.haltsReplay) R.drawable.ic_bell_filled else R.drawable.ic_bell,
                labelRes = if (drawing.haltsReplay) R.string.halt_off else R.string.halt_on,
                modifier = each,
            ) { actions.onChangeDrawing(drawing.withHalt(!drawing.haltsReplay)) }
        }
        BarButton(
            iconRes = if (drawing.locked) R.drawable.ic_lock else R.drawable.ic_lock_open,
            labelRes = if (drawing.locked) R.string.unlock else R.string.lock,
            modifier = each,
        ) { actions.onChangeDrawing(drawing.copy(locked = !drawing.locked)) }
        BarButton(
            iconRes = R.drawable.ic_delete,
            labelRes = R.string.draw_delete,
            modifier = each,
            enabled = !drawing.locked,
            tint = MaterialTheme.colorScheme.error,
        ) { actions.onDeleteDrawing(drawing.id) }
        // «Duplizieren» steht beim Aussehen. Neben Glocke und Linienart fehlt hier der Platz.
        if (tool?.hasStyle == true) {
            BarButton(R.drawable.ic_more, R.string.style, each, onClick = onMore)
        } else {
            BarButton(R.drawable.ic_copy, R.string.duplicate, each) { actions.onDuplicateDrawing(drawing.id) }
        }
        if (canScale) {
            Button(
                onClick = { actions.onOpenPlan(drawing.id) },
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = Spacing.m),
                modifier = Modifier
                    .padding(Spacing.xs)
                    .heightIn(min = Sizes.touchTarget),
            ) { LimitedFontScale { Text(stringResource(R.string.scaled_open), maxLines = 1) } }
        }
    }
}

/** Farbe, Stärke und Strichart, wie sie gerade sind. Ein Tipp öffnet die Auswahl daneben. */
@Composable
private fun QuickStyle(
    tool: DrawingTool,
    style: DrawingStyle,
    modifier: Modifier,
    hasLine: Boolean,
    onChange: (DrawingStyle) -> Unit,
) {
    val color = style.colorFor(tool)
    val shown = ChartCraftTheme.trading.drawingColors[color.ordinal]
    val ink = MaterialTheme.colorScheme.onSurface
    MenuButton(R.string.style_color, stringResource(color.labelRes), modifier, face = {
        Box(
            Modifier
                .size(SwatchSize)
                .background(shown, CircleShape)
                .border(2.dp, ink, CircleShape),
        )
    }) { close ->
        Box(
            Modifier
                .width(ColorMenuWidth)
                .padding(horizontal = Spacing.m),
        ) {
            ColorChoice(color) {
                close()
                onChange(style.copy(color = it))
            }
        }
    }
    if (!hasLine) return
    MenuButton(R.string.style_width, "${style.width} dp", modifier, face = {
        LimitedFontScale { Text("${style.width} dp", style = MaterialTheme.typography.labelLarge, maxLines = 1) }
    }) { close ->
        LINE_WIDTHS.forEach { width ->
            DropdownMenuItem(
                text = { Text("$width dp") },
                trailingIcon = { LineSample(style.copy(width = width), shown) },
                onClick = {
                    close()
                    onChange(style.copy(width = width))
                },
            )
        }
    }
    MenuButton(R.string.style_dash, stringResource(style.dash.labelRes), modifier, face = {
        LineSample(style.copy(width = 2), ink)
    }) { close ->
        LineDash.entries.forEach { dash ->
            DropdownMenuItem(
                text = { Text(stringResource(dash.labelRes)) },
                trailingIcon = { LineSample(style.copy(dash = dash), shown) },
                onClick = {
                    close()
                    onChange(style.copy(dash = dash))
                },
            )
        }
    }
}

/** Knopf, der seinen Wert als [face] zeigt und darunter eine kleine Auswahl öffnet. */
@Composable
private fun MenuButton(
    @StringRes labelRes: Int,
    value: String,
    modifier: Modifier,
    face: @Composable () -> Unit,
    menu: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    var isOpen by remember { mutableStateOf(false) }
    val description = "${stringResource(labelRes)}: $value"
    Box(modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(Sizes.touchTarget)
                .clip(MaterialTheme.shapes.medium)
                .clickable(role = Role.Button) { isOpen = true }
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    onClick {
                        isOpen = true
                        true
                    }
                },
            contentAlignment = Alignment.Center,
        ) { face() }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) { menu { isOpen = false } }
    }
}

@Composable
private fun LineSample(style: DrawingStyle, color: Color) = Canvas(Modifier.size(SampleWidth, SwatchSize)) {
    drawLine(
        color = color,
        start = Offset(0f, center.y),
        end = Offset(size.width, center.y),
        strokeWidth = style.width.dp.toPx(),
        pathEffect = dashEffect(style),
    )
}

@Composable
internal fun BarButton(
    @DrawableRes iconRes: Int,
    @StringRes labelRes: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
    onClick: () -> Unit,
) = IconButton(onClick = onClick, modifier = modifier, enabled = enabled) {
    Icon(
        painter = painterResource(iconRes),
        contentDescription = stringResource(labelRes),
        tint = if (enabled && tint.isSpecified) tint else LocalContentColor.current,
    )
}

@get:StringRes
internal val Magnet.labelRes: Int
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
