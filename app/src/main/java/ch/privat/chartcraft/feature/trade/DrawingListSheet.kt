package ch.privat.chartcraft.feature.trade

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.SavedDrawing
import ch.privat.chartcraft.data.user.toDrawing
import ch.privat.chartcraft.domain.Drawing
import ch.privat.chartcraft.domain.DrawingTool
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.points
import ch.privat.chartcraft.feature.simulator.iconRes
import ch.privat.chartcraft.ui.components.BottomSheet
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SwitchRow
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

/** Alle Zeichnungen, die oberste zuerst. Der sichere Weg, wenn mehrere übereinander liegen. */
@Composable
internal fun DrawingListSheet(
    state: TradeUiState,
    actions: TradeActions,
    onSelect: (id: String) -> Unit,
    onDismiss: () -> Unit,
) = BottomSheet(onDismiss) { DrawingList(state, actions, onSelect) }

@Composable
internal fun DrawingList(state: TradeUiState, actions: TradeActions, onSelect: (id: String) -> Unit) = Column(
    Modifier
        .verticalScroll(rememberScrollState())
        .padding(bottom = Spacing.l),
) {
    SectionTitle(stringResource(R.string.drawing_list), Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s))
    NewLine(actions.onAddLine)
    if (state.drawings.isEmpty()) {
        Note(stringResource(R.string.drawing_list_empty), Modifier.padding(horizontal = Spacing.l))
        return@Column
    }
    SwitchRow(
        text = stringResource(R.string.hide_all),
        checked = state.hidesDrawings,
        onChange = actions.onHideDrawings,
        modifier = Modifier.padding(horizontal = Spacing.l),
    )
    state.drawings.asReversed().forEach { DrawingRow(it, state.isVisible(it), actions) { onSelect(it.id) } }
}

/** Waagrechte Linie bei einem eingetippten Kurs, für genaue Werte und für alle, die nicht im Chart tippen können. */
@Composable
private fun NewLine(onAdd: (price: Double) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val price = NumberFormat.parsePrice(text)?.takeIf { it > 0 }
    val add = {
        if (price != null) {
            onAdd(price)
            text = ""
        }
    }
    Row(Modifier.padding(start = Spacing.l, end = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            label = { Text(stringResource(R.string.line_at_price)) },
            isError = text.isNotEmpty() && price == null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions { add() },
        )
        IconButton(onClick = add, enabled = price != null) {
            Icon(painterResource(R.drawable.ic_plus), stringResource(R.string.line_add))
        }
    }
}

/** Sichtbare Zeichnungen mit ihren Kursen für die Vorlesefunktion. Leer ohne Zeichnungen. */
@Composable
internal fun TradeUiState.spokenDrawings(): String {
    val shown = drawings.filter(::isVisible)
    if (shown.isEmpty()) return ""
    val names = shown.map { drawing ->
        val prices = drawing.toDrawing { 0 }?.points.orEmpty().map { NumberFormat.price(it.price) }.distinct()
        (listOf(drawing.name) + prices).joinToString(" ")
    }
    return stringResource(R.string.chart_drawings, names.joinToString(", "))
}

@Composable
private fun DrawingRow(drawing: SavedDrawing, isVisible: Boolean, actions: TradeActions, onSelect: () -> Unit) {
    val tool = DrawingTool.entries.find { it.name == drawing.tool } ?: return
    // Mehrere waagrechte Linien liessen sich sonst nicht unterscheiden.
    val price = (drawing.toDrawing { 0 } as? Drawing.HorizontalLine)?.price
    Row(Modifier.padding(end = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(enabled = isVisible, role = Role.Button, onClick = onSelect)
                .heightIn(min = Sizes.row)
                .padding(start = Spacing.l),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val colors = MaterialTheme.colorScheme
            val color = if (isVisible) colors.onSurface else colors.onSurfaceVariant
            Icon(painterResource(tool.iconRes), contentDescription = null, tint = color)
            Text(
                text = listOfNotNull(drawing.name, price?.let(NumberFormat::price)).joinToString(" "),
                style = MaterialTheme.typography.bodyLarge,
                color = color,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (drawing.haltsReplay) {
                Icon(painterResource(R.drawable.ic_bell_filled), stringResource(R.string.halts_here), tint = color)
            }
        }
        BarButton(
            iconRes = if (drawing.hidden) R.drawable.ic_eye_off else R.drawable.ic_eye,
            labelRes = if (drawing.hidden) R.string.show else R.string.hide,
        ) { actions.onChangeDrawing(drawing.copy(hidden = !drawing.hidden)) }
        BarButton(
            iconRes = if (drawing.locked) R.drawable.ic_lock else R.drawable.ic_lock_open,
            labelRes = if (drawing.locked) R.string.unlock else R.string.lock,
        ) { actions.onChangeDrawing(drawing.copy(locked = !drawing.locked)) }
        BarButton(R.drawable.ic_delete, R.string.draw_delete, enabled = !drawing.locked) {
            actions.onDeleteDrawing(drawing.id)
        }
    }
}
