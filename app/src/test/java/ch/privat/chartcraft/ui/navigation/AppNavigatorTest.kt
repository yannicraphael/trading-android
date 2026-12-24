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
    fun appStartetMitDemBuch() {
        assertEquals(AppTab.BOOK, navigator.currentTab)
        assertEquals(listOf(AppTab.BOOK), navigator.visibleTabs)
    }

    @Test
    fun zurueckFuehrtVonJedemTabZumBuch() {
        AppTab.entries.filter { it != AppTab.BOOK }.forEach { tab ->
            navigator.selectTab(tab)
            assertEquals(listOf(AppTab.BOOK, tab), navigator.visibleTabs)
            navigator.goBack()
            assertEquals(AppTab.BOOK, navigator.currentTab)
        }
    }

    @Test
    fun verlaufBleibtBeimTabWechselErhalten() {
        navigator.stacks.getValue(AppTab.BOOK).add(Detail)
        navigator.selectTab(AppTab.DEMO)
        navigator.selectTab(AppTab.BOOK)
        assertEquals(listOf(ContentsRoute, Detail), navigator.stacks.getValue(AppTab.BOOK))
        navigator.goBack()
        assertEquals(listOf<NavKey>(ContentsRoute), navigator.stacks.getValue(AppTab.BOOK))
        assertEquals(AppTab.BOOK, navigator.currentTab)
    }

    @Test
    fun doppeltippOeffnetEineKarteNurEinmal() {
        val card = ChapterRoute("double-top")
        navigator.open(card)
        navigator.open(card)
        assertEquals(listOf(ContentsRoute, card), navigator.stacks.getValue(AppTab.BOOK))
        navigator.goBack()
        assertEquals(listOf<NavKey>(ContentsRoute), navigator.stacks.getValue(AppTab.BOOK))
    }

    @Test
    fun tippAufAktivenTabFuehrtZumErstenScreen() {
        navigator.selectTab(AppTab.DEMO)
        navigator.stacks.getValue(AppTab.DEMO).add(Detail)
        navigator.selectTab(AppTab.DEMO)
        assertEquals(listOf<NavKey>(DemoRoute), navigator.stacks.getValue(AppTab.DEMO))
        assertEquals(AppTab.DEMO, navigator.currentTab)
    }

    @Test
    fun weiterblaetternFuehrtZurueckZumInhaltsverzeichnis() {
        navigator.open(ChapterRoute("double-top"))
        navigator.replace(ChapterRoute("double-bottom"))
        assertEquals(listOf(ContentsRoute, ChapterRoute("double-bottom")), navigator.stacks.getValue(AppTab.BOOK))
        navigator.goBack()
        assertEquals(listOf<NavKey>(ContentsRoute), navigator.stacks.getValue(AppTab.BOOK))
    }
}
