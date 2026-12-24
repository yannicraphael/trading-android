package ch.privat.chartcraft.ui.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Test

class AppNavigatorTest {
    private data object Detail : NavKey

    private val navigator = AppNavigator(
        currentTab = mutableStateOf(AppTab.START),
        stacks = AppTab.entries.associateWith { mutableListOf(it.root) },
    )

    @Test
    fun appStartetMitTheorie() {
        assertEquals(AppTab.THEORY, navigator.currentTab)
        assertEquals(listOf(AppTab.THEORY), navigator.visibleTabs)
    }

    @Test
    fun zurueckFuehrtVonJedemTabZuTheorie() {
        AppTab.entries.filter { it != AppTab.THEORY }.forEach { tab ->
            navigator.selectTab(tab)
            assertEquals(listOf(AppTab.THEORY, tab), navigator.visibleTabs)
            navigator.goBack()
            assertEquals(AppTab.THEORY, navigator.currentTab)
        }
    }

    @Test
    fun verlaufBleibtBeimTabWechselErhalten() {
        navigator.stacks.getValue(AppTab.THEORY).add(Detail)
        navigator.selectTab(AppTab.QUIZ)
        navigator.selectTab(AppTab.THEORY)
        assertEquals(listOf(TheoryRoute, Detail), navigator.stacks.getValue(AppTab.THEORY))
        navigator.goBack()
        assertEquals(listOf<NavKey>(TheoryRoute), navigator.stacks.getValue(AppTab.THEORY))
        assertEquals(AppTab.THEORY, navigator.currentTab)
    }

    @Test
    fun doppeltippOeffnetEineKarteNurEinmal() {
        val card = TheoryCardRoute("double-top")
        navigator.open(card)
        navigator.open(card)
        assertEquals(listOf(TheoryRoute, card), navigator.stacks.getValue(AppTab.THEORY))
        navigator.goBack()
        assertEquals(listOf<NavKey>(TheoryRoute), navigator.stacks.getValue(AppTab.THEORY))
    }

    @Test
    fun tippAufAktivenTabFuehrtZumErstenScreen() {
        navigator.selectTab(AppTab.QUIZ)
        navigator.stacks.getValue(AppTab.QUIZ).add(Detail)
        navigator.selectTab(AppTab.QUIZ)
        assertEquals(listOf<NavKey>(QuizRoute), navigator.stacks.getValue(AppTab.QUIZ))
        assertEquals(AppTab.QUIZ, navigator.currentTab)
    }
}
