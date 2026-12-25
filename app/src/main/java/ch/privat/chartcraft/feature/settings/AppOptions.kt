package ch.privat.chartcraft.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.user.Appearance
import ch.privat.chartcraft.data.user.StartWith
import ch.privat.chartcraft.ui.components.SectionTitle
import ch.privat.chartcraft.ui.components.SwitchRow
import ch.privat.chartcraft.ui.components.TextTabs
import ch.privat.chartcraft.ui.theme.Spacing

@get:StringRes
private val Appearance.labelRes: Int
    get() = when (this) {
        Appearance.DEVICE -> R.string.appearance_device
        Appearance.LIGHT -> R.string.appearance_light
        Appearance.DARK -> R.string.appearance_dark
    }

@get:StringRes
private val StartWith.labelRes: Int
    get() = when (this) {
        StartWith.LAST_PLACE -> R.string.start_last
        StartWith.OVERVIEW -> R.string.tab_overview
        StartWith.CHART -> R.string.tab_chart
    }

/** Was für die ganze App gilt. */
@Composable
internal fun AppOptions(
    appearance: Appearance,
    startWith: StartWith,
    vibrates: Boolean,
    onAppearance: (Appearance) -> Unit,
    onStartWith: (StartWith) -> Unit,
    onVibrates: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
        Option(R.string.appearance, Appearance.entries, appearance, onAppearance) { stringResource(it.labelRes) }
        Option(R.string.start_with, StartWith.entries, startWith, onStartWith) { stringResource(it.labelRes) }
        SwitchRow(stringResource(R.string.vibrates), vibrates, onVibrates)
    }
}

@Composable
private fun <T> Option(
    @StringRes titleRes: Int,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
    SectionTitle(stringResource(titleRes))
    TextTabs(options, selected, onSelect, label, equalWidth = true)
}
