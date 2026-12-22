package io.github.francodev_ddgh.vexo.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.PlayerSurface
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.di.VexoViewModelFactory
import io.github.francodev_ddgh.vexo.navigation.TopLevelDestination
import io.github.francodev_ddgh.vexo.navigation.VexoRoutes
import io.github.francodev_ddgh.vexo.ui.channel.ChannelScreen
import io.github.francodev_ddgh.vexo.ui.components.MiniPlayer
import io.github.francodev_ddgh.vexo.ui.downloads.DownloadsScreen
import io.github.francodev_ddgh.vexo.ui.home.HomeScreen
import io.github.francodev_ddgh.vexo.ui.library.LibraryScreen
import io.github.francodev_ddgh.vexo.ui.login.LoginScreen
import io.github.francodev_ddgh.vexo.ui.player.PlayerScreen
import io.github.francodev_ddgh.vexo.ui.search.SearchScreen
import io.github.francodev_ddgh.vexo.ui.settings.SettingsScreen
import io.github.francodev_ddgh.vexo.ui.update.UpdatePrompt
import io.github.francodev_ddgh.vexo.ui.update.UpdateViewModel

@Composable
fun VexoApp(
    container: AppContainer,
    inPictureInPicture: Boolean,
    onEnterPictureInPicture: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentTopLevel = TopLevelDestination.entries.firstOrNull { it.route == currentRoute }
    val playback by container.playbackConnection.state.collectAsState()
    val incognito by container.incognito.enabled.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(playback.error) {
        playback.error?.let {
            snackbarHostState.showSnackbar(it)
            container.playbackConnection.clearError()
        }
    }

    val factory = remember(container) { VexoViewModelFactory(container) }
    val updateViewModel: UpdateViewModel = viewModel(factory = factory)
    var updateChecked by remember { mutableStateOf(false) }

    LaunchedEffect(inPictureInPicture) {
        if (!inPictureInPicture && !updateChecked) {
            updateChecked = true
            if (container.updatePreferences.autoUpdateEnabled) updateViewModel.check()
        }
    }

    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalInPictureInPicture provides inPictureInPicture) {
        Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
                AnimatedVisibility(
                    visible = playback.hasMedia && currentRoute != VexoRoutes.PLAYER,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                ) {
                    MiniPlayer(
                        state = playback,
                        onOpen = {
                            playback.mediaId?.let { navController.navigate(VexoRoutes.player(it)) }
                        },
                        onTogglePlayPause = container.playbackConnection::togglePlayPause,
                    )
                }
                if (currentTopLevel != null) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        TopLevelDestination.entries.forEach { destination ->
                            NavigationBarItem(
                                selected = currentTopLevel == destination,
                                onClick = {
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(destination.icon, contentDescription = destination.label)
                                },
                                label = { Text(destination.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (incognito) IncognitoStrip()
            NavHost(
                navController = navController,
                startDestination = TopLevelDestination.Home.route,
                modifier = Modifier.weight(1f),
            ) {
            composable(TopLevelDestination.Home.route) {
                HomeScreen(
                    container = container,
                    onVideoClick = { video -> navController.navigate(VexoRoutes.player(video.id)) },
                    onChannelClick = { url -> navController.navigate(VexoRoutes.channel(url)) },
                    onSettingsClick = { navController.navigate(VexoRoutes.SETTINGS) },
                )
            }
            composable(TopLevelDestination.Search.route) {
                SearchScreen(
                    container = container,
                    onVideoClick = { video -> navController.navigate(VexoRoutes.player(video.id)) },
                    onChannelClick = { url -> navController.navigate(VexoRoutes.channel(url)) },
                )
            }
            composable(TopLevelDestination.Downloads.route) {
                DownloadsScreen()
            }
            composable(TopLevelDestination.Library.route) {
                LibraryScreen(
                    container = container,
                    onVideoClick = { video -> navController.navigate(VexoRoutes.player(video.id)) },
                )
            }
            composable(VexoRoutes.SETTINGS) {
                SettingsScreen(
                    container = container,
                    updateViewModel = updateViewModel,
                    onBack = { navController.popBackStack() },
                    onLogin = { navController.navigate(VexoRoutes.LOGIN) },
                )
            }
            composable(VexoRoutes.LOGIN) {
                LoginScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = VexoRoutes.PLAYER,
                arguments = listOf(navArgument("videoId") { type = NavType.StringType }),
            ) { entry ->
                val videoId = entry.arguments?.getString("videoId").orEmpty()
                PlayerScreen(
                    container = container,
                    videoId = videoId,
                    onBack = { navController.popBackStack() },
                    onEnterPictureInPicture = onEnterPictureInPicture,
                    onVideoClick = { video ->
                        navController.navigate(VexoRoutes.player(video.id)) {
                            popUpTo(VexoRoutes.PLAYER) { inclusive = true }
                        }
                    },
                    onChannelClick = { url -> navController.navigate(VexoRoutes.channel(url)) },
                )
            }
            composable(
                route = VexoRoutes.CHANNEL,
                arguments = listOf(navArgument("channelUrl") { type = NavType.StringType }),
            ) { entry ->
                val channelUrl = Uri.decode(entry.arguments?.getString("channelUrl").orEmpty())
                ChannelScreen(
                    container = container,
                    channelUrl = channelUrl,
                    onBack = { navController.popBackStack() },
                    onVideoClick = { video -> navController.navigate(VexoRoutes.player(video.id)) },
                )
            }
        }
        }
    }

        if (!inPictureInPicture) {
            UpdatePrompt(
                viewModel = updateViewModel,
                onOpenRelease = { releaseUrl ->
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(releaseUrl))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                },
            )
        } else {
            PictureInPicturePlayer(container)
        }
        }
    }
}

@Composable
private fun IncognitoStrip() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.VisibilityOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Incógnito · actividad local desactivada",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun PictureInPicturePlayer(container: AppContainer) {
    val playback by container.playbackConnection.state.collectAsState()
    val controller = if (playback.connected) container.playbackConnection.mediaController else null
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (controller != null) {
            PlayerSurface(player = controller, modifier = Modifier.fillMaxSize())
        }
    }
}
