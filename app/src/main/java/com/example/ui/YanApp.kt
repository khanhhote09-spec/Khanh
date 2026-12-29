package com.example.ui

import android.net.Uri
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.security.UrlSecurity
import com.example.ui.explore.ExploreScreen
import com.example.ui.home.HomeScreen
import com.example.ui.library.LibraryScreen
import com.example.ui.player.PlayerBrowserScreen
import com.example.ui.settings.SettingsScreen
import kotlinx.coroutines.launch

object YanRoutes {
    const val HOME = "home"
    const val EXPLORE = "explore"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val PLAYER = "player?url={url}&title={title}"

    fun playerRoute(url: String, title: String): String {
        val encUrl = Uri.encode(url)
        val encTitle = Uri.encode(title.ifBlank { "YanHH3D" })
        return "player?url=$encUrl&title=$encTitle"
    }
}

private enum class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(YanRoutes.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home),
    EXPLORE(YanRoutes.EXPLORE, R.string.nav_explore, Icons.Filled.Explore, Icons.Outlined.Explore),
    LIBRARY(YanRoutes.LIBRARY, R.string.nav_library, Icons.Filled.Bookmarks, Icons.Outlined.Bookmarks),
    SETTINGS(YanRoutes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings),
}

@Composable
fun YanApp(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val homeFeed by viewModel.homeFeed.collectAsStateWithLifecycle()
    val searchFeed by viewModel.searchFeed.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isPlayerRoute = currentDestination?.route?.startsWith("player") == true

    val openPlayer: (String, String) -> Unit = { rawUrl, title ->
        val safeUrl = if (UrlSecurity.isSafeHttpUrl(rawUrl)) {
            rawUrl
        } else {
            UrlSecurity.buildBaseUrl(settings.baseDomain)
        }
        navController.navigate(YanRoutes.playerRoute(safeUrl, title))
    }

    val navigateTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp && !isPlayerRoute

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
                ) {
                    TopDestination.entries.forEach { dest ->
                        val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTab(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes),
                                )
                            },
                            label = { Text(stringResource(dest.labelRes)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier.testTag("rail_tab_${dest.route}"),
                        )
                    }
                }
            }

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = if (isPlayerRoute) {
                    WindowInsets(0, 0, 0, 0)
                } else {
                    WindowInsets.statusBars
                },
                bottomBar = {
                    if (!isPlayerRoute && !useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            TopDestination.entries.forEach { dest ->
                                val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${dest.route}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = YanRoutes.HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    composable(YanRoutes.HOME) {
                        HomeScreen(
                            settings = settings,
                            selectedCategory = selectedCategory,
                            homeFeed = homeFeed,
                            history = history,
                            onSelectCategory = viewModel::selectCategory,
                            onRefreshFeed = viewModel::refreshHomeFeed,
                            onOpenUrl = openPlayer,
                            onRemoveHistory = viewModel::removeHistoryItem,
                            onNavigateSearch = { navigateTab(YanRoutes.EXPLORE) },
                            onNavigateLibrary = { navigateTab(YanRoutes.LIBRARY) },
                            onNavigateSettings = { navigateTab(YanRoutes.SETTINGS) },
                        )
                    }

                    composable(YanRoutes.EXPLORE) {
                        ExploreScreen(
                            settings = settings,
                            searchFeed = searchFeed,
                            recentSearches = recentSearches,
                            onRunSearch = viewModel::runSearch,
                            onClearSearch = viewModel::clearSearchResults,
                            onDeleteSearchQuery = viewModel::deleteSearchQuery,
                            onClearRecentSearches = viewModel::clearRecentSearches,
                            onOpenUrl = openPlayer,
                        )
                    }

                    composable(YanRoutes.LIBRARY) {
                        LibraryScreen(
                            bookmarks = bookmarks,
                            history = history,
                            onOpenUrl = openPlayer,
                            onRemoveBookmark = viewModel::removeBookmark,
                            onRemoveHistory = viewModel::removeHistoryItem,
                            onClearHistory = viewModel::clearHistory,
                            onOpenHomeSite = {
                                openPlayer(UrlSecurity.buildBaseUrl(settings.baseDomain), "YanHH3D")
                            },
                        )
                    }

                    composable(YanRoutes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            onUpdateDomain = viewModel::updateDomain,
                            onResetDomain = viewModel::resetDomain,
                            onToggleBlockPopups = viewModel::setBlockPopups,
                            onToggleDesktopUa = viewModel::setDesktopUserAgent,
                            onToggleAutoHistory = viewModel::setAutoSaveHistory,
                            onOpenSite = {
                                openPlayer(UrlSecurity.buildBaseUrl(settings.baseDomain), "YanHH3D")
                            },
                            onShowMessage = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                        )
                    }

                    composable(
                        route = YanRoutes.PLAYER,
                        arguments = listOf(
                            navArgument("url") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument("title") {
                                type = NavType.StringType
                                defaultValue = "YanHH3D"
                            },
                        ),
                    ) { backStackEntry ->
                        val urlArg = backStackEntry.arguments?.getString("url").orEmpty()
                        val titleArg = backStackEntry.arguments?.getString("title").orEmpty()
                        PlayerBrowserScreen(
                            initialUrl = urlArg,
                            initialTitle = titleArg,
                            settings = settings,
                            bookmarks = bookmarks,
                            onToggleBookmark = { url, title, img ->
                                viewModel.toggleBookmark(url, title, img)
                            },
                            onRecordHistory = { url, title, img ->
                                viewModel.recordHistory(url, title, img)
                            },
                            onClose = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}
