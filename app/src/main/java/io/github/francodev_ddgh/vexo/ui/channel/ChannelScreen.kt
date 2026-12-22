package io.github.francodev_ddgh.vexo.ui.channel

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.francodev_ddgh.vexo.data.db.entity.SubscriptionEntity
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.extractor.ChannelPage
import io.github.francodev_ddgh.vexo.extractor.VideoSummary
import io.github.francodev_ddgh.vexo.ui.components.EmptyState
import io.github.francodev_ddgh.vexo.ui.components.ErrorRow
import io.github.francodev_ddgh.vexo.ui.components.LoadingRow
import io.github.francodev_ddgh.vexo.ui.components.VexoAsyncImage
import io.github.francodev_ddgh.vexo.ui.components.VideoCard
import io.github.francodev_ddgh.vexo.ui.util.formatCount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelScreen(
    container: AppContainer,
    channelUrl: String,
    onBack: () -> Unit,
    onVideoClick: (VideoSummary) -> Unit,
) {
    var page by remember(channelUrl) { mutableStateOf<ChannelPage?>(null) }
    var loading by remember(channelUrl) { mutableStateOf(true) }
    var loadingMore by remember(channelUrl) { mutableStateOf(false) }
    var error by remember(channelUrl) { mutableStateOf<String?>(null) }
    var subscribed by remember(channelUrl) { mutableStateOf(false) }
    var message by remember(channelUrl) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(channelUrl) {
        loading = true
        error = null
        try {
            val loaded = container.streamProvider.channel(channelUrl)
            page = loaded
            subscribed = container.libraryRepository.findSubscription(loaded.channel.id) != null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            error = "No se pudo cargar el canal."
        } finally {
            loading = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(page?.channel?.name ?: "Canal", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            windowInsets = WindowInsets(0, 0, 0, 0),
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Volver")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
        )

        when {
            loading -> LoadingRow()
            error != null -> ErrorRow(error!!)
            page == null -> EmptyState("Canal vacío", "No hay información disponible.")
            else -> {
                val channelPage = page!!
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            VexoAsyncImage(
                                url = channelPage.channel.avatarUrl,
                                contentDescription = channelPage.channel.name,
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = channelPage.channel.name,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = listOfNotNull(
                                    channelPage.channel.subscriberCount?.let {
                                        "${formatCount(it)} suscriptores"
                                    },
                                    channelPage.channel.description?.takeIf { it.isNotBlank() },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(10.dp))
                            if (subscribed) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            if (container.incognito.isEnabled) {
                                                message = "No disponible en modo incógnito."
                                            } else {
                                                container.libraryRepository.toggleSubscription(
                                                    SubscriptionEntity(
                                                        channelId = channelPage.channel.id,
                                                        channelUrl = channelPage.channel.url,
                                                        name = channelPage.channel.name,
                                                        avatarUrl = channelPage.channel.avatarUrl,
                                                        subscribedAt = System.currentTimeMillis(),
                                                    ),
                                                )
                                                subscribed = false
                                            }
                                        }
                                    },
                                ) { Text("Suscrito") }
                            } else {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            if (container.incognito.isEnabled) {
                                                message = "No disponible en modo incógnito."
                                            } else {
                                                container.libraryRepository.toggleSubscription(
                                                    SubscriptionEntity(
                                                        channelId = channelPage.channel.id,
                                                        channelUrl = channelPage.channel.url,
                                                        name = channelPage.channel.name,
                                                        avatarUrl = channelPage.channel.avatarUrl,
                                                        subscribedAt = System.currentTimeMillis(),
                                                    ),
                                                )
                                                subscribed = true
                                            }
                                        }
                                    },
                                ) { Text("Suscribirse") }
                            }
                            message?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    items(channelPage.videos, key = { it.id }) { video ->
                        VideoCard(video = video, onClick = { onVideoClick(video) })
                    }
                    if (channelPage.nextPageToken != null) {
                        item {
                            TextButton(
                                onClick = {
                                    if (loadingMore) return@TextButton
                                    loadingMore = true
                                    scope.launch {
                                        try {
                                            val next = container.streamProvider.channel(
                                                channelUrl,
                                                channelPage.nextPageToken,
                                            )
                                            page = channelPage.copy(
                                                videos = channelPage.videos + next.videos,
                                                nextPageToken = next.nextPageToken,
                                            )
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (_: Exception) {
                                            message = "No se pudo cargar más."
                                        } finally {
                                            loadingMore = false
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(if (loadingMore) "Cargando…" else "Cargar más") }
                        }
                    }
                }
            }
        }
    }
}
