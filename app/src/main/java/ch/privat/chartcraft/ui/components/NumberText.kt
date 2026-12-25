package ch.privat.chartcraft.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Currency
import ch.privat.chartcraft.domain.NumberFormat
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Spacing

private val SmallestNumberSize = 12.dp

/**
 * Jeder Kurs-, Risiko- und Prozentwert läuft hier durch: gleich breite Ziffern, immer eine Zeile.
 * Reicht der Platz nicht, schrumpft die Schrift bis 12 dp, auch bei stark vergrösserter Systemschrift.
 * Passt der Wert selbst dann nicht, zeigen Punkte an, dass etwas fehlt.
 */
@Composable
fun NumberText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = ChartCraftTheme.numbers.medium,
    color: Color = LocalContentColor.current,
    contentDescription: String? = null,
) {
    val spoken = contentDescription ?: spokenNumber(text)
    val smallest = with(LocalDensity.current) { SmallestNumberSize.toSp() }
    // Mit Punkten am Ende gälte jede Grösse als passend und die Schrift bliebe gross. Sie kommen darum erst zuletzt.
    var isTooWide by remember(text, style) { mutableStateOf(false) }
    val size = if (isTooWide) minOf(style.fontSize.value, smallest.value).sp else style.fontSize
    BasicText(
        text = text,
        modifier = modifier.semantics { this.contentDescription = spoken },
        style = style.copy(color = color, fontSize = size),
        maxLines = 1,
        softWrap = false,
        overflow = if (isTooWide) TextOverflow.Ellipsis else TextOverflow.Clip,
        onTextLayout = { if (it.hasVisualOverflow) isTooWide = true },
        autoSize = if (!isTooWide && style.fontSize.value > smallest.value) {
            TextAutoSize.StepBased(minFontSize = smallest, maxFontSize = style.fontSize, stepSize = 1.sp)
        } else {
            null
        },
    )
}

/** Farbe und Vorzeichen gehören immer zusammen. Ein auf null gerundeter Wert bleibt neutral. */
@Composable
fun SignedValue(
    value: Double?,
    format: (Double?) -> String,
    modifier: Modifier = Modifier,
    style: TextStyle = ChartCraftTheme.numbers.medium,
) {
    val text = format(value)
    NumberText(text = text, modifier = modifier, style = style, color = signColor(text))
}

/** Farbe zum Vorzeichen, mit dem [text] beginnt. Ohne Vorzeichen gilt [neutral]. */
@Composable
internal fun signColor(text: String, neutral: Color = LocalContentColor.current): Color = when (text.first()) {
    NumberFormat.PLUS -> ChartCraftTheme.trading.bullish
    NumberFormat.MINUS -> ChartCraftTheme.trading.bearish
    else -> neutral
}

/** Gewinn oder Verlust in der Währung des Kontos. */
@Composable
fun MoneyChange(
    value: Double?,
    currency: Currency,
    modifier: Modifier = Modifier,
    style: TextStyle = ChartCraftTheme.numbers.medium,
) = SignedValue(value, { NumberFormat.signedMoney(it, currency) }, modifier, style)

/** Schnitt mehrerer Trades in R. */
@Composable
fun RiskAverage(value: Double?, modifier: Modifier = Modifier, style: TextStyle = ChartCraftTheme.numbers.medium) =
    SignedValue(value, NumberFormat::averageInR, modifier, style)

/** Gewinn oder Verlust in R. */
@Composable
fun RiskChange(value: Double?, modifier: Modifier = Modifier, style: TextStyle = ChartCraftTheme.numbers.medium) =
    SignedValue(value, NumberFormat::resultInR, modifier, style)

/**
 * Beschriftung links, dahinter zurückhaltend [detail], Wert rechts. Fehlt der Platz, rückt der Wert auf eine eigene
 * Zeile.
 */
@Composable
fun LabeledValue(
    label: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    color: Color = Color.Unspecified,
    value: @Composable () -> Unit,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = buildAnnotatedString {
                append(label)
                if (detail != null) {
                    withStyle(SpanStyle(MaterialTheme.colorScheme.onSurfaceVariant)) { append(" $detail") }
                }
            },
            color = color,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(end = Spacing.s),
        )
        value()
    }
}

/** Die Vorlesefunktion übergeht «−» und «–» oft, darum stehen sie hier als Wort. */
@Composable
internal fun spokenNumber(text: String): String = when {
    text == NumberFormat.MISSING -> stringResource(R.string.number_missing)
    text.startsWith(NumberFormat.MINUS) -> stringResource(R.string.number_minus, text.drop(1))
    text.startsWith(NumberFormat.PLUS) -> stringResource(R.string.number_plus, text.drop(1))
    else -> text
}
