package io.github.francodev_ddgh.vexo.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.francodev_ddgh.vexo.data.db.entity.HistoryEntity
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.di.VexoViewModelFactory
import io.github.francodev_ddgh.vexo.extractor.VideoSummary
import io.github.francodev_ddgh.vexo.ui.components.EmptyState
import io.github.francodev_ddgh.vexo.ui.components.VideoListItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val historyPaused by viewModel.historyPaused.collectAsState()
    val searchPaused by viewModel.searchPaused.collectAsState()

    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tab = LibraryTab.entries[tabIndex]
    var message by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<String?>(null) }
    var pendingImportTab by remember { mutableStateOf<LibraryTab?>(null) }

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
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (text == null) {
                    message = "No se pudo leer el respaldo."
                } else if (pendingImportTab == null ||
                    container.backupRepository.peekList(text) != pendingImportTab?.backupList
                ) {
                    message = "El archivo corresponde a otra lista."
                } else {
                    viewModel.importList(text) { result ->
                        message = if (result.blockedByIncognito) {
                            "Desactiva incógnito para importar."
                        } else {
                            "Importados ${result.imported} elementos."
                        }
                    }
                }
                pendingImportTab = null
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tabIndex) {
            LibraryTab.entries.forEachIndexed { index, item ->
                Tab(
                    selected = tabIndex == index,
                    onClick = { tabIndex = index },
                    text = { Text(item.label) },
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = historyPaused,
                onClick = { viewModel.setHistoryPaused(!historyPaused) },
                label = { Text(if (historyPaused) "Historial en pausa" else "Pausar historial") },
            )
            FilterChip(
                selected = searchPaused,
                onClick = { viewModel.setSearchPaused(!searchPaused) },
                label = { Text(if (searchPaused) "Búsquedas en pausa" else "Pausar búsquedas") },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Text(
                text = tab.label,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    viewModel.export(tab) { json ->
                        pendingExport = json
                        exportLauncher.launch("vexo-${tab.name.lowercase()}.json")
                    }
                },
            ) {
                Icon(Icons.Outlined.FileDownload, contentDescription = "Exportar ${tab.label}")
            }
            IconButton(
                onClick = {
                    pendingImportTab = tab
                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                },
            ) {
                Icon(Icons.Outlined.FileUpload, contentDescription = "Importar ${tab.label}")
            }
            IconButton(onClick = { confirmClear = true }) {
                Icon(Icons.Outlined.Delete, contentDescription = "Borrar ${tab.label}")
            }
        }

        message?.let { text ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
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
            when (tab) {
                LibraryTab.HISTORY -> HistoryList(
                    history = history,
                    onVideoClick = onVideoClick,
                    onDelete = viewModel::deleteHistory,
                )

                LibraryTab.LIKES -> SimpleVideoList(
                    items = likes.map {
                        VideoSummary(it.videoId, it.title, it.channelName, null, null, it.thumbnailUrl, it.durationMs)
                    },
                    emptyTitle = "Sin likes",
                    emptyBody = "Los videos que te gusten aparecerán aquí.",
                    onVideoClick = onVideoClick,
                )

                LibraryTab.DISLIKES -> SimpleVideoList(
                    items = dislikes.map {
                        VideoSummary(it.videoId, it.title, it.channelName, null, null, it.thumbnailUrl, it.durationMs)
                    },
                    emptyTitle = "Sin dislikes",
                    emptyBody = "Los videos que no te gusten aparecerán aquí.",
                    onVideoClick = onVideoClick,
                )
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Borrar ${tab.label.lowercase()}") },
            text = { Text("Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clear(tab)
                        confirmClear = false
                        message = "${tab.label} borrado."
                    },
                ) { Text("Borrar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun HistoryList(
    history: List<HistoryEntity>,
    onVideoClick: (VideoSummary) -> Unit,
    onDelete: (String) -> Unit,
) {
    if (history.isEmpty()) {
        EmptyState(
            title = "Sin historial",
            body = "Los videos que veas aparecerán aquí si el historial no está en pausa.",
        )
        return
    }
    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        items(history, key = { it.videoId }) { item ->
            VideoListItem(
                video = VideoSummary(
                    id = item.videoId,
                    title = item.title,
                    channelName = item.channelName,
                    channelId = null,
                    channelUrl = null,
                    thumbnailUrl = item.thumbnailUrl,
                    durationMs = item.durationMs,
                ),
                onClick = {
                    onVideoClick(
                        VideoSummary(
                            item.videoId,
                            item.title,
                            item.channelName,
                            null,
                            null,
                            item.thumbnailUrl,
                            item.durationMs,
                        ),
                    )
                },
                trailing = {
                    IconButton(onClick = { onDelete(item.videoId) }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Eliminar del historial")
                    }
                },
            )
        }
    }
}

@Composable
private fun SimpleVideoList(
    items: List<VideoSummary>,
    emptyTitle: String,
    emptyBody: String,
    onVideoClick: (VideoSummary) -> Unit,
) {
    if (items.isEmpty()) {
        EmptyState(title = emptyTitle, body = emptyBody)
        return
    }
    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        items(items, key = { it.id }) { video ->
            VideoListItem(video = video, onClick = { onVideoClick(video) })
        }
    }
}
