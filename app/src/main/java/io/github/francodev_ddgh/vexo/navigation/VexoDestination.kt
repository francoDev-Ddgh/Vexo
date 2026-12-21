package io.github.francodev_ddgh.vexo.navigation

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.ui.graphics.vector.ImageVector

sealed class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    data object Home : TopLevelDestination("home", "Inicio", Icons.Outlined.Home)
    data object Search : TopLevelDestination("search", "Buscar", Icons.Outlined.Search)
    data object Downloads : TopLevelDestination("downloads", "Descargas", Icons.Outlined.Download)
    data object Library : TopLevelDestination("library", "Biblioteca", Icons.Outlined.VideoLibrary)

    companion object {
        val entries = listOf(Home, Search, Downloads, Library)
    }
}

object VexoRoutes {
    const val SETTINGS = "settings"
    const val LOGIN = "login"
    const val PLAYER = "player/{videoId}"
    const val CHANNEL = "channel/{channelUrl}"

    fun player(videoId: String): String = "player/${Uri.encode(videoId)}"
    fun channel(channelUrl: String): String = "channel/${Uri.encode(channelUrl)}"
}
