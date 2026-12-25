package ch.privat.chartcraft.feature.simulator

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Indicator
import ch.privat.chartcraft.domain.IndicatorField
import ch.privat.chartcraft.domain.IndicatorSettings
import ch.privat.chartcraft.domain.LINE_WIDTHS
import ch.privat.chartcraft.domain.LineDash
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.domain.PriceSource
import ch.privat.chartcraft.domain.fields
import ch.privat.chartcraft.domain.hasLook
import ch.privat.chartcraft.domain.hasSource
import ch.privat.chartcraft.domain.rounded
import ch.privat.chartcraft.domain.stepped
import ch.privat.chartcraft.domain.value
import ch.privat.chartcraft.feature.trade.Caption
import ch.privat.chartcraft.feature.trade.Choice
import ch.privat.chartcraft.feature.trade.ColorChoice
import ch.privat.chartcraft.feature.trade.labelRes
import ch.privat.chartcraft.ui.chart.DEFAULT_WIDTH
import ch.privat.chartcraft.ui.chart.isDashed
import ch.privat.chartcraft.ui.chart.label
import ch.privat.chartcraft.ui.components.Note
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Spacing

/** So hoch, dass vom Chart darüber genug zu sehen bleibt. */
private val OptionsHeight = 400.dp
private val FieldWidth = 96.dp
private const val MAX_ROW_FONT_SCALE = 1.3f

@StringRes
private fun labelOf(indicator: Indicator, field: IndicatorField): Int = when (field) {
    IndicatorField.LENGTH -> R.string.field_length
    IndicatorField.FAST -> R.string.field_fast
    IndicatorField.SLOW -> R.string.field_slow
    IndicatorField.SIGNAL -> R.string.field_signal
    IndicatorField.SMOOTHING -> R.string.field_smoothing
    IndicatorField.DEVIATION -> R.string.field_deviation
    IndicatorField.START_STEP -> R.string.field_start_step
    IndicatorField.MAX_STEP -> R.string.field_max_step
    IndicatorField.UPPER_LEVEL -> if (indicator == Indicator.ADX) R.string.field_threshold else R.string.field_upper
    IndicatorField.LOWER_LEVEL -> R.string.field_lower
    IndicatorField.MULTIPLIER -> R.string.field_multiplier
    IndicatorField.RANGE_LENGTH -> R.string.field_range_length
    IndicatorField.ROWS -> R.string.field_rows
    IndicatorField.VALUE_AREA -> R.string.field_value_area
    IndicatorField.CLIMAX -> R.string.field_climax
    IndicatorField.RAISED -> R.string.field_raised
}

@get:StringRes
private val PriceSource.labelRes: Int
    get() = when (this) {
        PriceSource.CLOSE -> R.string.source_close
        PriceSource.OPEN -> R.string.source_open
        PriceSource.HIGH -> R.string.source_high
        PriceSource.LOW -> R.string.source_low
        PriceSource.MIDDLE -> R.string.source_middle
        PriceSource.TYPICAL -> R.string.source_typical
    }

/** Zahlen und Aussehen eines Indikators. Jede Änderung gilt sofort. */
@Composable
internal fun IndicatorOptions(
    indicator: Indicator,
    settings: IndicatorSettings,
    onChange: (IndicatorSettings) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    // Beim Zurücksetzen müssen auch die Texte in den Feldern neu beginnen.
    var resets by rememberSaveable { mutableIntStateOf(0) }
    Row(Modifier.padding(horizontal = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.indicator_back))
        }
        Text(indicator.label(settings), style = MaterialTheme.typography.titleMedium)
    }
    Column(
        modifier = Modifier
            .heightIn(max = OptionsHeight)
            .verticalScroll(rememberScrollState())
            .padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        indicator.fields.keys.forEach { field ->
            key(field, resets) {
                NumberField(field, stringResource(labelOf(indicator, field)), indicator.value(field, settings)) {
                    onChange(settings.with(indicator, field, it))
                }
            }
        }
        if (indicator.hasSource) SourceChoice(settings.source) { onChange(settings.copy(source = it)) }
        if (indicator.hasLook) {
            ColorChoice(settings.color) { onChange(settings.copy(color = it)) }
            val width = settings.width ?: DEFAULT_WIDTH
            Choice(R.string.style_width, LINE_WIDTHS, width, { onChange(settings.copy(width = it)) }) { "$it" }
        } else {
            Note(stringResource(R.string.vector_colors))
        }
        if (indicator.hasLook && indicator != Indicator.PARABOLIC_SAR) {
            val dash = settings.dash ?: if (indicator.isDashed) LineDash.DASHED else LineDash.SOLID
            Choice(R.string.style_dash, LineDash.entries, dash, { onChange(settings.copy(dash = it)) }) {
                stringResource(it.labelRes)
            }
        }
        TextButton(
            onClick = {
                onChange(IndicatorSettings())
                resets++
            },
            enabled = settings != IndicatorSettings(),
        ) { Text(stringResource(R.string.style_factory)) }
    }
}

/** Zahl zum Tippen, mit Knöpfen für kleine Schritte. Ein Wert ausserhalb der Grenzen gilt nicht. */
@Composable
private fun NumberField(field: IndicatorField, label: String, value: Double, onChange: (Double) -> Unit) {
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(NumberFormat.plain(value)))
    }
    var isFocused by remember { mutableStateOf(false) }
    // Beim Antippen ist die alte Zahl markiert, damit das Tippen sie ersetzt.
    LaunchedEffect(isFocused) {
        if (isFocused) input = input.copy(selection = TextRange(0, input.text.length))
    }
    val isValid = NumberFormat.parseNumber(input.text)?.let { it in field.min..field.max } == true
    val step = { direction: Int ->
        val next = field.stepped(value, direction)
        input = TextFieldValue(NumberFormat.plain(next))
        onChange(next)
    }
    val fontScale = LocalDensity.current.fontScale
    // Bei sehr grosser Schrift hätten Beschriftung und Zahl nebeneinander keinen Platz.
    val isStacked = fontScale > MAX_ROW_FONT_SCALE
    Column {
        if (isStacked) Text(label, style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!isStacked) Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            IconButton(onClick = { step(-1) }, enabled = value > field.min) {
                Icon(painterResource(R.drawable.ic_minus), stringResource(R.string.field_less, label))
            }
            OutlinedTextField(
                value = input,
                onValueChange = { typed ->
                    input = typed
                    val number = NumberFormat.parseNumber(typed.text)
                    if (number != null && number in field.min..field.max) onChange(field.rounded(number))
                },
                modifier = Modifier
                    .width(FieldWidth * fontScale.coerceAtLeast(1f))
                    .onFocusChanged { isFocused = it.isFocused }
                    .semantics { contentDescription = label },
                textStyle = ChartCraftTheme.numbers.medium.copy(textAlign = TextAlign.Center),
                isError = !isValid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )
            IconButton(onClick = { step(1) }, enabled = value < field.max) {
                Icon(painterResource(R.drawable.ic_plus), stringResource(R.string.field_more, label))
            }
        }
        if (!isValid) {
            Text(
                text = stringResource(R.string.field_range, NumberFormat.plain(field.min), NumberFormat.plain(field.max)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun SourceChoice(selected: PriceSource, onSelect: (PriceSource) -> Unit) = Column {
    Caption(R.string.indicator_source)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        PriceSource.entries.forEach { source ->
            FilterChip(
                selected = source == selected,
                onClick = { onSelect(source) },
                label = { Text(stringResource(source.labelRes)) },
                leadingIcon = {
                    if (source == selected) Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                },
            )
        }
    }
}
