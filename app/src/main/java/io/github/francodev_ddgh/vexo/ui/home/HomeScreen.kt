package io.github.francodev_ddgh.vexo.ui.home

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.di.VexoViewModelFactory
import io.github.francodev_ddgh.vexo.extractor.ChannelSummary
import io.github.francodev_ddgh.vexo.extractor.VideoSummary
import io.github.francodev_ddgh.vexo.ui.components.ChannelRow
import io.github.francodev_ddgh.vexo.ui.components.EmptyState
import io.github.francodev_ddgh.vexo.ui.components.ErrorRow
import io.github.francodev_ddgh.vexo.ui.components.LoadingRow
import io.github.francodev_ddgh.vexo.ui.components.SectionTitle
import io.github.francodev_ddgh.vexo.ui.components.VexoAsyncImage
import io.github.francodev_ddgh.vexo.ui.components.VideoCard
import io.github.francodev_ddgh.vexo.ui.components.VideoListItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    onVideoClick: (VideoSummary) -> Unit,
    onChannelClick: (String) -> Unit,
    onSettingsClick: () -> Unit,
) {
    val factory = remember(container) { VexoViewModelFactory(container) }
    val viewModel: HomeViewModel = viewModel(factory = factory)
    val incognito by viewModel.incognito.collectAsState()
    val state by viewModel.state.collectAsState()
    val subscriptions by viewModel.subscriptions.collectAsState(initial = emptyList())
    val history by viewModel.history.collectAsState(initial = emptyList())
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = "Vexo",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
            actions = {
                IconButton(onClick = viewModel::toggleIncognito) {
                    Icon(
                        imageVector = if (incognito) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (incognito) "Desactivar incógnito" else "Activar incógnito",
                        tint = if (incognito) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(onClick = onSettingsClick) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Ajustes")
                }
            },
        )

        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Suscripciones") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Tendencias") })
        }

        Box(Modifier.weight(1f)) {
            if (tab == 0) {
                SubscriptionsTab(
                    subscriptions = subscriptions,
                    history = history,
                    incognito = incognito,
                    onChannelClick = onChannelClick,
                    onVideoClick = onVideoClick,
                )
            } else {
                TrendingTab(
                    videos = state.trending,
                    loading = state.loading,
                    error = state.error,
                    onVideoClick = onVideoClick,
                    onRetry = viewModel::refreshTrending,
                )
            }
        }
    }
}

@Composable
private fun SubscriptionsTab(
    subscriptions: List<io.github.francodev_ddgh.vexo.data.db.entity.SubscriptionEntity>,
    history: List<io.github.francodev_ddgh.vexo.data.db.entity.HistoryEntity>,
    incognito: Boolean,
    onChannelClick: (String) -> Unit,
    onVideoClick: (VideoSummary) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (subscriptions.isEmpty()) {
            item {
                EmptyState(
                    title = "Sin suscripciones locales",
                    body = "Suscríbete desde un canal o importa tus suscripciones de Google Takeout en Ajustes.",
                )
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(subscriptions, key = { it.channelId }) { subscription ->
                        Column(
                            modifier = Modifier
                                .width(68.dp)
                                .clickable { onChannelClick(subscription.channelUrl) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            VexoAsyncImage(
                                url = subscription.avatarUrl,
                                contentDescription = subscription.name,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = subscription.name,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
            item { SectionTitle("Tus canales") }
            items(subscriptions, key = { "row-${it.channelId}" }) { subscription ->
                ChannelRow(
                    channel = ChannelSummary(
                        id = subscription.channelId,
                        name = subscription.name,
                        url = subscription.channelUrl,
                        avatarUrl = subscription.avatarUrl,
                    ),
                    onClick = { onChannelClick(subscription.channelUrl) },
                )
            }
        }
        if (history.isNotEmpty() && !incognito) {
            item { SectionTitle("Actividad local") }
            items(history.take(10), key = { "history-${it.videoId}" }) { entry ->
                val summary = VideoSummary(
                    id = entry.videoId,
                    title = entry.title,
                    channelName = entry.channelName,
                    channelId = null,
                    channelUrl = null,
                    thumbnailUrl = entry.thumbnailUrl,
                    durationMs = entry.durationMs,
                )
                VideoListItem(video = summary, onClick = { onVideoClick(summary) })
            }
        }
    }
}

@Composable
private fun TrendingTab(
    videos: List<VideoSummary>,
    loading: Boolean,
    error: String?,
    onVideoClick: (VideoSummary) -> Unit,
    onRetry: () -> Unit,
) {
    when {
        loading && videos.isEmpty() -> LoadingRow()
        error != null && videos.isEmpty() -> ErrorRow(error, onRetry)
        videos.isEmpty() -> EmptyState(
            title = "Sin tendencias",
            body = "No hay resultados disponibles en este momento.",
        )

        else -> LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(videos, key = { it.id }) { video ->
                VideoCard(video = video, onClick = { onVideoClick(video) })
            }
        }
    }
}
