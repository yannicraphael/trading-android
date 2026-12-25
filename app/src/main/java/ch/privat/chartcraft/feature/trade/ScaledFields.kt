package ch.privat.chartcraft.feature.trade

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.Direction
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.OrderType
import ch.privat.chartcraft.domain.isTriggerValid
import ch.privat.chartcraft.ui.components.MoneyChange
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.components.NumberText
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

private val LegHeight = 30.dp
private val LegNameWidth = 66.dp
private val CountWidth = 26.dp
private val BarWidth = 4.dp
private val BarGap = 2.dp
private val ShapeIconSize = Modifier.size(width = 22.dp, height = 16.dp)

private const val SHAPE_BARS = 4

private val ScaledShape.labelRes: Int
    get() = when (this) {
        ScaledShape.FLAT -> R.string.scaled_flat
        ScaledShape.GROWING -> R.string.scaled_growing
        ScaledShape.SHRINKING -> R.string.scaled_shrinking
    }

private val CheckSize = 14.dp
private const val DISABLED_ALPHA = 0.5f

/** Wo die Aufträge liegen und wie gross sie sind. */
@Composable
internal fun ScaledFields(
    direction: Direction,
    scaled: ScaledOrder,
    check: TicketCheck,
    price: Double,
    onChange: (ScaledOrder) -> Unit,
) {
    Column {
        Caption(stringResource(R.string.scaled_prices))
        Segments(
            options = listOf(false, true),
            selected = scaled.usesLevels,
            onSelect = { onChange(scaled.copy(usesLevels = it)) },
            label = { stringResource(if (it) R.string.scaled_levels else R.string.scaled_even) },
            isEnabled = { !it || scaled.levels.isNotEmpty() },
        )
    }
    if (scaled.usesLevels) {
        Levels(direction, scaled, price, onChange)
    } else {
        if (scaled.levels.isEmpty()) Note(stringResource(R.string.scaled_no_levels))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            val each = Modifier.weight(1f)
            MarkField(R.string.scaled_from, scaled.from, { onChange(scaled.copy(from = it)) }, check.entryError, each)
            MarkField(R.string.scaled_to, scaled.to, { onChange(scaled.copy(to = it)) }, check.entryError, each)
        }
        Count(scaled.count) { onChange(scaled.copy(count = it)) }
    }
    check.entryError?.let { FieldError(it) }
    Column {
        Caption(stringResource(R.string.scaled_shape))
        Segments(
            options = ScaledShape.entries,
            selected = scaled.shape,
            onSelect = { onChange(scaled.copy(shape = it)) },
            label = { stringResource(it.labelRes) },
            icon = { shape, color -> ShapeIcon(shape, color) },
        )
    }
    if (check.legs.isNotEmpty()) Legs(check.legs)
}

/** Niveaus, die der Kurs schon hinter sich hat, lassen sich nicht wählen. */
@Composable
private fun Levels(direction: Direction, scaled: ScaledOrder, price: Double, onChange: (ScaledOrder) -> Unit) {
    val passed = scaled.levels.filter { !isTriggerValid(OrderType.LIMIT, direction, it.price, price) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        scaled.levels.forEach { level ->
            LevelChip(
                text = NumberFormat.fibLevel(level.ratio),
                isChosen = level.isChosen,
                enabled = level.isChosen || level !in passed,
                onToggle = {
                    onChange(scaled.copy(levels = scaled.levels.map { if (it == level) it.copy(isChosen = !it.isChosen) else it }))
                },
            )
        }
    }
    if (passed.isNotEmpty()) {
        val names = passed.joinToString(", ") { NumberFormat.fibLevel(it.ratio) }
        val text = if (direction == Direction.LONG) R.plurals.scaled_passed_long else R.plurals.scaled_passed_short
        Note(pluralStringResource(text, passed.size, names))
    }
}

/** Schmaler als ein üblicher Chip, damit die gängigen Niveaus nebeneinander Platz haben. */
@Composable
private fun LevelChip(text: String, isChosen: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    val color = if (isChosen) colors.onSecondaryContainer else colors.onSurfaceVariant
    Box(
        modifier = Modifier
            .toggleable(isChosen, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .heightIn(min = Sizes.touchTarget),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .then(if (isChosen) Modifier.background(colors.secondaryContainer, shape) else Modifier)
                .border(1.dp, if (isChosen) colors.secondaryContainer else colors.outline, shape)
                .padding(horizontal = Spacing.s, vertical = Spacing.s),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isChosen) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(CheckSize), color)
            }
            NumberText(text, style = ChartCraftTheme.numbers.compact, color = color)
        }
    }
}

@Composable
private fun Count(count: Int, onChange: (Int) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(
        text = stringResource(R.string.scaled_count),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.weight(1f),
    )
    Row(
        modifier = Modifier.background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onChange(count - 1) }, enabled = count > SCALED_COUNTS.first) {
            Icon(painterResource(R.drawable.ic_minus), stringResource(R.string.scaled_fewer))
        }
        Box(Modifier.width(CountWidth), contentAlignment = Alignment.Center) {
            NumberText("$count", style = ChartCraftTheme.numbers.medium)
        }
        IconButton(onClick = { onChange(count + 1) }, enabled = count < SCALED_COUNTS.last) {
            Icon(painterResource(R.drawable.ic_plus), stringResource(R.string.scaled_more))
        }
    }
}

@Composable
private fun ShapeIcon(shape: ScaledShape, color: Color) = Canvas(Modifier.padding(end = Spacing.xs).then(ShapeIconSize)) {
    repeat(SHAPE_BARS) { index ->
        val share = if (shape == ScaledShape.FLAT) 0.6f else shape.weight(index, SHAPE_BARS).toFloat() / SHAPE_BARS
        val height = size.height * share
        drawRoundRect(
            color = color,
            topLeft = Offset(index * (BarWidth + BarGap).toPx(), size.height - height),
            size = Size(BarWidth.toPx(), height),
            cornerRadius = CornerRadius(1.dp.toPx()),
        )
    }
}

/** Jeder Auftrag mit Kurs und Grösse. Die Fläche dahinter zeigt die Grösse im Vergleich zum grössten. */
@Composable
private fun Legs(legs: List<ScaledLeg>) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    val largest = legs.maxOf { it.quantity }
    val area = MaterialTheme.colorScheme.secondaryContainer
    legs.forEachIndexed { index, leg ->
        val share = if (largest > 0) (leg.quantity / largest).toFloat() else 0f
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .drawBehind { drawRoundRect(area, size = size.copy(width = size.width * share), cornerRadius = CornerRadius(6.dp.toPx())) }
                .heightIn(min = LegHeight)
                .padding(horizontal = Spacing.s)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NumberText(
                text = leg.ratio?.let(NumberFormat::fibLevel) ?: "${index + 1}",
                modifier = Modifier.width(LegNameWidth),
                style = ChartCraftTheme.numbers.compact,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            NumberText(NumberFormat.price(leg.price), Modifier.weight(1f), ChartCraftTheme.numbers.compact)
            Compact(NumberFormat.bitcoin(leg.quantity.takeIf { it > 0 }))
        }
    }
}

/** Was alle Aufträge zusammen ergeben, wenn der Kurs jeden erreicht. */
@Composable
internal fun ScaledSummary(check: TicketCheck, currency: Currency) {
    val style = ChartCraftTheme.numbers.compact
    ValueGrid(
        { Value(R.string.scaled_average) { Compact(NumberFormat.price(check.entry)) } },
        {
            Value(if (check.hasStop) R.string.stake_loss else R.string.order_loss_max) {
                MoneyChange(check.loss, currency, style = style)
            }
        },
        { Value(R.string.scaled_gain) { MoneyChange(check.gain, currency, style = style) } },
        { Value(R.string.order_quantity) { Compact(NumberFormat.bitcoin(check.quantity.takeIf { it > 0 })) } },
        { Value(R.string.order_margin) { Compact(NumberFormat.money(check.margin.takeIf { it > 0 }, currency)) } },
        { Value(R.string.order_fee) { Compact(NumberFormat.money(check.fee.takeIf { it > 0 }, currency)) } },
    )
}
