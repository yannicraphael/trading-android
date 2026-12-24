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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import ch.privat.chartcraft.R
import ch.privat.chartcraft.domain.Topic
import ch.privat.chartcraft.feature.progress.ProgressRoot
import ch.privat.chartcraft.feature.quiz.QuizRoot
import ch.privat.chartcraft.feature.quiz.QuizUiState
import ch.privat.chartcraft.feature.quiz.QuizViewModel
import ch.privat.chartcraft.feature.theory.TheoryDetailRoot
import ch.privat.chartcraft.feature.theory.TheoryRoot
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.theme.Spacing

@Composable
fun ChartCraftApp(quizViewModel: QuizViewModel = viewModel(factory = QuizViewModel.Factory)) {
    val navigator = rememberAppNavigator()
    val quiz by quizViewModel.state.collectAsStateWithLifecycle()
    val quizRunning = (quiz as? LoadState.Ready)?.data is QuizUiState.Question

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
        entry<SimulatorRoute> { TabPlaceholder(R.string.tab_simulator, R.string.simulator_placeholder) }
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
            // Im laufenden Quiz stört die Leiste und kostet Platz.
            if (!quizRunning || navigator.currentRoute != QuizRoute) {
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

/** Platzhalter, bis der jeweilige Schritt aus dem Brief den Tab füllt. */
@Composable
private fun TabPlaceholder(@StringRes titleRes: Int, @StringRes textRes: Int) {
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
    }
}
