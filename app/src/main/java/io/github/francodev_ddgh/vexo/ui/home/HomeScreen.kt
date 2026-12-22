package io.github.francodev_ddgh.vexo.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.di.VexoViewModelFactory
import io.github.francodev_ddgh.vexo.extractor.VideoSummary
import io.github.francodev_ddgh.vexo.ui.components.EmptyState
import io.github.francodev_ddgh.vexo.ui.components.ErrorRow
import io.github.francodev_ddgh.vexo.ui.components.LoadingRow
import io.github.francodev_ddgh.vexo.ui.components.VideoCard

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
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
            actions = {
                IconButton(onClick = viewModel::toggleIncognito) {
                    Icon(
                        imageVector = if (incognito) {
                            Icons.Outlined.VisibilityOff
                        } else {
                            Icons.Outlined.Visibility
                        },
                        contentDescription = if (incognito) {
                            "Desactivar incógnito"
                        } else {
                            "Activar incógnito"
                        },
                        tint = if (incognito) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
                IconButton(onClick = onSettingsClick) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Ajustes")
                }
            },
        )

        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Inicio") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Tendencias") })
        }

        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.weight(1f),
        ) {
            if (tab == 0) {
                FeedContent(
                    state = state,
                    onVideoClick = onVideoClick,
                    onLoadMore = viewModel::loadMore,
                    onRetry = viewModel::refresh,
                )
            } else {
                TrendingContent(
                    state = state,
                    onVideoClick = onVideoClick,
                    onRetry = viewModel::refresh,
                )
            }
        }
    }
}

@Composable
private fun FeedContent(
    state: HomeUiState,
    onVideoClick: (VideoSummary) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    when {
        state.feedLoading && state.feed.isEmpty() -> LoadingRow()
        state.feedError != null && state.feed.isEmpty() -> ErrorRow(state.feedError, onRetry)
        state.feed.isEmpty() -> EmptyState(
            title = "Sin recomendaciones",
            body = "Desliza para actualizar o inténtalo de nuevo.",
        )

        else -> {
            val listState = rememberLazyListState()
            val shouldLoadMore by remember {
                derivedStateOf {
                    val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                    lastVisible >= state.feed.size - 3
                }
            }
            LaunchedEffect(shouldLoadMore, state.feed.size) {
                if (shouldLoadMore) onLoadMore()
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(state.feed, key = { it.id }) { video ->
                    VideoCard(video = video, onClick = { onVideoClick(video) })
                }
                if (state.loadingMore) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(Modifier.padding(8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendingContent(
    state: HomeUiState,
    onVideoClick: (VideoSummary) -> Unit,
    onRetry: () -> Unit,
) {
    when {
        state.trendingLoading && state.trending.isEmpty() -> LoadingRow()
        state.trendingError != null && state.trending.isEmpty() -> ErrorRow(state.trendingError, onRetry)
        state.trending.isEmpty() -> EmptyState(
            title = "Sin tendencias",
            body = "No hay resultados disponibles en este momento.",
        )

        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(state.trending, key = { "trending-${it.id}" }) { video ->
                VideoCard(video = video, onClick = { onVideoClick(video) })
            }
        }
    }
}
