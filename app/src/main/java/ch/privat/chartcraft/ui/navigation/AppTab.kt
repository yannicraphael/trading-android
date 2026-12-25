package ch.privat.chartcraft.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import ch.privat.chartcraft.R
import ch.privat.chartcraft.data.content.Book
import ch.privat.chartcraft.data.user.TradeGroup
import ch.privat.chartcraft.feature.settings.SettingsPage
import kotlinx.serialization.Serializable

@Serializable
data object ContentsRoute : NavKey

/** [tab] unterscheidet dasselbe Kapitel, wenn es in zwei Tabs gleichzeitig offen ist. */
@Serializable
data class ChapterRoute(val cardId: String, val tab: AppTab = AppTab.KNOWLEDGE) : NavKey

/** Seite [page] eines eigenen PDFs, wie sie im Buch gedruckt ist. null öffnet die zuletzt gelesene. */
@Serializable
data class PdfRoute(val book: Book, val page: Int?, val tab: AppTab) : NavKey

@Serializable
data object ReferenceRoute : NavKey

@Serializable
data object SimulatorRoute : NavKey

@Serializable
data object ChartRoute : NavKey

@Serializable
data object OverviewRoute : NavKey

/** Ein Konto mit Positionen, Aufträgen, Auswertung und Verlauf. */
@Serializable
data object AccountRoute : NavKey

/** Bilanz des laufenden Replays. */
@Serializable
data object ReplayReviewRoute : NavKey

/** Alle Trades mit demselben Fehler oder Setup oder aus einem Replay. */
@Serializable
data class TradesRoute(val group: TradeGroup, val tab: AppTab) : NavKey

/** Ein Trade mit seinem Eintrag im Journal. */
@Serializable
data class JournalRoute(val positionId: String, val tab: AppTab) : NavKey

/** Ohne [page] das Menü, sonst eine der Seiten darunter. */
@Serializable
data class SettingsRoute(val tab: AppTab, val page: SettingsPage? = null) : NavKey

/** Die drei Tabs in der Reihenfolge der unteren Leiste. */
enum class AppTab(val root: NavKey, @StringRes val labelRes: Int, @DrawableRes val iconRes: Int) {
    CHART(ChartRoute, R.string.tab_chart, R.drawable.ic_tab_simulator),
    OVERVIEW(OverviewRoute, R.string.tab_overview, R.drawable.ic_tab_overview),
    KNOWLEDGE(ContentsRoute, R.string.tab_knowledge, R.drawable.ic_tab_book),
    ;

    companion object {
        /** Über diesen Tab verlässt die Zurück-Taste die App. */
        val START = CHART
    }
}
