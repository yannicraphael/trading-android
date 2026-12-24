package ch.privat.chartcraft.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import ch.privat.chartcraft.BuildConfig
import ch.privat.chartcraft.R
import ch.privat.chartcraft.feature.theory.TheoryDetailRoot
import ch.privat.chartcraft.feature.theory.TheoryRoot
import ch.privat.chartcraft.ui.theme.Spacing

@Composable
fun ChartCraftApp() {
    val navigator = rememberAppNavigator()
    val entryProvider = entryProvider<NavKey> {
        entry<TheoryRoute> { TheoryRoot(onOpenCard = { navigator.open(TheoryCardRoute(it)) }) }
        entry<TheoryCardRoute> { TheoryDetailRoot(cardId = it.cardId, onBack = navigator::goBack) }
        entry<QuizRoute> { TabPlaceholder(R.string.tab_quiz, R.string.quiz_placeholder) }
        entry<SimulatorRoute> { TabPlaceholder(R.string.tab_simulator, R.string.simulator_placeholder) }
        entry<ProgressRoute> {
            TabPlaceholder(R.string.tab_progress, R.string.progress_placeholder) { AppInfo() }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = { AppNavigationBar(navigator.currentTab, navigator::selectTab) },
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
                label = { TabLabel(stringResource(tab.labelRes)) },
            )
        }
    }
}

/** Wächst nur bis zur 1.5-fachen Schriftgrösse mit, sonst wären «Simulator» und «Fortschritt» abgeschnitten. */
@Composable
private fun TabLabel(text: String) {
    val density = LocalDensity.current
    val limited = Density(density.density, fontScale = density.fontScale.coerceAtMost(1.5f))
    CompositionLocalProvider(LocalDensity provides limited) {
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Platzhalter, bis der jeweilige Schritt aus dem Brief den Tab füllt. */
@Composable
private fun TabPlaceholder(
    @StringRes titleRes: Int,
    @StringRes textRes: Int,
    footer: @Composable () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Text(text = stringResource(textRes), style = MaterialTheme.typography.bodyLarge)
        footer()
    }
}

@Composable
private fun AppInfo() {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        listOf(
            stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
            stringResource(R.string.disclaimer),
        ).forEach {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
