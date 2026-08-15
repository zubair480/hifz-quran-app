package com.hifz.app.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.hifz.app.HifzApplication
import com.hifz.app.data.AppState
import com.hifz.app.ui.screens.HomeScreen
import com.hifz.app.ui.screens.MapScreen
import com.hifz.app.ui.screens.MemorizeScreen
import com.hifz.app.ui.screens.OnboardingScreen
import com.hifz.app.ui.screens.ReadingScreen
import com.hifz.app.ui.screens.ReviseScreen
import com.hifz.app.ui.screens.SettingsScreen
import com.hifz.app.ui.screens.StatsScreen

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val MEMORIZE = "memorize"
    const val REVISE = "revise"
    const val MAP = "map"
    const val READ = "read"
    const val STATS = "stats"
    const val SETTINGS = "settings"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Home", Icons.Filled.Home),
    Tab(Routes.MEMORIZE, "Memorize", Icons.AutoMirrored.Filled.MenuBook),
    Tab(Routes.REVISE, "Revise", Icons.Filled.Replay),
    Tab(Routes.READ, "Read", Icons.Filled.AutoStories),
    Tab(Routes.MAP, "Map", Icons.Filled.Map),
)

@Composable
fun HifzNavHost(app: HifzApplication, state: AppState) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val showBottomBar = currentRoute in tabs.map { it.route }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        // Center content and cap its width on large screens (tablets, landscape,
        // foldables) so lines don't stretch uncomfortably wide; a no-op on phones
        // narrower than the cap.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
        NavHost(
            navController = navController,
            startDestination = if (state.prefs.onboarded) Routes.HOME else Routes.ONBOARDING,
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            enterTransition = { fadeIn(tween(240)) + scaleIn(initialScale = 0.98f, animationSpec = tween(240)) },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(240)) },
            popExitTransition = { fadeOut(tween(180)) },
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(app) {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                }
            }
            composable(Routes.HOME) {
                HomeScreen(
                    app = app,
                    onMemorize = { navController.navigate(Routes.MEMORIZE) },
                    onRevise = { navController.navigate(Routes.REVISE) },
                    onRead = {
                        navController.navigate(Routes.READ) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onStats = { navController.navigate(Routes.STATS) },
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                )
            }
            composable(Routes.MEMORIZE) { MemorizeScreen(app) }
            composable(Routes.REVISE) { ReviseScreen(app) }
            composable(Routes.READ) { ReadingScreen(app) }
            composable(Routes.MAP) {
                MapScreen(
                    app = app,
                    onMemorize = { navController.navigate(Routes.MEMORIZE) },
                    onRevise = { navController.navigate(Routes.REVISE) },
                )
            }
            composable(Routes.STATS) { StatsScreen(app, onBack = { navController.popBackStack() }) }
            composable(Routes.SETTINGS) { SettingsScreen(app, onBack = { navController.popBackStack() }) }
        }
        }
    }
}
