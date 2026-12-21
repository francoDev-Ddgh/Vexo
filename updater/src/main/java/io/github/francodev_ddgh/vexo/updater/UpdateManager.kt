package io.github.francodev_ddgh.vexo.updater

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest

class UpdateManager(
    private val context: Context,
    private val client: GitHubReleaseClient,
    private val preferences: UpdatePreferences,
    private val installer: ApkInstaller,
    private val httpClient: OkHttpClient = OkHttpClient(),
) {
    suspend fun check(currentVersion: String, force: Boolean = false): UpdateCheck {
        if (!force && !preferences.autoUpdateEnabled) return UpdateCheck.UpToDate
        return try {
            when (val fetched = client.latestRelease()) {
                ReleaseFetch.NotModified -> UpdateCheck.UpToDate
                is ReleaseFetch.Fetched -> {
                    preferences.lastCheckAt = System.currentTimeMillis()
                    val info = fetched.release.toUpdateInfo() ?: return UpdateCheck.UpToDate
                    val skipped = !force && preferences.skippedTag == info.tagName
                    if (!skipped && isNewer(info.versionName, currentVersion)) {
                        UpdateCheck.Available(info)
                    } else {
                        UpdateCheck.UpToDate
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            UpdateCheck.Failed(error.message ?: "No se pudo comprobar la actualización.")
        }
    }

    suspend fun download(info: UpdateInfo): File = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeName = info.apkName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(directory, safeName)
        val partial = File(directory, "$safeName.part")
        if (partial.exists()) partial.delete()

        val request = Request.Builder()
            .url(info.apkUrl)
            .header("User-Agent", "Vexo-Android")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Descarga HTTP ${response.code}.")
            val body = response.body ?: throw IOException("La descarga no tiene contenido.")
            val digest = MessageDigest.getInstance("SHA-256")
            body.byteStream().use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }

            val expected = info.sha256?.lowercase()
            if (!expected.isNullOrBlank()) {
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (actual != expected) {
                    partial.delete()
                    throw IOException("La verificación SHA-256 del APK falló.")
                }
            }
        }

        if (target.exists()) target.delete()
        if (!partial.renameTo(target)) {
            partial.delete()
            throw IOException("No se pudo preparar el APK descargado.")
        }
        target
    }

    fun canInstallPackages(): Boolean = installer.canInstallPackages()

    fun openInstallPermissionSettings() = installer.openInstallPermissionSettings()

    fun install(apk: File): ApkInstaller.Result = installer.install(apk)

    private fun isNewer(remote: String, current: String): Boolean =
        compareVersions(remote, current) > 0

    private fun compareVersions(left: String, right: String): Int {
        val a = versionParts(left)
        val b = versionParts(right)
        val size = maxOf(a.size, b.size)
        for (index in 0 until size) {
            val diff = (a.getOrElse(index) { 0 }) - (b.getOrElse(index) { 0 })
            if (diff != 0) return diff
        }
        return 0
    }

    private fun versionParts(version: String): List<Int> =
        version.substringBefore('-')
            .split(Regex("[^0-9]+"))
            .filter { it.isNotBlank() }
            .map { it.toIntOrNull() ?: 0 }
}
