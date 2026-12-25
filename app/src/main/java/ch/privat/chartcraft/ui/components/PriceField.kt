package ch.privat.chartcraft.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import ch.privat.chartcraft.R
import ch.privat.chartcraft.ui.theme.ChartCraftTheme
import ch.privat.chartcraft.ui.theme.Sizes
import ch.privat.chartcraft.ui.theme.Spacing

/**
 * Kurseingabe mit Schrittknöpfen. [onStep] erhält -1 oder +1.
 * Gelesen wird der Text mit `NumberFormat.parsePrice`, Punkt und Komma sind erlaubt.
 */
@Composable
fun PriceField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onStep: (Int) -> Unit,
    error: String?,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Next,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            textStyle = ChartCraftTheme.numbers.medium,
            label = { Text(label) },
            supportingText = error?.let { { Text(it) } },
            isError = error != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
            singleLine = true,
        )
        StepButton(R.drawable.ic_minus, stringResource(R.string.price_step_down, label)) { onStep(-1) }
        StepButton(R.drawable.ic_plus, stringResource(R.string.price_step_up, label)) { onStep(1) }
    }
}

@Composable
private fun StepButton(iconRes: Int, description: String, onClick: () -> Unit) {
    // Das Feld hat oben Platz für die Beschriftung, darum rücken die Knöpfe auf seine Mitte.
    FilledTonalIconButton(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .padding(top = Spacing.m)
            .size(Sizes.touchTarget),
    ) {
        Icon(painterResource(iconRes), contentDescription = description)
    }
}
