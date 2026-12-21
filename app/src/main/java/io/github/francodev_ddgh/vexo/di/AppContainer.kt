package io.github.francodev_ddgh.vexo.di

import android.content.Context
import io.github.francodev_ddgh.vexo.data.IncognitoState
import io.github.francodev_ddgh.vexo.data.LibraryRepository
import io.github.francodev_ddgh.vexo.data.TrackingPolicy
import io.github.francodev_ddgh.vexo.data.backup.BackupRepository
import io.github.francodev_ddgh.vexo.data.backup.TakeoutImporter
import io.github.francodev_ddgh.vexo.data.db.VexoDatabase
import io.github.francodev_ddgh.vexo.data.security.CookieVault
import io.github.francodev_ddgh.vexo.extractor.CookieProvider
import io.github.francodev_ddgh.vexo.extractor.NewPipeStreamProvider
import io.github.francodev_ddgh.vexo.extractor.StreamProvider
import io.github.francodev_ddgh.vexo.extractor.VexoDownloader
import io.github.francodev_ddgh.vexo.image.VexoImageLoaders
import io.github.francodev_ddgh.vexo.playback.PlaybackConnection
import io.github.francodev_ddgh.vexo.player.PlaybackPreferences
import io.github.francodev_ddgh.vexo.settings.SettingsStore
import io.github.francodev_ddgh.vexo.updater.ApkInstaller
import io.github.francodev_ddgh.vexo.updater.GitHubReleaseClient
import io.github.francodev_ddgh.vexo.updater.UpdateManager
import io.github.francodev_ddgh.vexo.updater.UpdatePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val database: VexoDatabase = VexoDatabase.build(appContext)
    val incognito = IncognitoState().apply { resetForColdStart() }
    val tracking = TrackingPolicy(appContext)
    val libraryRepository = LibraryRepository(database, incognito, tracking)
    val backupRepository = BackupRepository(database, incognito)
    val takeoutImporter = TakeoutImporter(database, incognito)

    val cookieVault = CookieVault(appContext)
    val httpClient = OkHttpClient.Builder().build()
    val cookieProvider = CookieProvider { cookieVault.load() }
    val streamProvider: StreamProvider = NewPipeStreamProvider(
        VexoDownloader(httpClient, cookieProvider),
    )

    val settings = SettingsStore(appContext)
    val playbackPreferences = PlaybackPreferences(appContext)
    val updatePreferences = UpdatePreferences(appContext)
    val updater = UpdateManager(
        context = appContext,
        client = GitHubReleaseClient(UPDATE_OWNER, UPDATE_REPO, httpClient, updatePreferences),
        preferences = updatePreferences,
        installer = ApkInstaller(appContext),
        httpClient = httpClient,
    )

    val imageLoaders: VexoImageLoaders by lazy { VexoImageLoaders(appContext) }
    val playbackConnection: PlaybackConnection by lazy {
        PlaybackConnection(appContext, appScope)
    }

    companion object {
        // Public GitHub repository used for Releases. No token is embedded in the app.
        const val UPDATE_OWNER = "francoDev-Ddgh"
        const val UPDATE_REPO = "Vexo"
    }
}
