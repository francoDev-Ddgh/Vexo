package io.github.francodev_ddgh.vexo.ui.player

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.extractor.AudioTrackOption
import io.github.francodev_ddgh.vexo.extractor.VideoSummary
import io.github.francodev_ddgh.vexo.playback.PlaybackConnection
import io.github.francodev_ddgh.vexo.playback.PlayerUiState
import io.github.francodev_ddgh.vexo.ui.components.EmptyState
import io.github.francodev_ddgh.vexo.ui.components.ErrorRow
import io.github.francodev_ddgh.vexo.ui.components.SectionTitle
import io.github.francodev_ddgh.vexo.ui.components.VexoAsyncImage
import io.github.francodev_ddgh.vexo.ui.components.VideoCard
import io.github.francodev_ddgh.vexo.ui.util.formatCount
import io.github.francodev_ddgh.vexo.ui.util.formatPosition
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class PlayerSheet { QUALITY, LANGUAGE, SPEED, QUEUE, SAVE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    container: AppContainer,
    videoId: String,
    onBack: () -> Unit,
    onEnterPictureInPicture: () -> Unit,
    onVideoClick: (VideoSummary) -> Unit,
    onChannelClick: (String) -> Unit,
) {
    val factory = remember(videoId) {
        viewModelFactory {
            initializer { PlayerViewModel(container, videoId) }
        }
    }
    val viewModel: PlayerViewModel = viewModel(key = "player-$videoId", factory = factory)
    val state by viewModel.state.collectAsState()
    val playback by container.playbackConnection.state.collectAsState()
    val connection = container.playbackConnection
    val controller = if (playback.connected) connection.mediaController else null

    var sheet by remember { mutableStateOf<PlayerSheet?>(null) }
    var autoplay by remember { mutableStateOf(container.playbackPreferences.autoplay) }
    var audioOnly by remember { mutableStateOf(container.playbackPreferences.audioOnly) }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dragOffset = remember { Animatable(0f) }
    val maxDragPx = with(density) { 220.dp.toPx() }
    val thresholdPx = with(density) { 110.dp.toPx() }
    val dragState = rememberDraggableState { delta ->
        scope.launch {
            dragOffset.snapTo((dragOffset.value + delta).coerceIn(0f, maxDragPx))
        }
    }

    BackHandler(enabled = fullscreen) { fullscreen = false }

    Column(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .offset { IntOffset(0, dragOffset.value.roundToInt()) }
                .graphicsLayer {
                    val progress = (dragOffset.value / thresholdPx).coerceIn(0f, 1f)
                    scaleX = 1f - 0.22f * progress
                    scaleY = 1f - 0.22f * progress
                    alpha = 1f - 0.35f * progress
                }
                .draggable(
                    state = dragState,
                    orientation = Orientation.Vertical,
                    onDragStopped = {
                        if (dragOffset.value > thresholdPx) {
                            dragOffset.animateTo(maxDragPx, tween(160))
                            if (fullscreen) {
                                fullscreen = false
                                dragOffset.snapTo(0f)
                            } else {
                                onBack()
                            }
                        } else {
                            dragOffset.animateTo(0f, spring())
                        }
                    },
                ),
        ) {
            PlayerVideoArea(
                controller = controller,
                playback = playback,
                title = state.details?.title,
                durationMs = state.details?.durationMs ?: 0L,
                loading = state.loading || !playback.connected,
                onBack = { if (fullscreen) fullscreen = false else onBack() },
                onEnterPictureInPicture = onEnterPictureInPicture,
                onTogglePlayPause = connection::togglePlayPause,
                onSeek = connection::seekTo,
                onSeekBy = connection::seekBy,
                onPrevious = connection::skipPrevious,
                onNext = connection::skipNext,
                onQualityClick = { sheet = PlayerSheet.QUALITY },
                onLanguageClick = { sheet = PlayerSheet.LANGUAGE },
                onSpeedClick = { sheet = PlayerSheet.SPEED },
                onQueueClick = { sheet = PlayerSheet.QUEUE },
                fullscreen = fullscreen,
                onToggleFullscreen = { fullscreen = !fullscreen },
            )
        }

        if (!fullscreen) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                state.error?.let { error ->
                    item { ErrorRow(error, onRetry = { viewModel.load(videoId) }) }
                }

                state.details?.let { details ->
                    item {
                        Text(
                            text = details.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    item {
                        Text(
                            text = listOfNotNull(
                                details.viewCount?.let { "${formatCount(it)} vistas" },
                                details.uploadDateText,
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            VexoAsyncImage(
                                url = details.channelAvatarUrl,
                                contentDescription = details.channelName,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = details.channelName,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { details.channelUrl?.let(onChannelClick) },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (state.subscribed) {
                                OutlinedButton(
                                    onClick = viewModel::toggleSubscription,
                                    shape = CircleShape,
                                ) { Text("Suscrito") }
                            } else {
                                Button(
                                    onClick = viewModel::toggleSubscription,
                                    shape = CircleShape,
                                ) { Text("Suscribirse") }
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ActionPill(
                                icon = Icons.Outlined.ThumbUp,
                                label = if (state.liked) "Te gusta" else "Me gusta",
                                selected = state.liked,
                                onClick = viewModel::toggleLike,
                            )
                            ActionPill(
                                icon = Icons.Outlined.ThumbDown,
                                label = if (state.disliked) "No te gusta" else "No me gusta",
                                selected = state.disliked,
                                onClick = viewModel::toggleDislike,
                            )
                            ActionPill(
                                icon = Icons.Outlined.Share,
                                label = "Compartir",
                                onClick = {
                                    val id = details.id
                                    val url = "https://www.youtube.com/watch?v=$id"
                                    context.startActivity(
                                        Intent.createChooser(
                                            Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, url)
                                            },
                                            "Compartir video",
                                        ),
                                    )
                                },
                            )
                            ActionPill(
                                icon = if (state.saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkAdd,
                                label = if (state.saved) "Guardado" else "Guardar",
                                selected = state.saved,
                                onClick = { sheet = PlayerSheet.SAVE },
                            )
                            ActionPill(
                                icon = Icons.Outlined.QueueMusic,
                                label = "Cola",
                                onClick = { sheet = PlayerSheet.QUEUE },
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = autoplay,
                            onClick = {
                                autoplay = !autoplay
                                container.playbackPreferences.autoplay = autoplay
                            },
                            label = { Text("Autoplay") },
                        )
                        FilterChip(
                            selected = audioOnly,
                            onClick = {
                                audioOnly = !audioOnly
                                container.playbackPreferences.audioOnly = audioOnly
                            },
                            label = { Text("Solo audio") },
                            leadingIcon = { Icon(Icons.Outlined.Headphones, contentDescription = null) },
                        )
                    }
                }

                state.message?.let { message ->
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = viewModel::clearMessage) { Text("Cerrar") }
                        }
                    }
                }

                item {
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RelatedMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.relatedMode == mode,
                                onClick = { viewModel.loadRelated(mode) },
                                label = { Text(mode.label) },
                            )
                        }
                    }
                }

                if (state.relatedLoading) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(Modifier.size(24.dp))
                        }
                    }
                }

                items(state.related, key = { "related-${it.id}" }) { video ->
                    VideoCard(video = video, onClick = { onVideoClick(video) })
                }
            }
        }
    }

    sheet?.let { current ->
        PlayerSheetContent(
            sheet = current,
            state = state,
            playback = playback,
            connection = connection,
            viewModel = viewModel,
            onDismiss = { sheet = null },
        )
    }
}

@Composable
private fun ActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerSheetContent(
    sheet: PlayerSheet,
    state: PlayerScreenState,
    playback: PlayerUiState,
    connection: PlaybackConnection,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.padding(bottom = 28.dp)) {
            when (sheet) {
                PlayerSheet.QUALITY -> QualitySheet(state, viewModel, onDismiss)
                PlayerSheet.LANGUAGE -> LanguageSheet(state, viewModel, onDismiss)
                PlayerSheet.SPEED -> SpeedSheet(playback.speed, viewModel, onDismiss)
                PlayerSheet.QUEUE -> QueueSheet(playback, connection, onDismiss)
                PlayerSheet.SAVE -> SaveSheet(state, viewModel, onDismiss)
            }
        }
    }
}

@Composable
private fun QualitySheet(
    state: PlayerScreenState,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    SheetTitle("Calidad")
    SheetOption(
        label = "Auto (480p recomendado)",
        selected = state.selectedHeight == null,
        onClick = {
            viewModel.selectQuality(null)
            onDismiss()
        },
    )
    state.videoTracks
        .mapNotNull { it.height }
        .distinct()
        .sortedDescending()
        .forEach { height ->
            SheetOption(
                label = "${height}p",
                selected = state.selectedHeight == height,
                onClick = {
                    viewModel.selectQuality(height)
                    onDismiss()
                },
            )
        }
}

@Composable
private fun LanguageSheet(
    state: PlayerScreenState,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    SheetTitle("Idioma de audio")
    SheetOption(
        label = "Automático",
        selected = state.selectedLanguage == null,
        onClick = {
            viewModel.selectAudioLanguage(null)
            onDismiss()
        },
    )
    state.audioTracks
        .distinctBy { it.languageCode to it.label }
        .forEach { track: AudioTrackOption ->
            SheetOption(
                label = listOfNotNull(track.label, track.languageCode?.uppercase()).joinToString(" · "),
                selected = state.selectedLanguage == track.languageCode,
                onClick = {
                    viewModel.selectAudioLanguage(track.languageCode)
                    onDismiss()
                },
            )
        }
    if (state.audioTracks.isEmpty()) {
        Text(
            text = "Este video no expone pistas de audio separadas.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun SpeedSheet(
    currentSpeed: Float,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    SheetTitle("Velocidad")
    listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { speed ->
        SheetOption(
            label = "${speed}x",
            selected = kotlin.math.abs(currentSpeed - speed) < 0.01f,
            onClick = {
                viewModel.selectSpeed(speed)
                onDismiss()
            },
        )
    }
}

@Composable
private fun SaveSheet(
    state: PlayerScreenState,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    val playlists by viewModel.playlists.collectAsState(initial = emptyList())
    var newName by remember { mutableStateOf("") }

    SheetTitle("Guardar")
    SheetOption(
        label = if (state.saved) "Guardados" else "Añadir a Guardados",
        selected = state.saved,
        onClick = viewModel::toggleSaved,
    )
    playlists.forEach { playlist ->
        SheetOption(
            label = playlist.name,
            selected = false,
            onClick = {
                viewModel.addToPlaylist(playlist.id)
                onDismiss()
            },
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = newName,
            onValueChange = { newName = it },
            label = { Text("Nueva lista") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = {
                viewModel.createPlaylist(newName)
                newName = ""
            },
            enabled = newName.isNotBlank(),
        ) { Text("Crear") }
    }
}

@Composable
private fun QueueSheet(
    playback: PlayerUiState,
    connection: PlaybackConnection,
    onDismiss: () -> Unit,
) {
    SheetTitle("Cola de reproducción")
    if (playback.queue.isEmpty()) {
        Text(
            text = "La cola está vacía.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        )
        return
    }
    LazyColumn(Modifier.heightIn(max = 420.dp)) {
        items(playback.queue, key = { it.index }) { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        connection.playQueueIndex(item.index)
                        onDismiss()
                    }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = item.title.ifBlank { item.mediaId },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (item.index == playback.currentIndex) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                if (item.index != playback.currentIndex) {
                    TextButton(onClick = { connection.removeQueueIndex(item.index) }) {
                        Text("Quitar")
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
    )
}

@Composable
private fun SheetOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
