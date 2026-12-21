package io.github.francodev_ddgh.vexo.ui.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun UpdatePrompt(
    viewModel: UpdateViewModel,
    onOpenRelease: (String) -> Unit,
) {
    val state by viewModel.state.collectAsState()
    if (!state.visible) return
    val info = state.info ?: return

    AlertDialog(
        onDismissRequest = viewModel::dismiss,
        title = { Text("Actualización disponible") },
        text = {
            Column {
                Text(
                    text = "Vexo ${info.versionName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = info.notes.ifBlank { "Sin notas de la versión." },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 8.dp),
                )
                if (state.downloading) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                    )
                }
                state.message?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onOpenRelease(info.releaseUrl) }) {
                    Text("Abrir release")
                }
                if (state.downloadedApk != null) {
                    TextButton(onClick = viewModel::installDownloaded) { Text("Instalar") }
                } else {
                    TextButton(
                        onClick = viewModel::download,
                        enabled = !state.downloading,
                    ) { Text(if (state.downloading) "Descargando…" else "Descargar APK") }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::skip) { Text("Omitir") }
        },
    )
}
