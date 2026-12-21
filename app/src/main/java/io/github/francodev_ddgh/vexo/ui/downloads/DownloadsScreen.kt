package io.github.francodev_ddgh.vexo.ui.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Reserved v1 seam. The full download manager (audio/video, queue, storage) is a v2 feature.
 */
interface DownloadFeature {
    val available: Boolean
    fun enqueue(request: DownloadRequest): DownloadResult
}

data class DownloadRequest(val videoId: String, val audioOnly: Boolean)

sealed interface DownloadResult {
    data object Unavailable : DownloadResult
    data object Queued : DownloadResult
    data class Rejected(val reason: String) : DownloadResult
}

object V2DownloadFeature : DownloadFeature {
    override val available = false
    override fun enqueue(request: DownloadRequest): DownloadResult = DownloadResult.Unavailable
}

@Composable
fun DownloadsScreen(feature: DownloadFeature = V2DownloadFeature) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = Icons.Outlined.Download,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = "Descargas en Vexo v2",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "El gestor de descargas de audio y video todavía no forma parte de Vexo v1. " +
                "La interfaz queda reservada para no romper la navegación y la reproducción en cola sí está disponible.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        OutlinedButton(onClick = {}, enabled = false) {
            Text(if (feature.available) "Añadir descarga" else "Próximamente")
        }
    }
}
