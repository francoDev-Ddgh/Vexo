package io.github.francodev_ddgh.vexo.ui.settings

import android.Manifest
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.francodev_ddgh.vexo.BuildConfig
import io.github.francodev_ddgh.vexo.cookies.CookieExportResult
import io.github.francodev_ddgh.vexo.cookies.CookieExporter
import io.github.francodev_ddgh.vexo.data.TrackedList
import io.github.francodev_ddgh.vexo.data.backup.BackupList
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.ui.theme.ThemeMode
import io.github.francodev_ddgh.vexo.ui.update.UpdateViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SettingsSection(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
) {
    APPEARANCE("Apariencia", "Tema, modo oscuro y claro", Icons.Outlined.Palette),
    PLAYBACK("Reproducción", "Autoplay, precarga y solo audio", Icons.Outlined.PlayCircle),
    PRIVACY("Privacidad e historial", "Incógnito, pausas y borrado", Icons.Outlined.VisibilityOff),
    BACKUPS("Respaldos", "Exportar, importar y Google Takeout", Icons.Outlined.Backup),
    ACCOUNT("Cuenta y cookies", "Login opcional y sesión", Icons.Outlined.AccountCircle),
    UPDATES("Actualizaciones", "GitHub Releases y verificación", Icons.Outlined.SystemUpdateAlt),
    ABOUT("Acerca de", "Versión, licencia y atribuciones", Icons.Outlined.Info),
}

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

    var section by remember { mutableStateOf<SettingsSection?>(null) }
    var autoplay by remember { mutableStateOf(container.playbackPreferences.autoplay) }
    var preload by remember { mutableStateOf(container.playbackPreferences.preloadNext) }
    var audioOnly by remember { mutableStateOf(container.playbackPreferences.audioOnly) }
    var autoUpdate by remember { mutableStateOf(container.updatePreferences.autoUpdateEnabled) }
    var message by remember { mutableStateOf<String?>(null) }
    var pendingBackupExport by remember { mutableStateOf<Pair<BackupList, String>?>(null) }
    var pendingBackupImport by remember { mutableStateOf<BackupList?>(null) }

    val cookieExporter = remember(context) { CookieExporter(context) }

    BackHandler(enabled = section != null) { section = null }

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
            title = { Text(section?.title ?: "Ajustes") },
            windowInsets = WindowInsets(0, 0, 0, 0),
            navigationIcon = {
                IconButton(onClick = { if (section != null) section = null else onBack() }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Volver")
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
            when (section) {
                null -> SettingsHome(onSectionClick = { section = it })
                SettingsSection.APPEARANCE -> AppearanceSettings(
                    themeMode = themeMode,
                    onThemeMode = { mode ->
                        scope.launch { container.settings.setThemeMode(mode) }
                    },
                )

                SettingsSection.PLAYBACK -> PlaybackSettings(
                    autoplay = autoplay,
                    preload = preload,
                    audioOnly = audioOnly,
                    onAutoplay = {
                        autoplay = it
                        container.playbackPreferences.autoplay = it
                    },
                    onPreload = {
                        preload = it
                        container.playbackPreferences.preloadNext = it
                    },
                    onAudioOnly = {
                        audioOnly = it
                        container.playbackPreferences.audioOnly = it
                    },
                )

                SettingsSection.PRIVACY -> PrivacySettings(
                    incognito = incognito,
                    historyPaused = historyPaused,
                    searchPaused = searchPaused,
                    onIncognito = { container.incognito.setEnabled(it) },
                    onHistoryPaused = { container.tracking.setPaused(TrackedList.HISTORY, it) },
                    onSearchPaused = {
                        container.tracking.setPaused(TrackedList.SEARCH_HISTORY, it)
                    },
                    onClearHistory = {
                        scope.launch {
                            container.libraryRepository.clearHistory()
                            message = "Historial borrado."
                        }
                    },
                    onClearSearches = {
                        scope.launch {
                            container.libraryRepository.clearSearches()
                            message = "Búsquedas borradas."
                        }
                    },
                )

                SettingsSection.BACKUPS -> BackupsSettings(
                    onExport = ::exportList,
                    onImport = ::importList,
                    onTakeout = {
                        takeoutLauncher.launch(
                            arrayOf("text/csv", "text/comma-separated-values", "text/plain"),
                        )
                    },
                )

                SettingsSection.ACCOUNT -> AccountSettings(
                    onLogin = onLogin,
                    onExportCookies = { exportCookies() },
                    onLogout = {
                        CookieManager.getInstance().removeAllCookies {
                            CookieManager.getInstance().flush()
                        }
                        WebStorage.getInstance().deleteAllData()
                        container.cookieVault.clear()
                        message = "Sesión eliminada."
                    },
                )

                SettingsSection.UPDATES -> UpdatesSettings(
                    autoUpdate = autoUpdate,
                    checking = updateState.checking,
                    updateMessage = updateState.message,
                    onAutoUpdate = {
                        autoUpdate = it
                        container.updatePreferences.autoUpdateEnabled = it
                    },
                    onCheck = { updateViewModel.check(force = true) },
                )

                SettingsSection.ABOUT -> AboutSettings()
            }
        }
    }
}

@Composable
private fun SettingsHome(onSectionClick: (SettingsSection) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(SettingsSection.entries, key = { it.name }) { item ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSectionClick(item) },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(9.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            item.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppearanceSettings(themeMode: ThemeMode, onThemeMode: (ThemeMode) -> Unit) {
    SettingsList {
        item {
            Text(
                "Tema",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = themeMode == mode,
                        onClick = { onThemeMode(mode) },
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
            Text(
                "El modo oscuro usa negro puro con superficies grises y acento azul. " +
                    "El color dinámico del wallpaper está desactivado.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlaybackSettings(
    autoplay: Boolean,
    preload: Boolean,
    audioOnly: Boolean,
    onAutoplay: (Boolean) -> Unit,
    onPreload: (Boolean) -> Unit,
    onAudioOnly: (Boolean) -> Unit,
) {
    SettingsList {
        item {
            SettingsSwitch(
                title = "Autoplay",
                subtitle = "Añade el siguiente video relacionado al terminar la cola.",
                checked = autoplay,
                onCheckedChange = onAutoplay,
            )
        }
        item {
            SettingsSwitch(
                title = "Precargar el siguiente",
                subtitle = "Calienta la caché del siguiente elemento de la cola.",
                checked = preload,
                onCheckedChange = onPreload,
            )
        }
        item {
            SettingsSwitch(
                title = "Solo audio por defecto",
                subtitle = "Desactiva la pista de video; el audio sigue en segundo plano.",
                checked = audioOnly,
                onCheckedChange = onAudioOnly,
            )
        }
        item {
            Text(
                "La reproducción continúa automáticamente al apagar la pantalla o salir de la app, " +
                    "con controles en la notificación y en la pantalla de bloqueo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PrivacySettings(
    incognito: Boolean,
    historyPaused: Boolean,
    searchPaused: Boolean,
    onIncognito: (Boolean) -> Unit,
    onHistoryPaused: (Boolean) -> Unit,
    onSearchPaused: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    onClearSearches: () -> Unit,
) {
    SettingsList {
        item {
            SettingsSwitch(
                title = "Modo incógnito",
                subtitle = "No guarda historial, búsquedas, posiciones ni cookies. Se reinicia al arrancar.",
                checked = incognito,
                onCheckedChange = onIncognito,
            )
        }
        item {
            SettingsSwitch(
                title = "Pausar historial",
                subtitle = "Deja de escribir reproducciones nuevas.",
                checked = historyPaused,
                onCheckedChange = onHistoryPaused,
            )
        }
        item {
            SettingsSwitch(
                title = "Pausar búsquedas",
                subtitle = "Deja de guardar búsquedas recientes.",
                checked = searchPaused,
                onCheckedChange = onSearchPaused,
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onClearHistory) { Text("Borrar historial") }
                TextButton(onClick = onClearSearches) { Text("Borrar búsquedas") }
            }
        }
        item {
            Text(
                "El modo incógnito es local: no oculta tu actividad a la red ni a Google.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BackupsSettings(
    onExport: (BackupList) -> Unit,
    onImport: (BackupList) -> Unit,
    onTakeout: () -> Unit,
) {
    SettingsList {
        item {
            BackupActionsRow("Historial", { onExport(BackupList.HISTORY) }, { onImport(BackupList.HISTORY) })
        }
        item {
            BackupActionsRow("Me gusta", { onExport(BackupList.LIKES) }, { onImport(BackupList.LIKES) })
        }
        item {
            BackupActionsRow("No me gusta", { onExport(BackupList.DISLIKES) }, { onImport(BackupList.DISLIKES) })
        }
        item {
            BackupActionsRow("Guardados", { onExport(BackupList.SAVED) }, { onImport(BackupList.SAVED) })
        }
        item {
            BackupActionsRow(
                "Suscripciones",
                { onExport(BackupList.SUBSCRIPTIONS) },
                { onImport(BackupList.SUBSCRIPTIONS) },
            )
        }
        item {
            BackupActionsRow(
                "Búsquedas recientes",
                { onExport(BackupList.SEARCH_HISTORY) },
                { onImport(BackupList.SEARCH_HISTORY) },
            )
        }
        item {
            OutlinedButton(onClick = onTakeout) {
                Text("Importar suscripciones de Google Takeout")
            }
        }
        item {
            Text(
                "Las listas locales todavía no se incluyen en los respaldos JSON.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AccountSettings(
    onLogin: () -> Unit,
    onExportCookies: () -> Unit,
    onLogout: () -> Unit,
) {
    SettingsList {
        item {
            Text(
                "El login es opcional. Usa una cuenta secundaria; las cookies se guardan cifradas con Android Keystore.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            OutlinedButton(onClick = onLogin) { Text("Iniciar o gestionar sesión") }
        }
        item {
            OutlinedButton(onClick = onExportCookies) { Text("Exportar cookies") }
        }
        item {
            TextButton(onClick = onLogout) { Text("Cerrar sesión y borrar cookies") }
        }
        item {
            Text(
                "Las cookies permiten acceder a la cuenta. No las compartas y rota la sesión si se filtran.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UpdatesSettings(
    autoUpdate: Boolean,
    checking: Boolean,
    updateMessage: String?,
    onAutoUpdate: (Boolean) -> Unit,
    onCheck: () -> Unit,
) {
    SettingsList {
        item {
            SettingsSwitch(
                title = "Buscar actualizaciones al arrancar",
                subtitle = "Consulta GitHub Releases con ETag y verifica SHA-256 cuando está disponible.",
                checked = autoUpdate,
                onCheckedChange = onAutoUpdate,
            )
        }
        item {
            OutlinedButton(onClick = onCheck, enabled = !checking) {
                Text(if (checking) "Comprobando…" else "Buscar actualizaciones")
            }
        }
        updateMessage?.let {
            item {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AboutSettings() {
    SettingsList {
        item {
            Text("Vexo ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
        }
        item {
            Text(
                "GPLv3 · Cliente no oficial, sin afiliación con Google ni YouTube.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Text(
                "El modo incógnito es local: no oculta tu actividad a la red ni a Google.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Text(
                "Gracias a NewPipe Extractor, Media3/ExoPlayer y las librerías de código abierto listadas en el README.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsList(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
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
