package kz.sozup.app.presentation.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kz.sozup.app.presentation.components.CompactLabel
import kz.sozup.app.presentation.screens.DictionaryScreen
import kz.sozup.app.presentation.screens.HomeScreen
import kz.sozup.app.presentation.screens.SearchScreen
import kz.sozup.app.presentation.screens.SettingsScreen
import kz.sozup.app.presentation.screens.StatisticsScreen
import kz.sozup.app.presentation.screens.TrainingScreen
import kz.sozup.app.presentation.screens.WordDetailScreen
import kz.sozup.app.presentation.screens.WordEditScreen

private val WideScreen = 600.dp
private const val FADE_MS = 220

/** Навигация приложения: нижняя панель на телефоне, боковая на широком экране. */
@Composable
fun SozUpNavigation(isTrainingRequested: Boolean, onTrainingOpened: () -> Unit) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val selected = TopLevelDestination.entries.find { backStackEntry?.destination.isAt(it) }

    LaunchedEffect(isTrainingRequested) {
        if (isTrainingRequested) {
            navController.navigate(TrainingRoute) { launchSingleTop = true }
            onTrainingOpened()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isWide = maxWidth >= WideScreen
        Row(Modifier.fillMaxSize()) {
            if (isWide && selected != null) {
                SozUpNavigationRail(selected, navController::navigateToTopLevel)
            }
            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!isWide && selected != null) {
                        SozUpNavigationBar(selected, navController::navigateToTopLevel)
                    }
                },
            ) { padding ->
                SozUpNavHost(
                    navController,
                    Modifier.padding(padding).consumeWindowInsets(padding),
                )
            }
        }
    }
}

@Composable
private fun SozUpNavHost(navController: NavHostController, modifier: Modifier) {
    val back: () -> Unit = { navController.popBackStack() }
    val openWord: (Long) -> Unit = { navController.navigate(WordDetailRoute(it)) }
    val addWord: (String) -> Unit = { navController.navigate(WordEditRoute(initialWord = it)) }

    NavHost(
        navController = navController,
        startDestination = HomeRoute,
        modifier = modifier,
        enterTransition = { fadeIn(tween(FADE_MS)) },
        exitTransition = { fadeOut(tween(FADE_MS)) },
    ) {
        composable<HomeRoute> {
            HomeScreen(
                onStartTraining = { navController.navigate(TrainingRoute) },
                onOpenWord = openWord,
                onOpenSearch = { navController.navigateToTopLevel(TopLevelDestination.SEARCH) },
                onOpenDictionary = { navController.navigateToTopLevel(TopLevelDestination.DICTIONARY) },
                onOpenSettings = { navController.navigateToTopLevel(TopLevelDestination.SETTINGS) },
            )
        }
        composable<SearchRoute> { SearchScreen(onOpenWord = openWord, onAddManually = addWord) }
        composable<DictionaryRoute> {
            DictionaryScreen(
                onOpenWord = openWord,
                onAddManually = { addWord("") },
                onOpenSearch = { navController.navigateToTopLevel(TopLevelDestination.SEARCH) },
            )
        }
        composable<StatisticsRoute> {
            StatisticsScreen(onOpenSearch = { navController.navigateToTopLevel(TopLevelDestination.SEARCH) })
        }
        composable<SettingsRoute> { SettingsScreen() }
        composable<TrainingRoute> { TrainingScreen(onClose = back) }
        composable<WordDetailRoute> {
            WordDetailScreen(
                onBack = back,
                onEdit = { navController.navigate(WordEditRoute(id = it)) },
            )
        }
        composable<WordEditRoute> {
            WordEditScreen(
                onBack = back,
                onOpenExisting = { id ->
                    navController.popBackStack()
                    openWord(id)
                },
            )
        }
    }
}

@Composable
private fun SozUpNavigationBar(selected: TopLevelDestination, onSelect: (TopLevelDestination) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        TopLevelDestination.entries.forEach { destination ->
            NavigationBarItem(
                selected = destination == selected,
                onClick = { onSelect(destination) },
                icon = { Icon(destination.icon, contentDescription = null) },
                label = { DestinationLabel(destination) },
            )
        }
    }
}

@Composable
private fun SozUpNavigationRail(selected: TopLevelDestination, onSelect: (TopLevelDestination) -> Unit) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        windowInsets = NavigationRailDefaults.windowInsets.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start),
    ) {
        // В альбомной ориентации телефона пункты могут не поместиться по высоте.
        Column(Modifier.verticalScroll(rememberScrollState())) {
            TopLevelDestination.entries.forEach { destination ->
                NavigationRailItem(
                    selected = destination == selected,
                    onClick = { onSelect(destination) },
                    icon = { Icon(destination.icon, contentDescription = null) },
                    label = { DestinationLabel(destination) },
                )
            }
        }
    }
}

@Composable
private fun DestinationLabel(destination: TopLevelDestination) {
    CompactLabel(destination.label, MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp))
}

private fun NavDestination?.isAt(destination: TopLevelDestination): Boolean =
    this?.hasRoute(destination.route::class) == true

private fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
