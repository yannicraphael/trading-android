package ch.privat.chartcraft.ui.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavKey
import ch.privat.chartcraft.data.user.SavedPlace
import ch.privat.chartcraft.data.user.StartWith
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
        navigator.selectTab(AppTab.OVERVIEW)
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
        navigator.selectTab(AppTab.OVERVIEW)
        navigator.stacks.getValue(AppTab.OVERVIEW).add(Detail)
        navigator.selectTab(AppTab.OVERVIEW)
        assertEquals(listOf<NavKey>(OverviewRoute), navigator.stacks.getValue(AppTab.OVERVIEW))
        assertEquals(AppTab.OVERVIEW, navigator.currentTab)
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
        navigator.goBack()
        assertFalse(navigator.hasSwitchedTab)
        navigator.goBack()
        assertTrue(navigator.hasSwitchedTab)
    }

    @Test
    fun appOeffnetDortWoManAufgehoertHat() {
        navigator.openIn(AppTab.KNOWLEDGE, ChapterRoute("double-top"))
        assertTrue(navigator.hasSwitchedTab)
        val start = startPlace(StartWith.LAST_PLACE, navigator.savedPlace())
        assertEquals(StartPlace(AppTab.KNOWLEDGE, ChapterRoute("double-top")), start)
        navigator.open(SettingsRoute(AppTab.KNOWLEDGE))
        assertEquals("Einstellungen zählen nicht", start, startPlace(StartWith.LAST_PLACE, navigator.savedPlace()))
        navigator.openIn(AppTab.OVERVIEW, AccountRoute)
        assertEquals(StartPlace(AppTab.OVERVIEW, AccountRoute), startPlace(StartWith.LAST_PLACE, navigator.savedPlace()))
    }

    @Test
    fun einstellungGehtDemLetztenOrtVor() {
        val last = SavedPlace(AppTab.KNOWLEDGE.name, "exercises")
        assertEquals(StartPlace(AppTab.KNOWLEDGE, SimulatorRoute), startPlace(StartWith.LAST_PLACE, last))
        assertEquals(StartPlace(AppTab.OVERVIEW), startPlace(StartWith.OVERVIEW, last))
        assertEquals(StartPlace(AppTab.CHART), startPlace(StartWith.CHART, last))
    }

    @Test
    fun unbekannterOrtFuehrtZumChart() {
        assertEquals(StartPlace(AppTab.CHART), startPlace(StartWith.LAST_PLACE, null))
        assertEquals(StartPlace(AppTab.CHART), startPlace(StartWith.LAST_PLACE, SavedPlace("ACCOUNT", null)))
        assertEquals(StartPlace(AppTab.OVERVIEW), startPlace(StartWith.LAST_PLACE, SavedPlace("OVERVIEW", "neu")))
    }
}
