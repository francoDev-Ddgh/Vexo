package io.github.francodev_ddgh.vexo.ui.library

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.francodev_ddgh.vexo.data.backup.BackupList
import io.github.francodev_ddgh.vexo.data.db.entity.PlaylistEntity
import io.github.francodev_ddgh.vexo.data.db.entity.SavedEntity
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.di.VexoViewModelFactory
import io.github.francodev_ddgh.vexo.extractor.VideoSummary
import io.github.francodev_ddgh.vexo.ui.components.EmptyState
import io.github.francodev_ddgh.vexo.ui.components.SectionTitle
import io.github.francodev_ddgh.vexo.ui.components.VideoCard
import io.github.francodev_ddgh.vexo.ui.components.VideoListItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    container: AppContainer,
    onVideoClick: (VideoSummary) -> Unit,
) {
    val factory = remember(container) { VexoViewModelFactory(container) }
    val viewModel: LibraryViewModel = viewModel(factory = factory)
    val history by viewModel.history.collectAsState(initial = emptyList())
    val likes by viewModel.likes.collectAsState(initial = emptyList())
    val dislikes by viewModel.dislikes.collectAsState(initial = emptyList())
    val saved by viewModel.saved.collectAsState(initial = emptyList())
    val playlists by viewModel.playlists.collectAsState(initial = emptyList())
    val historyPaused by viewModel.historyPaused.collectAsState()
    val searchPaused by viewModel.searchPaused.collectAsState()

    var detail by remember { mutableStateOf<LibrarySection?>(null) }
    var selectedPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var optionsExpanded by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf<LibrarySection?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var pendingExport by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<BackupList?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val content = pendingExport
        if (uri != null && content != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            output.write(content.toByteArray(Charsets.UTF_8))
                        } ?: error("sin salida")
                    }.isSuccess
                }
                message = if (ok) "Respaldo exportado." else "No se pudo exportar el respaldo."
                pendingExport = null
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val expected = pendingImport
        if (uri != null && expected != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)
                            ?.bufferedReader()
                            ?.use { it.readText() }
                    }.getOrNull()
                }
                if (text == null) {
                    message = "No se pudo leer el respaldo."
                } else if (container.backupRepository.peekList(text) != expected) {
                    message = "El archivo corresponde a otra lista."
                } else {
                    viewModel.import(text) { result ->
                        message = if (result.blockedByIncognito) {
                            "Desactiva incógnito para importar."
                        } else {
                            "Importados ${result.imported} elementos."
                        }
                    }
                }
                pendingImport = null
            }
        }
    }

    BackHandler(enabled = detail != null) {
        if (selectedPlaylist != null) selectedPlaylist = null else detail = null
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = selectedPlaylist?.name ?: detail?.label ?: "Tú",
                    fontWeight = FontWeight.SemiBold,
                )
            },
            windowInsets = WindowInsets(0, 0, 0, 0),
            navigationIcon = {
                if (detail != null) {
                    IconButton(
                        onClick = {
                            if (selectedPlaylist != null) selectedPlaylist = null else detail = null
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Volver")
                    }
                }
            },
            actions = {
                IconButton(onClick = { optionsExpanded = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Opciones")
                }
                DropdownMenu(
                    expanded = optionsExpanded,
                    onDismissRequest = { optionsExpanded = false },
                ) {
                    if (detail == null) {
                        DropdownMenuItem(
                            text = { Text(if (historyPaused) "Reanudar historial" else "Pausar historial") },
                            onClick = {
                                viewModel.setHistoryPaused(!historyPaused)
                                optionsExpanded = false
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(if (searchPaused) "Reanudar búsquedas" else "Pausar búsquedas")
                            },
                            onClick = {
                                viewModel.setSearchPaused(!searchPaused)
                                optionsExpanded = false
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Borrar historial") },
                            onClick = {
                                confirmClear = LibrarySection.HISTORY
                                optionsExpanded = false
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Borrar búsquedas") },
                            onClick = {
                                viewModel.clearSearchHistory()
                                message = "Búsquedas borradas."
                                optionsExpanded = false
                            },
                        )
                    } else {
                        val section = detail!!
                        val backupList = section.backupList
                        if (backupList != null) {
                            DropdownMenuItem(
                                text = { Text("Exportar ${section.label.lowercase()}") },
                                onClick = {
                                    viewModel.export(backupList) { json ->
                                        pendingExport = json
                                        exportLauncher.launch(
                                            "vexo-${backupList.name.lowercase()}.json",
                                        )
                                    }
                                    optionsExpanded = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Importar ${section.label.lowercase()}") },
                                onClick = {
                                    pendingImport = backupList
                                    importLauncher.launch(
                                        arrayOf("application/json", "text/plain"),
                                    )
                                    optionsExpanded = false
                                },
                            )
                        }
                        if (section == LibrarySection.HISTORY) {
                            DropdownMenuItem(
                                text = {
                                    Text(if (historyPaused) "Reanudar historial" else "Pausar historial")
                                },
                                onClick = {
                                    viewModel.setHistoryPaused(!historyPaused)
                                    optionsExpanded = false
                                },
                            )
                        }
                        if (section == LibrarySection.PLAYLISTS) {
                            DropdownMenuItem(
                                text = { Text("Crear lista") },
                                onClick = {
                                    showCreatePlaylist = true
                                    optionsExpanded = false
                                },
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Borrar ${section.label.lowercase()}") },
                                onClick = {
                                    confirmClear = section
                                    optionsExpanded = false
                                },
                            )
                        }
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
        )

        message?.let { text ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { message = null }) { Text("Cerrar") }
            }
        }

        Box(Modifier.weight(1f)) {
            if (detail == null) {
                LibraryHome(
                    history = history,
                    likesCount = likes.size,
                    dislikesCount = dislikes.size,
                    playlistsCount = playlists.size,
                    savedCount = saved.size,
                    onVideoClick = onVideoClick,
                    onSectionClick = { detail = it },
                )
            } else {
                LibraryDetail(
                    section = detail!!,
                    selectedPlaylist = selectedPlaylist,
                    history = history,
                    likes = likes,
                    dislikes = dislikes,
                    saved = saved,
                    playlists = playlists,
                    viewModel = viewModel,
                    onVideoClick = onVideoClick,
                    onPlaylistClick = { selectedPlaylist = it },
                    onDeletePlaylist = { playlist ->
                        viewModel.deletePlaylist(playlist.id)
                        if (selectedPlaylist?.id == playlist.id) selectedPlaylist = null
                    },
                )
            }
        }
    }

    if (confirmClear != null) {
        val section = confirmClear!!
        AlertDialog(
            onDismissRequest = { confirmClear = null },
            title = { Text("Borrar ${section.label.lowercase()}") },
            text = { Text("Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clear(section)
                        confirmClear = null
                        message = "${section.label} borrado."
                    },
                ) { Text("Borrar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = null }) { Text("Cancelar") }
            },
        )
    }

    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            title = { Text("Nueva lista") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createPlaylist(newPlaylistName)
                        newPlaylistName = ""
                        showCreatePlaylist = false
                    },
                    enabled = newPlaylistName.isNotBlank(),
                ) { Text("Crear") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun LibraryHome(
    history: List<io.github.francodev_ddgh.vexo.data.db.entity.HistoryEntity>,
    likesCount: Int,
    dislikesCount: Int,
    playlistsCount: Int,
    savedCount: Int,
    onVideoClick: (VideoSummary) -> Unit,
    onSectionClick: (LibrarySection) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionTitle("Historial", Modifier.weight(1f))
                TextButton(onClick = { onSectionClick(LibrarySection.HISTORY) }) {
                    Text("Ver todo")
                }
            }
        }
        item {
            if (history.isEmpty()) {
                Text(
                    text = "Aún no hay videos en el historial.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(history.take(12), key = { it.videoId }) { item ->
                        val video = item.toVideoSummary()
                        VideoCard(
                            video = video,
                            onClick = { onVideoClick(video) },
                            modifier = Modifier.width(190.dp),
                        )
                    }
                }
            }
        }
        item {
            SectionTitle(
                "Tu biblioteca",
                Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
            )
        }
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LibraryShortcut(
                        icon = Icons.Outlined.ThumbUp,
                        label = "Me gusta",
                        count = likesCount,
                        modifier = Modifier.weight(1f),
                        onClick = { onSectionClick(LibrarySection.LIKES) },
                    )
                    LibraryShortcut(
                        icon = Icons.Outlined.ThumbDown,
                        label = "No me gusta",
                        count = dislikesCount,
                        modifier = Modifier.weight(1f),
                        onClick = { onSectionClick(LibrarySection.DISLIKES) },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LibraryShortcut(
                        icon = Icons.Outlined.PlaylistPlay,
                        label = "Listas",
                        count = playlistsCount,
                        modifier = Modifier.weight(1f),
                        onClick = { onSectionClick(LibrarySection.PLAYLISTS) },
                    )
                    LibraryShortcut(
                        icon = Icons.Outlined.Bookmark,
                        label = "Guardados",
                        count = savedCount,
                        modifier = Modifier.weight(1f),
                        onClick = { onSectionClick(LibrarySection.SAVED) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryShortcut(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(Modifier.padding(14.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(10.dp))
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(
                text = if (count == 1) "1 elemento" else "$count elementos",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LibraryDetail(
    section: LibrarySection,
    selectedPlaylist: PlaylistEntity?,
    history: List<io.github.francodev_ddgh.vexo.data.db.entity.HistoryEntity>,
    likes: List<io.github.francodev_ddgh.vexo.data.db.entity.LikeEntity>,
    dislikes: List<io.github.francodev_ddgh.vexo.data.db.entity.DislikeEntity>,
    saved: List<SavedEntity>,
    playlists: List<PlaylistEntity>,
    viewModel: LibraryViewModel,
    onVideoClick: (VideoSummary) -> Unit,
    onPlaylistClick: (PlaylistEntity) -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
) {
    if (section == LibrarySection.PLAYLISTS) {
        if (selectedPlaylist == null) {
            if (playlists.isEmpty()) {
                EmptyState(
                    title = "Sin listas",
                    body = "Crea una lista desde el menú de opciones.",
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(playlists, key = { it.id }) { playlist ->
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPlaylistClick(playlist) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Outlined.PlaylistPlay,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(onClick = { onDeletePlaylist(playlist) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Borrar lista")
                                }
                            }
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }
        } else {
            PlaylistVideos(
                playlist = selectedPlaylist,
                viewModel = viewModel,
                onVideoClick = onVideoClick,
            )
        }
        return
    }

    val videos: List<VideoSummary> = when (section) {
        LibrarySection.HISTORY -> history.map { it.toVideoSummary() }
        LibrarySection.LIKES -> likes.map {
            VideoSummary(it.videoId, it.title, it.channelName, null, null, it.thumbnailUrl, it.durationMs)
        }

        LibrarySection.DISLIKES -> dislikes.map {
            VideoSummary(it.videoId, it.title, it.channelName, null, null, it.thumbnailUrl, it.durationMs)
        }

        LibrarySection.SAVED -> saved.map {
            VideoSummary(it.videoId, it.title, it.channelName, null, null, it.thumbnailUrl, it.durationMs)
        }

        LibrarySection.PLAYLISTS -> emptyList()
    }

    if (videos.isEmpty()) {
        EmptyState(
            title = "Sin elementos",
            body = "Esta lista está vacía.",
        )
    } else {
        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            items(videos, key = { it.id }) { video ->
                VideoListItem(video = video, onClick = { onVideoClick(video) })
            }
        }
    }
}

@Composable
private fun PlaylistVideos(
    playlist: PlaylistEntity,
    viewModel: LibraryViewModel,
    onVideoClick: (VideoSummary) -> Unit,
) {
    val videos by remember(playlist.id) { viewModel.playlistVideos(playlist.id) }
        .collectAsState(initial = emptyList())

    if (videos.isEmpty()) {
        EmptyState(
            title = "Lista vacía",
            body = "Añade videos desde el reproductor con el botón Guardar.",
        )
        return
    }
    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        items(videos, key = { it.videoId }) { item ->
            val video = VideoSummary(
                item.videoId,
                item.title,
                item.channelName,
                null,
                null,
                item.thumbnailUrl,
                item.durationMs,
            )
            VideoListItem(
                video = video,
                onClick = { onVideoClick(video) },
                trailing = {
                    IconButton(
                        onClick = { viewModel.removeFromPlaylist(playlist.id, item.videoId) },
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Quitar de la lista")
                    }
                },
            )
        }
    }
}

private fun io.github.francodev_ddgh.vexo.data.db.entity.HistoryEntity.toVideoSummary(): VideoSummary =
    VideoSummary(
        id = videoId,
        title = title,
        channelName = channelName,
        channelId = null,
        channelUrl = null,
        thumbnailUrl = thumbnailUrl,
        durationMs = durationMs,
    )
