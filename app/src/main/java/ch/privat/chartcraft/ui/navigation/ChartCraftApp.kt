package ch.privat.chartcraft.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEvent
import ch.privat.chartcraft.data.user.AppSettings
import ch.privat.chartcraft.data.user.TradeGroup
import ch.privat.chartcraft.domain.AccountKind
import ch.privat.chartcraft.feature.book.ChapterRoot
import ch.privat.chartcraft.feature.book.ContentsRoot
import ch.privat.chartcraft.feature.book.PdfRoot
import ch.privat.chartcraft.feature.book.ReferenceRoot
import ch.privat.chartcraft.feature.settings.SettingsPage
import ch.privat.chartcraft.feature.settings.SettingsRoot
import ch.privat.chartcraft.feature.simulator.SimulatorRoot
import ch.privat.chartcraft.feature.simulator.SimulatorUiState
import ch.privat.chartcraft.feature.simulator.SimulatorViewModel
import ch.privat.chartcraft.feature.trade.AccountRoot
import ch.privat.chartcraft.feature.trade.JournalRoot
import ch.privat.chartcraft.feature.trade.OverviewRoot
import ch.privat.chartcraft.feature.trade.ReplayReviewRoot
import ch.privat.chartcraft.feature.trade.SheetEnter
import ch.privat.chartcraft.feature.trade.SheetExit
import ch.privat.chartcraft.feature.trade.TradeRoot
import ch.privat.chartcraft.feature.trade.TradeViewModel
import ch.privat.chartcraft.feature.trade.TradesRoot
import ch.privat.chartcraft.feature.trade.isSheetOpen
import ch.privat.chartcraft.ui.components.LimitedFontScale
import ch.privat.chartcraft.ui.components.LoadState
import ch.privat.chartcraft.ui.components.RowDivider
import ch.privat.chartcraft.ui.theme.Elevations
import ch.privat.chartcraft.ui.theme.Sizes

private val PageEdge = 1.dp

@Composable
fun ChartCraftApp(
    settings: AppSettings,
    opensLive: Boolean,
    onOpenedLive: () -> Unit,
    simulatorViewModel: SimulatorViewModel = viewModel(factory = SimulatorViewModel.Factory),
    tradeViewModel: TradeViewModel = viewModel(factory = TradeViewModel.Factory),
) {
    val navigator = rememberAppNavigator(remember { startPlace(settings.options.value.startWith, settings.place) })
    LaunchedEffect(navigator.currentTab, navigator.currentRoute) { settings.place = navigator.savedPlace() }
    LaunchedEffect(opensLive) {
        if (!opensLive) return@LaunchedEffect
        tradeViewModel.selectMode(AccountKind.LIVE)
        navigator.openRoot(AppTab.CHART)
        onOpenedLive()
    }
    val simulator by simulatorViewModel.state.collectAsStateWithLifecycle()
    val trade by tradeViewModel.state.collectAsStateWithLifecycle()
    // Im Querformat fehlt es an Höhe, darum steht die Navigation dort links.
    val window = LocalWindowInfo.current.containerSize
    val isWide = window.width > window.height
    // In der laufenden Übung und beim Auftragsblatt stört die Leiste und kostet Platz.
    val hidesBar = when (navigator.currentRoute) {
        SimulatorRoute -> (simulator as? LoadState.Ready)?.data is SimulatorUiState.Running
        ChartRoute -> trade.isSheetOpen || isWide && trade.isFullscreen
        else -> false
    }

    val options by settings.options.collectAsStateWithLifecycle()
    KeepAwake(options.keepsAwake && navigator.currentRoute == ChartRoute && trade.mode == AccountKind.REPLAY)

    val entryProvider = entryProvider<NavKey> {
        entry<ContentsRoute> {
            ContentsRoot(
                onOpenChapter = { navigator.open(ChapterRoute(it)) },
                onOpenReference = { navigator.open(ReferenceRoute) },
                onOpenExercises = { navigator.open(SimulatorRoute) },
                onOpenOwnBook = { navigator.open(PdfRoute(it, page = null, AppTab.KNOWLEDGE)) },
                onConnectBooks = { navigator.open(SettingsRoute(AppTab.KNOWLEDGE, SettingsPage.BOOKS)) },
                onOpenSettings = { navigator.open(SettingsRoute(AppTab.KNOWLEDGE)) },
            )
        }
        entry<ChapterRoute> { route ->
            ChapterRoot(
                chapterId = route.cardId,
                settings = settings,
                onBack = navigator::goBack,
                onOpenChapter = { navigator.replace(ChapterRoute(it, route.tab)) },
                onOpenPage = { book, page -> navigator.open(PdfRoute(book, page, route.tab)) },
                onConnectBooks = { navigator.open(SettingsRoute(route.tab, SettingsPage.BOOKS)) },
            )
        }
        entry<PdfRoute> { route -> PdfRoot(route.book, route.page, onBack = navigator::goBack) }
        entry<ReferenceRoute> {
            ReferenceRoot(onBack = navigator::goBack, onOpenChapter = { navigator.open(ChapterRoute(it)) })
        }
        entry<SimulatorRoute> {
            SimulatorRoot(
                onOpenCard = { navigator.open(ChapterRoute(it)) },
                onBack = navigator::goBack,
                viewModel = simulatorViewModel,
            )
        }
        entry<ChartRoute> {
            TradeRoot(
                settings = settings,
                onOpenChapter = { navigator.open(ChapterRoute(it, AppTab.CHART)) },
                onOpenAccount = { navigator.openIn(AppTab.OVERVIEW, AccountRoute) },
                onOpenJournal = { navigator.open(JournalRoute(it, AppTab.CHART)) },
                onOpenSettings = { navigator.open(SettingsRoute(AppTab.CHART)) },
                onOpenReview = { navigator.open(ReplayReviewRoute) },
                viewModel = tradeViewModel,
            )
        }
        entry<OverviewRoute> {
            OverviewRoot(
                settings = settings,
                onOpenAccount = { navigator.open(AccountRoute) },
                onOpenChart = { navigator.openRoot(AppTab.CHART) },
                onOpenChapter = { navigator.openIn(AppTab.KNOWLEDGE, ChapterRoute(it)) },
                onOpenSettings = { navigator.open(SettingsRoute(AppTab.OVERVIEW)) },
                onOpenBackup = { navigator.open(SettingsRoute(AppTab.OVERVIEW, SettingsPage.BACKUP)) },
                tradeViewModel = tradeViewModel,
            )
        }
        entry<AccountRoute> {
            AccountRoot(
                settings = settings,
                onBack = navigator::goBack,
                onOpenChart = { navigator.openRoot(AppTab.CHART) },
                onOpenJournal = { navigator.open(JournalRoute(it, AppTab.OVERVIEW)) },
                onOpenTrades = { navigator.open(TradesRoute(it, AppTab.OVERVIEW)) },
                viewModel = tradeViewModel,
            )
        }
        entry<ReplayReviewRoute> {
            ReplayReviewRoot(
                onBack = navigator::goBack,
                onOpenTrades = { navigator.open(TradesRoute(TradeGroup.InReplay(it), AppTab.CHART)) },
                viewModel = tradeViewModel,
            )
        }
        entry<TradesRoute> { route ->
            TradesRoot(
                group = route.group,
                onBack = navigator::goBack,
                onOpenJournal = { navigator.open(JournalRoute(it, route.tab)) },
                onOpenChapter = { navigator.open(ChapterRoute(it, route.tab)) },
                viewModel = tradeViewModel,
            )
        }
        entry<JournalRoute> { JournalRoot(it.positionId, onBack = navigator::goBack, viewModel = tradeViewModel) }
        entry<SettingsRoute> { route ->
            SettingsRoot(
                page = route.page,
                onOpen = { navigator.open(route.copy(page = it)) },
                onBack = navigator::goBack,
                tradeViewModel = tradeViewModel,
            )
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (!isWide) {
                // Die Leiste weicht gleich schnell, wie das Auftragsblatt hochfährt. Ihr Platz wird nie kleiner als der
                // Rand des Systems, sonst spränge der Inhalt am Ende der Bewegung.
                val edge = if (hidesBar) WindowInsets.safeDrawing else WindowInsets.navigationBars
                Box(Modifier.heightIn(min = edge.asPaddingValues().calculateBottomPadding())) {
                    AnimatedVisibility(!hidesBar, enter = SheetEnter, exit = SheetExit) {
                        AppNavigationBar(navigator.currentTab, navigator::selectTab)
                    }
                }
            }
        },
    ) { innerPadding ->
        Row(
            Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            if (!hidesBar && isWide) AppNavigationRail(navigator.currentTab, navigator::selectTab)
            NavDisplay(
                entries = navigator.visibleEntries(entryProvider),
                onBack = navigator::goBack,
                // Die Kanten der Seite liegen ausserhalb und sollen im Querformat nicht neben dem Chart stehen.
                modifier = Modifier
                    .weight(1f)
                    .clipToBounds(),
                transitionSpec = { if (navigator.hasSwitchedTab) switchTab() else openPage() },
                popTransitionSpec = { if (navigator.hasSwitchedTab) switchTab() else closePage() },
                predictivePopTransitionSpec = { edge -> dragPageAway(toRight = edge != NavigationEvent.EDGE_RIGHT) },
            )
        }
    }
}

/** Hält den Bildschirm an, solange [isActive] gilt und die App zu sehen ist. */
@Composable
private fun KeepAwake(isActive: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, isActive) {
        view.keepScreenOn = isActive
        onDispose { view.keepScreenOn = false }
    }
}

/** Alle Tabs behalten ihren Zustand, angezeigt werden nur die sichtbaren. */
@Composable
private fun AppNavigator.visibleEntries(entryProvider: (NavKey) -> NavEntry<NavKey>): List<NavEntry<NavKey>> {
    val pageBackground = remember { pageBackground() }
    val entries = stacks.mapValues { (_, stack) ->
        rememberDecoratedNavEntries(
            backStack = stack,
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator<NavKey>(), pageBackground),
            entryProvider = entryProvider,
        )
    }
    return visibleTabs.flatMap { entries.getValue(it) }
}

/**
 * Ohne eigenen Grund schiene beim Wegziehen die untere Seite durch. Die Kanten liegen knapp ausserhalb der Seite
 * und trennen die beiden, solange sie sich bewegt.
 */
private fun pageBackground() = NavEntryDecorator<NavKey> { entry ->
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val edge = PageEdge.toPx()
                drawRect(colors.outline, Offset(-edge, 0f), Size(size.width + 2 * edge, size.height))
                drawRect(colors.background)
            },
    ) { entry.Content() }
}

@Composable
private fun AppNavigationRail(currentTab: AppTab, onSelect: (AppTab) -> Unit) {
    val colors = NavigationRailItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = Color.Transparent,
    )
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        // Die Ränder des Systems sind aussen schon abgezogen.
        windowInsets = WindowInsets(0),
    ) {
        Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly) {
            AppTab.entries.forEach { tab ->
                NavigationRailItem(
                    selected = tab == currentTab,
                    onClick = { onSelect(tab) },
                    colors = colors,
                    icon = { Icon(painterResource(tab.iconRes), contentDescription = null) },
                    label = { TabLabel(tab) },
                )
            }
        }
    }
}

@Composable
private fun TabLabel(tab: AppTab) = LimitedFontScale {
    Text(stringResource(tab.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Die Leiste reicht bis zum Bildschirmrand, darum kommt der Platz für die Systemgesten dazu. */
@Composable
private fun navigationBarHeight(): Dp =
    Sizes.navigationBar + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

@Composable
private fun AppNavigationBar(currentTab: AppTab, onSelect: (AppTab) -> Unit) {
    Column {
        RowDivider()
        // Zustand über Farbe und Beschriftung statt über eine Fläche. Das spart Höhe für den Chart.
        val colors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = Color.Transparent,
        )
        NavigationBar(
            modifier = Modifier.heightIn(max = navigationBarHeight()),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = Elevations.flat,
        ) {
            AppTab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = tab == currentTab,
                    onClick = { onSelect(tab) },
                    colors = colors,
                    icon = { Icon(painterResource(tab.iconRes), contentDescription = null) },
                    label = { TabLabel(tab) },
                )
            }
        }
    }
}
