package io.github.francodev_ddgh.vexo

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.ui.LocalIncognito
import io.github.francodev_ddgh.vexo.ui.VexoApp
import io.github.francodev_ddgh.vexo.ui.components.LocalImageLoaders
import io.github.francodev_ddgh.vexo.ui.theme.ThemeMode
import io.github.francodev_ddgh.vexo.ui.theme.VexoTheme
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val container: AppContainer
        get() = (application as VexoApplication).container

    private var inPictureInPicture by mutableStateOf(false)
    private var isPlaying by mutableStateOf(false)
    private var hasMedia by mutableStateOf(false)
    private var lastAutoEnter: Boolean? = null

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                container.playbackConnection.state.collect { state ->
                    isPlaying = state.isPlaying
                    hasMedia = state.hasMedia
                    updatePipParams(
                        autoEnter = state.isPlaying && !container.playbackPreferences.audioOnly,
                    )
                }
            }
        }

        setContent {
            val incognito by container.incognito.enabled.collectAsState()
            val themeMode by container.settings.themeMode.collectAsState(initial = ThemeMode.SYSTEM)

            VexoTheme(themeMode = themeMode, forceDark = incognito) {
                CompositionLocalProvider(
                    LocalIncognito provides incognito,
                    LocalImageLoaders provides container.imageLoaders,
                ) {
                    VexoApp(
                        container = container,
                        inPictureInPicture = inPictureInPicture,
                        onEnterPictureInPicture = ::enterPictureInPictureNow,
                    )
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT in 28..30) enterPictureInPictureIfPlaying()
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPictureInPicture = isInPictureInPictureMode
    }

    private fun enterPictureInPictureIfPlaying() {
        if (!isPlaying || container.playbackPreferences.audioOnly) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !isInPictureInPictureMode) {
            enterPictureInPictureMode(pipParams(autoEnter = false))
        }
    }

    private fun enterPictureInPictureNow() {
        if (!hasMedia || container.playbackPreferences.audioOnly) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !isInPictureInPictureMode) {
            enterPictureInPictureMode(pipParams(autoEnter = false))
        }
    }

    private fun updatePipParams(autoEnter: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (lastAutoEnter == autoEnter) return
            lastAutoEnter = autoEnter
            setPictureInPictureParams(pipParams(autoEnter))
        }
    }

    private fun pipParams(autoEnter: Boolean): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
        }
        return builder.build()
    }
}
