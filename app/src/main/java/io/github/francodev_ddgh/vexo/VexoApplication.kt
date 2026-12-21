package io.github.francodev_ddgh.vexo

import android.app.Application
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.playback.LocalHistorySink
import io.github.francodev_ddgh.vexo.player.PlaybackDependencies

class VexoApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.incognito.resetForColdStart()
        PlaybackDependencies.streamProvider = container.streamProvider
        PlaybackDependencies.historySink = LocalHistorySink(container.libraryRepository)
        PlaybackDependencies.isIncognito = { container.incognito.isEnabled }
    }
}
