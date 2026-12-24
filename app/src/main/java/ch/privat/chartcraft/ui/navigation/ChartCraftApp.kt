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
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.feature.progress.ProgressRoot
import ch.privat.chartcraft.feature.quiz.QuizRoot
import ch.privat.chartcraft.feature.quiz.QuizUiState
import ch.privat.chartcraft.feature.quiz.QuizViewModel
import ch.privat.chartcraft.feature.simulator.SimulatorRoot
import ch.privat.chartcraft.feature.simulator.SimulatorUiState
import ch.privat.chartcraft.feature.simulator.SimulatorViewModel
import ch.privat.chartcraft.feature.theory.TheoryDetailRoot
import ch.privat.chartcraft.feature.theory.TheoryRoot
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.components.LoadState

@Composable
fun ChartCraftApp(
    quizViewModel: QuizViewModel = viewModel(factory = QuizViewModel.Factory),
    simulatorViewModel: SimulatorViewModel = viewModel(factory = SimulatorViewModel.Factory),
) {
    val navigator = rememberAppNavigator()
    val quiz by quizViewModel.state.collectAsStateWithLifecycle()
    val quizRunning = (quiz as? LoadState.Ready)?.data is QuizUiState.Question
    val simulator by simulatorViewModel.state.collectAsStateWithLifecycle()
    val simulatorRunning = (simulator as? LoadState.Ready)?.data is SimulatorUiState.Running

    /** Eine leere Auswahl bedeutet gemischt. Läuft bereits ein Quiz, geht es dort weiter. */
    fun openQuiz(topics: Set<Topic>) {
        quizViewModel.start(topics)
        navigator.openRoot(AppTab.QUIZ)
    }
    val entryProvider = entryProvider<NavKey> {
        entry<TheoryRoute> {
            TheoryRoot(
                onOpenCard = { navigator.open(TheoryCardRoute(it)) },
                onStartQuiz = { openQuiz(emptySet()) },
            )
        }
        entry<TheoryCardRoute> {
            TheoryDetailRoot(
                cardId = it.cardId,
                onBack = navigator::goBack,
                onPractice = { topic -> openQuiz(setOf(topic)) },
            )
        }
        entry<QuizRoute> {
            QuizRoot(
                onOpenCard = { navigator.open(TheoryCardRoute(it, AppTab.QUIZ)) },
                viewModel = quizViewModel,
            )
        }
        entry<SimulatorRoute> {
            SimulatorRoot(
                onOpenCard = { navigator.open(TheoryCardRoute(it, AppTab.SIMULATOR)) },
                viewModel = simulatorViewModel,
            )
        }
        entry<ProgressRoute> {
            ProgressRoot(
                onOpenCard = { navigator.open(TheoryCardRoute(it, AppTab.PROGRESS)) },
                onStartQuiz = { openQuiz(emptySet()) },
            )
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            // Im laufenden Quiz und Simulator stört die Leiste und kostet Platz.
            val hidden = when (navigator.currentRoute) {
                QuizRoute -> quizRunning
                SimulatorRoute -> simulatorRunning
                else -> false
            }
            if (!hidden) {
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
