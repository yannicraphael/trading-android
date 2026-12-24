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
data class ChapterRoute(val cardId: String, val tab: AppTab = AppTab.BOOK) : NavKey

@Serializable
data object ReferenceRoute : NavKey

@Serializable
data object SimulatorRoute : NavKey

@Serializable
data object DemoRoute : NavKey

@Serializable
data class SettingsRoute(val tab: AppTab) : NavKey

/** Die drei Tabs in der Reihenfolge der unteren Leiste. */
enum class AppTab(val root: NavKey, @StringRes val labelRes: Int, @DrawableRes val iconRes: Int) {
    BOOK(ContentsRoute, R.string.tab_book, R.drawable.ic_tab_book),
    SIMULATOR(SimulatorRoute, R.string.tab_simulator, R.drawable.ic_tab_simulator),
    DEMO(DemoRoute, R.string.tab_demo, R.drawable.ic_tab_demo),
    ;

    companion object {
        /** Über diesen Tab verlässt die Zurück-Taste die App. */
        val START = BOOK
    }
}
