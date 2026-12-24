package ch.privat.chartcraft.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import ch.privat.chartcraft.R
import kotlinx.serialization.Serializable

@Serializable
data object TheoryRoute : NavKey

/** [tab] unterscheidet dieselbe Karte, wenn sie in zwei Tabs gleichzeitig offen ist. */
@Serializable
data class TheoryCardRoute(val cardId: String, val tab: AppTab = AppTab.THEORY) : NavKey

@Serializable
data object QuizRoute : NavKey

@Serializable
data object SimulatorRoute : NavKey

@Serializable
data object ProgressRoute : NavKey

/** Die vier Tabs in der Reihenfolge der unteren Leiste. */
enum class AppTab(val root: NavKey, @StringRes val labelRes: Int, @DrawableRes val iconRes: Int) {
    THEORY(TheoryRoute, R.string.tab_theory, R.drawable.ic_tab_theory),
    QUIZ(QuizRoute, R.string.tab_quiz, R.drawable.ic_tab_quiz),
    SIMULATOR(SimulatorRoute, R.string.tab_simulator, R.drawable.ic_tab_simulator),
    PROGRESS(ProgressRoute, R.string.tab_progress, R.drawable.ic_tab_progress),
    ;

    companion object {
        /** Über diesen Tab verlässt die Zurück-Taste die App. */
        val START = THEORY
    }
}
