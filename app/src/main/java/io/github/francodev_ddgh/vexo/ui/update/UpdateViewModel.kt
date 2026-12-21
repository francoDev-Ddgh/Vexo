package io.github.francodev_ddgh.vexo.ui.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.francodev_ddgh.vexo.BuildConfig
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.updater.ApkInstaller
import io.github.francodev_ddgh.vexo.updater.UpdateCheck
import io.github.francodev_ddgh.vexo.updater.UpdateInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class UpdateUiState(
    val visible: Boolean = false,
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val info: UpdateInfo? = null,
    val downloadedApk: File? = null,
    val message: String? = null,
)

class UpdateViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(UpdateUiState())
    val state = _state.asStateFlow()

    fun check(force: Boolean = false) {
        if (container.incognito.isEnabled) {
            _state.update { it.copy(message = "Desactiva incógnito para buscar actualizaciones.") }
            return
        }
        if (_state.value.checking || _state.value.downloading) return
        viewModelScope.launch {
            _state.update { it.copy(checking = true, message = null) }
            when (val result = container.updater.check(BuildConfig.VERSION_NAME, force)) {
                UpdateCheck.UpToDate -> {
                    _state.update {
                        it.copy(
                            checking = false,
                            message = if (force) "Vexo está actualizado." else it.message,
                        )
                    }
                }

                is UpdateCheck.Available -> {
                    _state.update {
                        it.copy(
                            checking = false,
                            visible = true,
                            info = result.info,
                        )
                    }
                }

                is UpdateCheck.Failed -> {
                    _state.update {
                        it.copy(
                            checking = false,
                            message = if (force) "No se pudo comprobar la actualización." else null,
                        )
                    }
                }
            }
        }
    }

    fun skip() {
        _state.value.info?.let { container.updatePreferences.skippedTag = it.tagName }
        dismiss()
    }

    fun dismiss() {
        _state.update { it.copy(visible = false) }
    }

    fun download() {
        val info = _state.value.info ?: return
        if (container.incognito.isEnabled) {
            _state.update { it.copy(message = "Desactiva incógnito para descargar el APK.") }
            return
        }
        if (_state.value.downloading) return
        viewModelScope.launch {
            _state.update { it.copy(downloading = true, message = null) }
            try {
                val apk = container.updater.download(info)
                _state.update { it.copy(downloading = false, downloadedApk = apk) }
                installDownloaded()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        downloading = false,
                        message = "No se pudo descargar o verificar el APK.",
                    )
                }
            }
        }
    }

    fun installDownloaded() {
        val apk = _state.value.downloadedApk ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { container.updater.install(apk) }
            when (result) {
                ApkInstaller.Result.Started -> {
                    _state.update { it.copy(message = "Se abrió el instalador del sistema.") }
                }

                ApkInstaller.Result.NeedsPermission -> {
                    container.updater.openInstallPermissionSettings()
                    _state.update {
                        it.copy(
                            message = "Activa la instalación de apps desconocidas y vuelve a intentarlo.",
                        )
                    }
                }

                is ApkInstaller.Result.Failed -> {
                    _state.update { it.copy(message = "No se pudo iniciar la instalación.") }
                }
            }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }
}
