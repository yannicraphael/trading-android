package ch.privat.chartcraft.ui.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNavigatorTest {
    private data object Detail : NavKey

    private val navigator = AppNavigator(
        currentTab = mutableStateOf(AppTab.START),
        stacks = AppTab.entries.associateWith { mutableListOf(it.root) },
    )

    @Test
    fun appStartetMitDemChart() {
        assertEquals(AppTab.CHART, navigator.currentTab)
        assertEquals(listOf(AppTab.CHART), navigator.visibleTabs)
    }

    @Test
    fun zurueckFuehrtVonJedemTabZumChart() {
        AppTab.entries.filter { it != AppTab.CHART }.forEach { tab ->
            navigator.selectTab(tab)
            assertEquals(listOf(AppTab.CHART, tab), navigator.visibleTabs)
            navigator.goBack()
            assertEquals(AppTab.CHART, navigator.currentTab)
        }
    }

    @Test
    fun verlaufBleibtBeimTabWechselErhalten() {
        navigator.stacks.getValue(AppTab.CHART).add(Detail)
        navigator.selectTab(AppTab.ACCOUNT)
        navigator.selectTab(AppTab.CHART)
        assertEquals(listOf(ChartRoute, Detail), navigator.stacks.getValue(AppTab.CHART))
        navigator.goBack()
        assertEquals(listOf<NavKey>(ChartRoute), navigator.stacks.getValue(AppTab.CHART))
        assertEquals(AppTab.CHART, navigator.currentTab)
    }

    @Test
    fun doppeltippOeffnetEineKarteNurEinmal() {
        val card = ChapterRoute("double-top")
        navigator.open(card)
        navigator.open(card)
        assertEquals(listOf(ChartRoute, card), navigator.stacks.getValue(AppTab.CHART))
        navigator.goBack()
        assertEquals(listOf<NavKey>(ChartRoute), navigator.stacks.getValue(AppTab.CHART))
    }

    @Test
    fun tippAufAktivenTabFuehrtZumErstenScreen() {
        navigator.selectTab(AppTab.ACCOUNT)
        navigator.stacks.getValue(AppTab.ACCOUNT).add(Detail)
        navigator.selectTab(AppTab.ACCOUNT)
        assertEquals(listOf<NavKey>(AccountRoute), navigator.stacks.getValue(AppTab.ACCOUNT))
        assertEquals(AppTab.ACCOUNT, navigator.currentTab)
    }

    @Test
    fun weiterblaetternFuehrtzurueckZumErstenScreen() {
        navigator.open(ChapterRoute("double-top"))
        navigator.replace(ChapterRoute("double-bottom"))
        assertEquals(listOf(ChartRoute, ChapterRoute("double-bottom")), navigator.stacks.getValue(AppTab.CHART))
        navigator.goBack()
        assertEquals(listOf<NavKey>(ChartRoute), navigator.stacks.getValue(AppTab.CHART))
    }

    @Test
    fun nurDerWechselZuEinemAnderenTabGiltAlsTabWechsel() {
        navigator.selectTab(AppTab.KNOWLEDGE)
        assertTrue(navigator.hasSwitchedTab)
        navigator.open(ChapterRoute("double-top"))
        assertFalse(navigator.hasSwitchedTab)
        assertFalse(navigator.leavesTabOnBack)
        navigator.goBack()
        assertFalse(navigator.hasSwitchedTab)
        assertTrue(navigator.leavesTabOnBack)
        navigator.goBack()
        assertTrue(navigator.hasSwitchedTab)
    }
}
