package io.github.francodev_ddgh.vexo.ui.search

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.di.VexoViewModelFactory
import io.github.francodev_ddgh.vexo.extractor.ChannelSummary
import io.github.francodev_ddgh.vexo.extractor.PlaylistSummary
import io.github.francodev_ddgh.vexo.extractor.SearchKind
import io.github.francodev_ddgh.vexo.extractor.VideoSummary
import io.github.francodev_ddgh.vexo.ui.components.ChannelRow
import io.github.francodev_ddgh.vexo.ui.components.EmptyState
import io.github.francodev_ddgh.vexo.ui.components.ErrorRow
import io.github.francodev_ddgh.vexo.ui.components.LoadingRow
import io.github.francodev_ddgh.vexo.ui.components.VexoAsyncImage
import io.github.francodev_ddgh.vexo.ui.components.VideoCard

@Composable
fun SearchScreen(
    container: AppContainer,
    onVideoClick: (VideoSummary) -> Unit,
    onChannelClick: (String) -> Unit,
) {
    val factory = remember(container) { VexoViewModelFactory(container) }
    val viewModel: SearchViewModel = viewModel(factory = factory)
    val query by viewModel.query.collectAsState()
    val state by viewModel.state.collectAsState()
    val recent by viewModel.recentSearches.collectAsState(initial = emptyList())
    val incognito by viewModel.incognito.collectAsState()
    val searchPaused by viewModel.searchPaused.collectAsState()
    val keyboard = LocalSoftwareKeyboardController.current

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = viewModel::onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("Buscar en Vexo") },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Limpiar")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    viewModel.search()
                    keyboard?.hide()
                },
            ),
        )

        if (query.isBlank()) {
            RecentSearches(
                recent = recent.map { it.query },
                incognito = incognito,
                paused = searchPaused,
                onSelect = { viewModel.useSuggestion(it) },
                onDelete = viewModel::removeRecent,
                onClear = viewModel::clearRecent,
            )
        } else {
            if (state.suggestions.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.suggestions) { suggestion ->
                        AssistChip(
                            onClick = { viewModel.useSuggestion(suggestion) },
                            label = { Text(suggestion, maxLines = 1) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            if (state.results.videos.isNotEmpty() ||
                state.results.channels.isNotEmpty() ||
                state.results.playlists.isNotEmpty()
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SearchKind.entries.forEach { kind ->
                        item(kind.name) {
                            FilterChip(
                                selected = state.filter == kind,
                                onClick = { viewModel.setFilter(kind) },
                                label = {
                                    Text(
                                        when (kind) {
                                            SearchKind.ALL -> "Todo"
                                            SearchKind.VIDEOS -> "Videos"
                                            SearchKind.CHANNELS -> "Canales"
                                            SearchKind.PLAYLISTS -> "Listas"
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }

            Box(Modifier.weight(1f)) {
                when {
                    state.loading -> LoadingRow()
                    state.error != null -> ErrorRow(state.error!!)
                    !state.results.hasAny() -> EmptyState(
                        title = "Busca algo en Vexo",
                        body = "Encuentra videos, canales y listas sin anuncios.",
                    )

                    else -> SearchResults(
                        state = state,
                        onVideoClick = onVideoClick,
                        onChannelClick = onChannelClick,
                        onLoadMore = viewModel::loadMore,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentSearches(
    recent: List<String>,
    incognito: Boolean,
    paused: Boolean,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClear: () -> Unit,
) {
    if (incognito) {
        EmptyState(
            title = "Incógnito",
            body = "Las búsquedas de esta sesión no se guardan en el dispositivo.",
        )
        return
    }
    if (recent.isEmpty()) {
        EmptyState(
            title = "Sin búsquedas recientes",
            body = if (paused) {
                "El historial de búsquedas está en pausa."
            } else {
                "Tus búsquedas aparecerán aquí."
            },
        )
        return
    }
    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (paused) "Búsquedas recientes · en pausa" else "Búsquedas recientes",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClear) { Text("Borrar") }
            }
        }
        items(recent, key = { "recent-$it" }) { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(item) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(12.dp))
                Text(item, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = { onDelete(item) }) {
                    Icon(Icons.Filled.Close, contentDescription = "Eliminar búsqueda")
                }
            }
        }
    }
}

@Composable
private fun SearchResults(
    state: SearchUiState,
    onVideoClick: (VideoSummary) -> Unit,
    onChannelClick: (String) -> Unit,
    onLoadMore: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val showVideos = state.filter == SearchKind.ALL || state.filter == SearchKind.VIDEOS
        val showChannels = state.filter == SearchKind.ALL || state.filter == SearchKind.CHANNELS
        val showPlaylists = state.filter == SearchKind.ALL || state.filter == SearchKind.PLAYLISTS
        val hasVisible = (showVideos && state.results.videos.isNotEmpty()) ||
            (showChannels && state.results.channels.isNotEmpty()) ||
            (showPlaylists && state.results.playlists.isNotEmpty())

        if (!hasVisible) {
            item {
                EmptyState(
                    title = "Sin resultados en este filtro",
                    body = "Prueba con otro filtro o con otra búsqueda.",
                )
            }
        }

        if (showChannels) {
            items(state.results.channels, key = { "channel-${it.id}" }) { channel: ChannelSummary ->
                ChannelRow(channel = channel, onClick = { onChannelClick(channel.url) })
            }
        }
        if (showPlaylists) {
            items(state.results.playlists, key = { "playlist-${it.id}" }) { playlist: PlaylistSummary ->
                PlaylistRow(playlist)
            }
        }
        if (showVideos) {
            items(state.results.videos, key = { "video-${it.id}" }) { video: VideoSummary ->
                VideoCard(video = video, onClick = { onVideoClick(video) })
            }
        }
        if (state.hasMore) {
            item {
                TextButton(
                    onClick = onLoadMore,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.loadingMore,
                ) {
                    Text(if (state.loadingMore) "Cargando…" else "Cargar más")
                }
            }
        }
    }
}

@Composable
private fun PlaylistRow(playlist: PlaylistSummary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VexoAsyncImage(
            url = playlist.thumbnailUrl,
            contentDescription = playlist.name,
            modifier = Modifier
                .width(112.dp)
                .height(63.dp)
                .clip(RoundedCornerShape(14.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOfNotNull(
                    playlist.uploaderName,
                    playlist.itemCount?.let { "$it videos" },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun io.github.francodev_ddgh.vexo.extractor.SearchPage.hasAny(): Boolean =
    videos.isNotEmpty() || channels.isNotEmpty() || playlists.isNotEmpty()
