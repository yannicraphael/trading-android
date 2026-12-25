package ch.privat.chartcraft.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import ch.privat.chartcraft.R
import kotlinx.serialization.Serializable

@Serializable
data object ContentsRoute : NavKey

/** [tab] unterscheidet dasselbe Kapitel, wenn es in zwei Tabs gleichzeitig offen ist. */
@Serializable
data class ChapterRoute(val cardId: String, val tab: AppTab = AppTab.KNOWLEDGE) : NavKey

@Serializable
data object ReferenceRoute : NavKey

@Serializable
data object SimulatorRoute : NavKey

@Serializable
data object ChartRoute : NavKey

@Serializable
data object AccountRoute : NavKey

@Serializable
data class SettingsRoute(val tab: AppTab) : NavKey

/** Die drei Tabs in der Reihenfolge der unteren Leiste. */
enum class AppTab(val root: NavKey, @StringRes val labelRes: Int, @DrawableRes val iconRes: Int) {
    CHART(ChartRoute, R.string.tab_chart, R.drawable.ic_tab_simulator),
    ACCOUNT(AccountRoute, R.string.tab_account, R.drawable.ic_tab_account),
    KNOWLEDGE(ContentsRoute, R.string.tab_knowledge, R.drawable.ic_tab_book),
    ;

    companion object {
        /** Über diesen Tab verlässt die Zurück-Taste die App. */
        val START = CHART
    }
}
