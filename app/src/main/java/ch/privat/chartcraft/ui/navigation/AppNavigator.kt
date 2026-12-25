package ch.privat.chartcraft.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack

/**
 * Jeder Tab hat einen eigenen Verlauf ([stacks]), der beim Wechsel erhalten bleibt.
 * Das erste Element eines Verlaufs ist immer [AppTab.root].
 */
class AppNavigator(currentTab: MutableState<AppTab>, val stacks: Map<AppTab, MutableList<NavKey>>) {

    var currentTab: AppTab by currentTab
        private set

    /** Der Start-Tab liegt immer zuunterst, damit «Zurück» zuerst dorthin führt. */
    val visibleTabs: List<AppTab>
        get() = if (currentTab == AppTab.START) listOf(AppTab.START) else listOf(AppTab.START, currentTab)

    /** Ob der letzte Wechsel zu einem anderen Tab führte. Bestimmt nur den Übergang. */
    var hasSwitchedTab = false
        private set

    /** Ob «Zurück» zum Start-Tab führt statt zur vorherigen Seite. */
    val leavesTabOnBack: Boolean get() = stacks.getValue(currentTab).size == 1

    /** Wechselt den Tab. Ein Tipp auf den aktiven Tab führt zu dessen erstem Screen. */
    fun selectTab(tab: AppTab) {
        if (tab == currentTab) {
            openRoot(tab)
        } else {
            hasSwitchedTab = true
            currentTab = tab
        }
    }

    /** Der gerade sichtbare Screen. */
    val currentRoute: NavKey get() = stacks.getValue(currentTab).last()

    /** Wechselt zum ersten Screen eines Tabs, auch wenn dort noch etwas anderes offen ist. */
    fun openRoot(tab: AppTab) {
        hasSwitchedTab = tab != currentTab
        val stack = stacks.getValue(tab)
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
        currentTab = tab
    }

    /** Öffnet einen Screen im aktiven Tab. Ein Doppeltipp öffnet ihn nur einmal. */
    fun open(route: NavKey) {
        val stack = stacks.getValue(currentTab)
        if (stack.last() == route) return
        hasSwitchedTab = false
        stack.add(route)
    }

    /** Blättert im aktiven Tab weiter. «Zurück» führt danach nicht durch alle gelesenen Kapitel. */
    fun replace(route: NavKey) {
        val stack = stacks.getValue(currentTab)
        hasSwitchedTab = false
        stack[stack.lastIndex] = route
    }

    fun goBack() {
        val stack = stacks.getValue(currentTab)
        hasSwitchedTab = leavesTabOnBack
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
        } else {
            currentTab = AppTab.START
        }
    }
}

/** Tab und Verlauf überstehen Rotation und das Beenden der App durch Android. */
@Composable
fun rememberAppNavigator(): AppNavigator {
    val currentTab = rememberSaveable { mutableStateOf(AppTab.START) }
    val stacks = AppTab.entries.associateWith { rememberNavBackStack(it.root) }
    return remember { AppNavigator(currentTab, stacks) }
}
