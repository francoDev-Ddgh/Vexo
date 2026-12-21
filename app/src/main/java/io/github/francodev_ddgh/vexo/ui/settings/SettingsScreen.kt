package io.github.francodev_ddgh.vexo.ui.settings

import android.Manifest
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.francodev_ddgh.vexo.BuildConfig
import io.github.francodev_ddgh.vexo.cookies.CookieExportResult
import io.github.francodev_ddgh.vexo.cookies.CookieExporter
import io.github.francodev_ddgh.vexo.data.backup.BackupList
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.ui.theme.ThemeMode
import io.github.francodev_ddgh.vexo.ui.update.UpdateViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    updateViewModel: UpdateViewModel,
    onBack: () -> Unit,
    onLogin: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val themeMode by container.settings.themeMode.collectAsState(initial = ThemeMode.SYSTEM)
    val incognito by container.incognito.enabled.collectAsState()
    val historyPaused by container.tracking.historyPaused.collectAsState()
    val searchPaused by container.tracking.searchHistoryPaused.collectAsState()
    val updateState by updateViewModel.state.collectAsState()

    var autoplay by remember { mutableStateOf(container.playbackPreferences.autoplay) }
    var preload by remember { mutableStateOf(container.playbackPreferences.preloadNext) }
    var audioOnly by remember { mutableStateOf(container.playbackPreferences.audioOnly) }
    var autoUpdate by remember { mutableStateOf(container.updatePreferences.autoUpdateEnabled) }
    var message by remember { mutableStateOf<String?>(null) }
    var pendingBackupExport by remember { mutableStateOf<Pair<BackupList, String>?>(null) }
    var pendingBackupImport by remember { mutableStateOf<BackupList?>(null) }

    val cookieExporter = remember(context) { CookieExporter(context) }

    fun handleCookieResult(result: CookieExportResult) {
        message = when (result) {
            CookieExportResult.Success -> "Cookies exportadas."
            CookieExportResult.NoCookies -> "No hay cookies guardadas."
            CookieExportResult.NeedsLegacyPermission -> "Permiso necesario para exportar."
            is CookieExportResult.Failed -> result.message
        }
    }

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    cookieExporter.export(container.cookieVault.load())
                }
                handleCookieResult(result)
            }
        } else {
            message = "Permiso necesario para exportar."
        }
    }

    fun exportCookies() {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                cookieExporter.export(container.cookieVault.load())
            }
            if (result == CookieExportResult.NeedsLegacyPermission) {
                legacyPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else {
                handleCookieResult(result)
            }
        }
    }

    val takeoutLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)
                            ?.bufferedReader()
                            ?.use { it.readText() }
                    }.getOrNull()
                }
                if (text == null) {
                    message = "No se pudo leer el archivo."
                } else {
                    val result = container.takeoutImporter.importCsv(text)
                    message = when {
                        result.blockedByIncognito -> "Desactiva incógnito para importar."
                        else -> "Suscripciones importadas: ${result.imported}."
                    }
                }
            }
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val pending = pendingBackupExport
        if (uri != null && pending != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            output.write(pending.second.toByteArray(Charsets.UTF_8))
                        } ?: error("sin salida")
                    }.isSuccess
                }
                message = if (ok) "Respaldo exportado." else "No se pudo exportar el respaldo."
                pendingBackupExport = null
            }
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val list = pendingBackupImport
        if (uri != null && list != null) {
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
                } else if (container.backupRepository.peekList(text) != list) {
                    message = "El archivo corresponde a otra lista."
                } else {
                    val result = container.backupRepository.importList(text)
                    message = when {
                        result.blockedByIncognito -> "Desactiva incógnito para importar."
                        else -> "Importados ${result.imported} elementos."
                    }
                }
                pendingBackupImport = null
            }
        }
    }

    fun exportList(list: BackupList) {
        scope.launch {
            val json = container.backupRepository.export(list)
            pendingBackupExport = list to json
            backupExportLauncher.launch("vexo-${list.name.lowercase()}.json")
        }
    }

    fun importList(list: BackupList) {
        pendingBackupImport = list
        backupImportLauncher.launch(arrayOf("application/json", "text/plain"))
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Ajustes") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Volver")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        ) {
            message?.let { text ->
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { message = null }) { Text("Cerrar") }
                    }
                }
            }

            item { SettingsSection("Apariencia") }
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = {
                                scope.launch { container.settings.setThemeMode(mode) }
                            },
                            label = {
                                Text(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> "Sistema"
                                        ThemeMode.LIGHT -> "Claro"
                                        ThemeMode.DARK -> "Oscuro"
                                    },
                                )
                            },
                        )
                    }
                }
            }
            item {
                SettingsSwitch(
                    title = "Modo incógnito",
                    subtitle = "No guarda historial, búsquedas, posiciones ni cookies. Se reinicia al arrancar.",
                    checked = incognito,
                    onCheckedChange = { container.incognito.setEnabled(it) },
                )
            }

            item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
            item { SettingsSection("Reproducción") }
            item {
                SettingsSwitch(
                    title = "Autoplay",
                    subtitle = "Añade el siguiente video relacionado al terminar la cola.",
                    checked = autoplay,
                    onCheckedChange = {
                        autoplay = it
                        container.playbackPreferences.autoplay = it
                    },
                )
            }
            item {
                SettingsSwitch(
                    title = "Precargar el siguiente",
                    subtitle = "Calienta la caché del siguiente elemento de la cola.",
                    checked = preload,
                    onCheckedChange = {
                        preload = it
                        container.playbackPreferences.preloadNext = it
                    },
                )
            }
            item {
                SettingsSwitch(
                    title = "Solo audio por defecto",
                    subtitle = "Desactiva la pista de video; la reproducción sigue en segundo plano.",
                    checked = audioOnly,
                    onCheckedChange = {
                        audioOnly = it
                        container.playbackPreferences.audioOnly = it
                    },
                )
            }

            item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
            item { SettingsSection("Actividad local") }
            item {
                SettingsSwitch(
                    title = "Pausar historial",
                    subtitle = "Deja de escribir reproducciones nuevas.",
                    checked = historyPaused,
                    onCheckedChange = { container.tracking.setPaused(io.github.francodev_ddgh.vexo.data.TrackedList.HISTORY, it) },
                )
            }
            item {
                SettingsSwitch(
                    title = "Pausar búsquedas",
                    subtitle = "Deja de guardar búsquedas recientes.",
                    checked = searchPaused,
                    onCheckedChange = { container.tracking.setPaused(io.github.francodev_ddgh.vexo.data.TrackedList.SEARCH_HISTORY, it) },
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { scope.launch { container.libraryRepository.clearHistory() } }) {
                        Text("Borrar historial")
                    }
                    TextButton(onClick = { scope.launch { container.libraryRepository.clearSearches() } }) {
                        Text("Borrar búsquedas")
                    }
                }
            }

            item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
            item { SettingsSection("Respaldos por lista") }
            item {
                BackupActionsRow(
                    title = "Suscripciones",
                    onExport = { exportList(BackupList.SUBSCRIPTIONS) },
                    onImport = { importList(BackupList.SUBSCRIPTIONS) },
                )
            }
            item {
                BackupActionsRow(
                    title = "Búsquedas recientes",
                    onExport = { exportList(BackupList.SEARCH_HISTORY) },
                    onImport = { importList(BackupList.SEARCH_HISTORY) },
                )
            }
            item {
                Text(
                    text = "Historial, likes y dislikes se exportan o importan desde Biblioteca.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
            item { SettingsSection("Cuenta y cookies") }
            item {
                Text(
                    text = "El login es opcional. Usa una cuenta secundaria; las cookies se guardan cifradas con Android Keystore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onLogin) { Text("Iniciar o gestionar sesión") }
                    OutlinedButton(onClick = { exportCookies() }) { Text("Exportar cookies") }
                }
            }
            item {
                TextButton(
                    onClick = {
                        CookieManager.getInstance().removeAllCookies {
                            CookieManager.getInstance().flush()
                        }
                        WebStorage.getInstance().deleteAllData()
                        container.cookieVault.clear()
                        message = "Sesión eliminada."
                    },
                ) { Text("Cerrar sesión y borrar cookies") }
            }
            item {
                Text(
                    text = "Advertencia: las cookies permiten acceder a la cuenta. No las compartas, guárdalas con cuidado y rota la sesión si se filtran.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                OutlinedButton(onClick = {
                    takeoutLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain"))
                }) {
                    Text("Importar suscripciones de Google Takeout")
                }
            }

            item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
            item { SettingsSection("Actualizaciones") }
            item {
                SettingsSwitch(
                    title = "Buscar actualizaciones al arrancar",
                    subtitle = "Consulta GitHub Releases con ETag y verifica SHA-256 cuando está disponible.",
                    checked = autoUpdate,
                    onCheckedChange = {
                        autoUpdate = it
                        container.updatePreferences.autoUpdateEnabled = it
                    },
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { updateViewModel.check(force = true) },
                        enabled = !updateState.checking,
                    ) { Text(if (updateState.checking) "Comprobando…" else "Buscar actualizaciones") }
                    updateState.message?.let {
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
            item { SettingsSection("Acerca de") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Vexo ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "GPLv3 · Cliente no oficial, sin afiliación con Google ni YouTube.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "El modo incógnito es local: no oculta tu actividad a la red ni a Google.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Gracias a NewPipe Extractor, Media3/ExoPlayer y las librerías de código abierto listadas en el README.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SettingsSection(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
    )
}

@Composable
private fun BackupActionsRow(
    title: String,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onExport) { Text("Exportar") }
        TextButton(onClick = onImport) { Text("Importar") }
    }
}

@Composable
private fun SettingsSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
