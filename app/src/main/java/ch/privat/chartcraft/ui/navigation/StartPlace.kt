package ch.privat.chartcraft.ui.navigation

import androidx.navigation3.runtime.NavKey
import ch.privat.chartcraft.data.user.SavedPlace
import ch.privat.chartcraft.data.user.StartWith

private const val CHAPTER = "chapter:"
private const val EXERCISES = "exercises"
private const val REFERENCE = "reference"
private const val ACCOUNT = "account"

/** Wo die App öffnet: ein Bereich und darin höchstens eine geöffnete Seite. */
data class StartPlace(val tab: AppTab, val page: NavKey? = null)

/** Name zum Speichern. null bei Seiten, zu denen man beim nächsten Start nicht zurückwill, etwa Einstellungen. */
private fun NavKey.savedName(): String? = when (this) {
    is ChapterRoute -> CHAPTER + cardId
    SimulatorRoute -> EXERCISES
    ReferenceRoute -> REFERENCE
    AccountRoute -> ACCOUNT
    else -> null
}

private fun pageOf(name: String?, tab: AppTab): NavKey? = when {
    name == null -> null
    name.startsWith(CHAPTER) -> ChapterRoute(name.removePrefix(CHAPTER), tab)
    name == EXERCISES -> SimulatorRoute
    name == REFERENCE -> ReferenceRoute
    name == ACCOUNT -> AccountRoute
    else -> null
}

/** Der jetzige Ort. Liegt zuoberst eine Seite, die sich nicht merken lässt, gilt jene darunter. */
internal fun AppNavigator.savedPlace(): SavedPlace =
    SavedPlace(currentTab.name, stacks.getValue(currentTab).asReversed().firstNotNullOfOrNull { it.savedName() })

internal fun startPlace(startWith: StartWith, last: SavedPlace?): StartPlace = when (startWith) {
    StartWith.OVERVIEW -> StartPlace(AppTab.OVERVIEW)
    StartWith.CHART -> StartPlace(AppTab.CHART)
    StartWith.LAST_PLACE -> {
        // Einen Bereich, den es nach einem Update nicht mehr gibt, ersetzt der Chart.
        val tab = AppTab.entries.find { it.name == last?.tab }
        if (tab == null) StartPlace(AppTab.START) else StartPlace(tab, pageOf(last?.page, tab))
    }
}
