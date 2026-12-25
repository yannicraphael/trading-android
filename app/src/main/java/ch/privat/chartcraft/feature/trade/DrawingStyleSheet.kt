package ch.privat.chartcraft.feature.trade

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.SavedDrawing
import ch.privat.chartcraft.data.user.look
import ch.privat.chartcraft.domain.DrawingColor
import ch.privat.chartcraft.domain.DrawingStyle
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.FILL_PERCENTS
import ch.privat.chartcraft.domain.LINE_WIDTHS
import ch.privat.chartcraft.domain.LineDash
import ch.privat.chartcraft.domain.LineExtension
import ch.privat.chartcraft.domain.MAX_LABEL_LENGTH
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.hasExtension
import ch.privat.chartcraft.domain.hasFill
import ch.privat.chartcraft.domain.hasLabel
import ch.privat.chartcraft.domain.newRatio
import ch.privat.chartcraft.domain.ratios
import ch.privat.chartcraft.domain.ratiosOf
import ch.privat.chartcraft.domain.toJson
import ch.privat.chartcraft.ui.components.BottomSheet
import ch.privat.chartcraft.ui.components.SwitchRow
import ch.privat.chartcraft.ui.components.TextTabs
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private val SheetHeight = 360.dp
private val ColorSize = 32.dp

@get:StringRes
internal val DrawingColor.labelRes: Int
    get() = when (this) {
        DrawingColor.BLUE -> R.string.color_blue
        DrawingColor.CYAN -> R.string.color_cyan
        DrawingColor.AMBER -> R.string.color_amber
        DrawingColor.ORANGE -> R.string.color_orange
        DrawingColor.PINK -> R.string.color_pink
        DrawingColor.BROWN -> R.string.color_brown
        DrawingColor.GREY -> R.string.color_grey
        DrawingColor.CONTRAST -> R.string.color_contrast
    }

@get:StringRes
internal val LineDash.labelRes: Int
    get() = when (this) {
        LineDash.SOLID -> R.string.dash_solid
        LineDash.DASHED -> R.string.dash_dashed
        LineDash.DOTTED -> R.string.dash_dotted
    }

@get:StringRes
private val LineExtension.labelRes: Int
    get() = when (this) {
        LineExtension.NONE -> R.string.extend_none
        LineExtension.RIGHT -> R.string.extend_right
        LineExtension.BOTH -> R.string.extend_both
    }

/** Gewählte Farbe oder jene des Werkzeugs. */
internal fun DrawingStyle.colorFor(tool: DrawingTool): DrawingColor =
    color ?: if (tool.ratios.isEmpty()) DrawingColor.BLUE else DrawingColor.AMBER

/** Aussehen der gewählten Zeichnung. Jede Änderung gilt sofort und lässt sich rückgängig machen. */
@Composable
internal fun DrawingStyleSheet(drawing: SavedDrawing, actions: TradeActions, onDismiss: () -> Unit) {
    BottomSheet(onDismiss, showsBehind = true) { DrawingStyleOptions(drawing, actions) }
}

@Composable
internal fun DrawingStyleOptions(drawing: SavedDrawing, actions: TradeActions) {
    val tool = DrawingTool.entries.find { it.name == drawing.tool } ?: return
    val style = drawing.look().style
    val change = { changed: DrawingStyle -> actions.onChangeDrawing(drawing.copy(styleJson = changed.toJson())) }
    Column(
        modifier = Modifier
            .heightIn(max = SheetHeight)
            .verticalScroll(rememberScrollState())
            .padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        ColorChoice(style.colorFor(tool)) { change(style.copy(color = it)) }
        Choice(R.string.style_width, LINE_WIDTHS, style.width, { change(style.copy(width = it)) }) { "$it" }
        Choice(R.string.style_dash, LineDash.entries, style.dash, { change(style.copy(dash = it)) }) {
            stringResource(it.labelRes)
        }
        if (tool.hasFill) {
            Choice(R.string.style_fill, FILL_PERCENTS, style.fill, { change(style.copy(fill = it)) }) { "$it %" }
        }
        if (tool.hasExtension) {
            Choice(R.string.style_extend, LineExtension.entries, style.extension, { change(style.copy(extension = it)) }) {
                stringResource(it.labelRes)
            }
        }
        if (tool.ratios.isNotEmpty()) Levels(tool, style, change)
        if (tool.hasLabel) {
            SwitchRow(stringResource(R.string.style_price), style.showsPrice, { change(style.copy(showsPrice = it)) })
            LabelField(drawing, actions)
        }
        FlowRow {
            TextButton(onClick = { actions.onDuplicateDrawing(drawing.id) }) { Text(stringResource(R.string.duplicate)) }
            TextButton(onClick = { actions.onSetStandard(tool, style) }) { Text(stringResource(R.string.style_standard)) }
            TextButton(
                onClick = {
                    actions.onSetStandard(tool, null)
                    actions.onChangeDrawing(drawing.copy(styleJson = null))
                },
            ) { Text(stringResource(R.string.style_factory)) }
        }
    }
}

@Composable
internal fun Caption(@StringRes textRes: Int) = Text(
    text = stringResource(textRes),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
internal fun <T> Choice(
    @StringRes titleRes: Int,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
) = Column {
    Caption(titleRes)
    TextTabs(options, selected, onSelect, label, equalWidth = true)
}

@Composable
internal fun ColorChoice(selected: DrawingColor?, onSelect: (DrawingColor) -> Unit) = Column {
    Caption(R.string.style_color)
    Row(Modifier.selectableGroup()) {
        DrawingColor.entries.forEach { color ->
            val name = stringResource(color.labelRes)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = Sizes.touchTarget)
                    .selectable(color == selected, role = Role.RadioButton) { onSelect(color) }
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(ColorSize)
                        .background(ChartCraftTheme.trading.drawingColors[color.ordinal], CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (color == selected) {
                        // Der Haken trägt die Auswahl, die Farbe allein genügt nicht.
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.surface,
                        )
                    }
                }
            }
        }
    }
}

/** Mitgelieferte Niveaus lassen sich abwählen, eigene wieder entfernen. */
@Composable
private fun Levels(tool: DrawingTool, style: DrawingStyle, onChange: (DrawingStyle) -> Unit) = Column {
    Caption(R.string.style_levels)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        style.ratiosOf(tool).forEach { ratio ->
            val label = NumberFormat.fibLevel(ratio)
            if (ratio in tool.ratios) {
                val isShown = ratio !in style.hiddenRatios
                FilterChip(
                    selected = isShown,
                    onClick = {
                        val hidden = if (isShown) style.hiddenRatios + ratio else style.hiddenRatios - ratio
                        onChange(style.copy(hiddenRatios = hidden))
                    },
                    label = { Text(label) },
                    leadingIcon = {
                        if (isShown) Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                    },
                )
            } else {
                InputChip(
                    selected = true,
                    onClick = { onChange(style.copy(extraRatios = style.extraRatios - ratio)) },
                    label = { Text(label) },
                    trailingIcon = {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.level_remove, label))
                    },
                )
            }
        }
    }
    NewLevel(tool, style, onChange)
}

@Composable
private fun NewLevel(tool: DrawingTool, style: DrawingStyle, onChange: (DrawingStyle) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val ratio = style.newRatio(text, tool)
    val add = {
        if (ratio != null) {
            onChange(style.copy(extraRatios = style.extraRatios + ratio))
            text = ""
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            label = { Text(stringResource(R.string.level_new)) },
            supportingText = if (text.isNotEmpty() && ratio == null) {
                { Text(stringResource(R.string.level_range)) }
            } else {
                null
            },
            isError = text.isNotEmpty() && ratio == null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions { add() },
        )
        IconButton(onClick = add, enabled = ratio != null) {
            Icon(painterResource(R.drawable.ic_plus), stringResource(R.string.level_add))
        }
    }
}

/** Gespeichert wird erst am Ende, sonst wäre jeder Buchstabe ein eigener Schritt beim Rückgängigmachen. */
@Composable
private fun LabelField(drawing: SavedDrawing, actions: TradeActions) {
    var text by rememberSaveable(drawing.id) { mutableStateOf(drawing.label.orEmpty()) }
    val focus = LocalFocusManager.current
    val save by rememberUpdatedState { actions.onChangeDrawing(drawing.copy(label = text.trim().ifEmpty { null })) }
    DisposableEffect(drawing.id) { onDispose { save() } }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it.take(MAX_LABEL_LENGTH) },
        label = { Text(stringResource(R.string.style_label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions {
            save()
            focus.clearFocus()
        },
        modifier = Modifier.fillMaxWidth(),
    )
}
