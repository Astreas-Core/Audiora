package com.neww.tunebridge.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.neww.tunebridge.core.player.PlayerController
import com.neww.tunebridge.core.services.UpdateInfo
import com.neww.tunebridge.core.services.UpdateService
import com.neww.tunebridge.theme.AudioraTheme
import com.neww.tunebridge.ui.components.AudioraAmbientBackground
import com.neww.tunebridge.ui.components.MiniPlayer
import com.neww.tunebridge.ui.components.UpdateAvailableDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun MainScreen(
    playerController: PlayerController = koinInject()
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "splash"
    val isPlayerScreen = currentRoute == "player"
    val isSplashScreen = currentRoute == "splash"
    val showBottomDock = !isPlayerScreen && !isSplashScreen && currentRoute != "settings"
    val currentTrack by playerController.currentTrack.collectAsState()

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val mainPagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    var searchNonce by remember { mutableIntStateOf(0) }
    var externalSearchRequest by remember { mutableStateOf<Pair<Int, String>?>(null) }
    val updateService = remember { UpdateService() }
    var startupUpdateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var hasCheckedStartupUpdate by rememberSaveable { mutableStateOf(false) }

    fun switchToMainTab(tabIndex: Int) {
        coroutineScope.launch {
            mainPagerState.scrollToPage(tabIndex)
        }
        if (currentRoute != "main_tabs") {
            navController.popBackStack("main_tabs", inclusive = false)
        }
    }

    LaunchedEffect(playerController) {
        playerController.openPlayerEvent.collect {
            if (navController.currentDestination?.route != "player") {
                navController.navigate("player") {
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCheckedStartupUpdate) {
            snapshotFlow { currentRoute }.first { it == "main_tabs" }
            hasCheckedStartupUpdate = true
            delay(700L)
            val currentVersion = UpdateService.getInstalledVersionName(context)
            startupUpdateInfo = updateService.checkForAvailableUpdate(currentVersion)
        }
    }

    AudioraAmbientBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = "splash",
                modifier = Modifier.fillMaxSize(),
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None }
            ) {
                composable("splash") {
                    SplashScreen(onTimeout = {
                        navController.navigate("main_tabs") {
                            popUpTo("splash") { inclusive = true }
                        }
                    })
                }

                // Mount Home, Search, and Library together in one zero-teardown tab container
                // so switching tabs never crossfades transparent layers or drops images.
                composable("main_tabs") {
                    BackHandler(enabled = mainPagerState.currentPage != 0) {
                        coroutineScope.launch { mainPagerState.scrollToPage(0) }
                    }

                    HorizontalPager(
                        state = mainPagerState,
                        beyondViewportPageCount = 2,
                        userScrollEnabled = false,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        when (page) {
                            0 -> HomeScreen(
                                onNavigateToSettings = { navController.navigate("settings") },
                                onNavigateToSearch = { query ->
                                    searchNonce += 1
                                    externalSearchRequest = searchNonce to query
                                    switchToMainTab(1)
                                },
                                onNavigateToRecent = {
                                    navController.navigate("recent") {
                                        launchSingleTop = true
                                    }
                                },
                                onNavigateToLibrary = { switchToMainTab(2) }
                            )
                            1 -> SearchScreen(externalQuery = externalSearchRequest)
                            2 -> LibraryScreen(
                                onNavigateToPlaylist = { id -> navController.navigate("playlist/$id") }
                            )
                        }
                    }
                }

                composable(
                    route = "recent",
                    enterTransition = { fadeIn(tween(80)) },
                    exitTransition = {
                        if (targetState.destination.route == "player") ExitTransition.None else fadeOut(tween(70))
                    },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { fadeOut(tween(70)) }
                ) {
                    RecentlyPlayedScreen(onNavigateBack = { navController.popBackStack() })
                }

                composable(
                    route = "settings",
                    enterTransition = { fadeIn(tween(90)) },
                    exitTransition = { fadeOut(tween(80)) }
                ) {
                    SettingsScreen(onNavigateBack = { navController.popBackStack() })
                }

                composable(
                    route = "player",
                    enterTransition = {
                        slideIntoContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Up,
                            animationSpec = tween(230, easing = FastOutSlowInEasing)
                        )
                    },
                    exitTransition = {
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Down,
                            animationSpec = tween(210, easing = FastOutSlowInEasing)
                        )
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Down,
                            animationSpec = tween(210, easing = FastOutSlowInEasing)
                        )
                    }
                ) {
                    PlayerScreen(onNavigateBack = { navController.popBackStack() })
                }

                composable(
                    route = "playlist/{playlistId}",
                    enterTransition = {
                        if (initialState.destination.route == "player") EnterTransition.None else fadeIn(tween(90))
                    },
                    exitTransition = {
                        if (targetState.destination.route == "player") ExitTransition.None else fadeOut(tween(80))
                    },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { fadeOut(tween(80)) }
                ) { backStackEntry ->
                    val id = backStackEntry.arguments?.getString("playlistId") ?: return@composable
                    PlaylistDetailScreen(
                        playlistId = id,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }

            AnimatedVisibility(
                visible = showBottomDock,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(120)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedVisibility(
                        visible = currentTrack != null,
                        enter = expandHorizontally(
                            expandFrom = Alignment.Start,
                            animationSpec = tween(220, easing = FastOutSlowInEasing)
                        ) + fadeIn(tween(180)),
                        exit = shrinkHorizontally(
                            shrinkTowards = Alignment.Start,
                            animationSpec = tween(180)
                        ) + fadeOut(tween(140))
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MiniPlayer(onExpand = {
                                if (navController.currentDestination?.route != "player") {
                                    navController.navigate("player") { launchSingleTop = true }
                                }
                            })
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                    }

                    val activeTab = if (currentRoute == "main_tabs") mainPagerState.currentPage else -1
                    val isHomeSelected = activeTab == 0 || currentRoute == "recent"
                    val isSearchSelected = activeTab == 1
                    val isLibrarySelected = activeTab == 2 || currentRoute.startsWith("playlist/")

                    FloatingBottomNavPill(
                        isHomeSelected = isHomeSelected,
                        isSearchSelected = isSearchSelected,
                        isLibrarySelected = isLibrarySelected,
                        onNavigateHome = { switchToMainTab(0) },
                        onNavigateSearch = { switchToMainTab(1) },
                        onNavigateLibrary = { switchToMainTab(2) }
                    )
                }
            }

            val pendingUpdate = startupUpdateInfo
            if (pendingUpdate != null) {
                UpdateAvailableDialog(
                    updateInfo = pendingUpdate,
                    onDownload = {
                        startupUpdateInfo = null
                        UpdateService.openDownloadUrl(context, pendingUpdate.downloadUrl)
                    },
                    onDismiss = { startupUpdateInfo = null }
                )
            }
        }
    }
}

@Composable
private fun FloatingBottomNavPill(
    isHomeSelected: Boolean,
    isSearchSelected: Boolean,
    isLibrarySelected: Boolean,
    onNavigateHome: () -> Unit,
    onNavigateSearch: () -> Unit,
    onNavigateLibrary: () -> Unit
) {
    val pillShape = RoundedCornerShape(36.dp)
    val tokens = AudioraTheme.tokens
    Box(
        modifier = Modifier
            .background(tokens.dockSurface, pillShape)
            .border(1.dp, tokens.glassBorder, pillShape)
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FloatingNavCircleItem(
                icon = Icons.Rounded.Home,
                contentDescription = "Home",
                selected = isHomeSelected,
                onClick = onNavigateHome
            )
            FloatingNavCircleItem(
                icon = Icons.Rounded.Search,
                contentDescription = "Search",
                selected = isSearchSelected,
                onClick = onNavigateSearch
            )
            FloatingNavCircleItem(
                icon = Icons.Rounded.LibraryMusic,
                contentDescription = "Library",
                selected = isLibrarySelected,
                onClick = onNavigateLibrary
            )
        }
    }
}

@Composable
private fun FloatingNavCircleItem(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val containerColor = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.08f)
    val iconColor = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.80f)

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(containerColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconColor,
            modifier = Modifier.size(22.dp)
        )
    }
}
