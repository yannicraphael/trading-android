package ch.privat.chartcraft.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import ch.privat.chartcraft.feature.book.ChapterRoot
import ch.privat.chartcraft.feature.book.ContentsRoot
import ch.privat.chartcraft.feature.book.ReferenceRoot
import ch.privat.chartcraft.feature.demo.DemoRoot
import ch.privat.chartcraft.feature.settings.SettingsRoot
import ch.privat.chartcraft.feature.simulator.SimulatorRoot
import ch.privat.chartcraft.feature.simulator.SimulatorUiState
import ch.privat.chartcraft.feature.simulator.SimulatorViewModel
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.components.LoadState

@Composable
fun ChartCraftApp(simulatorViewModel: SimulatorViewModel = viewModel(factory = SimulatorViewModel.Factory)) {
    val navigator = rememberAppNavigator()
    val simulator by simulatorViewModel.state.collectAsStateWithLifecycle()
    val simulatorRunning = (simulator as? LoadState.Ready)?.data is SimulatorUiState.Running

    val entryProvider = entryProvider<NavKey> {
        entry<ContentsRoute> {
            ContentsRoot(
                onOpenChapter = { navigator.open(ChapterRoute(it)) },
                onOpenReference = { navigator.open(ReferenceRoute) },
                onOpenSettings = { navigator.open(SettingsRoute(AppTab.BOOK)) },
            )
        }
        entry<ChapterRoute> { route ->
            ChapterRoot(
                chapterId = route.cardId,
                onBack = navigator::goBack,
                onOpenChapter = { navigator.replace(ChapterRoute(it, route.tab)) },
            )
        }
        entry<ReferenceRoute> {
            ReferenceRoot(onBack = navigator::goBack, onOpenChapter = { navigator.open(ChapterRoute(it)) })
        }
        entry<SimulatorRoute> {
            SimulatorRoot(
                onOpenCard = { navigator.open(ChapterRoute(it, AppTab.SIMULATOR)) },
                onBack = navigator::goBack,
                viewModel = simulatorViewModel,
            )
        }
        entry<DemoRoute> { DemoRoot(onOpenSettings = { navigator.open(SettingsRoute(AppTab.DEMO)) }) }
        entry<SettingsRoute> { SettingsRoot(onBack = navigator::goBack) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            // In der laufenden Übung stört die Leiste und kostet Platz.
            if (navigator.currentRoute != SimulatorRoute || !simulatorRunning) {
                AppNavigationBar(navigator.currentTab, navigator::selectTab)
            }
        },
    ) { innerPadding ->
        NavDisplay(
            entries = navigator.visibleEntries(entryProvider),
            onBack = navigator::goBack,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        )
    }
}

/** Alle Tabs behalten ihren Zustand, angezeigt werden nur die sichtbaren. */
@Composable
private fun AppNavigator.visibleEntries(entryProvider: (NavKey) -> NavEntry<NavKey>): List<NavEntry<NavKey>> {
    val entries = stacks.mapValues { (_, stack) ->
        rememberDecoratedNavEntries(
            backStack = stack,
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator<NavKey>()),
            entryProvider = entryProvider,
        )
    }
    return visibleTabs.flatMap { entries.getValue(it) }
}

@Composable
private fun AppNavigationBar(currentTab: AppTab, onSelect: (AppTab) -> Unit) {
    NavigationBar {
        AppTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == currentTab,
                onClick = { onSelect(tab) },
                icon = { Icon(painterResource(tab.iconRes), contentDescription = null) },
                label = {
                    LimitedFontScale {
                        Text(stringResource(tab.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
            )
        }
    }
}
