package io.github.francodev_ddgh.vexo.updater

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    val name: String? = null,
    val body: String? = null,
    @SerialName("html_url") val htmlUrl: String,
    @SerialName("published_at") val publishedAt: String? = null,
    val assets: List<GitHubAsset> = emptyList(),
    val prerelease: Boolean = false,
    val draft: Boolean = false,
)

@Serializable
data class GitHubAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
    val size: Long = 0,
    val digest: String? = null,
)

data class UpdateInfo(
    val versionName: String,
    val tagName: String,
    val notes: String,
    val releaseUrl: String,
    val apkName: String,
    val apkUrl: String,
    val apkSize: Long,
    val sha256: String?,
)

sealed interface ReleaseFetch {
    data class Fetched(val release: GitHubRelease) : ReleaseFetch
    data object NotModified : ReleaseFetch
}

sealed interface UpdateCheck {
    data object UpToDate : UpdateCheck
    data class Available(val info: UpdateInfo) : UpdateCheck
    data class Failed(val message: String) : UpdateCheck
}

fun GitHubRelease.toUpdateInfo(): UpdateInfo? {
    val apk = assets
        .filter { it.name.endsWith(".apk", ignoreCase = true) }
        .maxByOrNull { it.size }
        ?: return null
    return UpdateInfo(
        versionName = tagName.removePrefix("v").removePrefix("V"),
        tagName = this.tagName,
        notes = body.orEmpty(),
        releaseUrl = htmlUrl,
        apkName = apk.name,
        apkUrl = apk.downloadUrl,
        apkSize = apk.size,
        sha256 = apk.digest
            ?.takeIf { it.startsWith("sha256:", ignoreCase = true) }
            ?.substringAfter(':'),
    )
}
