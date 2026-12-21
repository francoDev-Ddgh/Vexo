package io.github.francodev_ddgh.vexo.updater

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * Minimal GitHub Releases client with ETag support. It is intentionally unauthenticated:
 * Vexo updates from a public repository and never embeds a GitHub token.
 */
class GitHubReleaseClient(
    private val owner: String,
    private val repo: String,
    private val client: OkHttpClient = OkHttpClient(),
    private val etagStore: ETagStore = MemoryETagStore(),
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun latestRelease(): ReleaseFetch = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://api.github.com/repos/$owner/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Vexo-Android")
            .apply { etagStore.readETag()?.let { header("If-None-Match", it) } }
            .build()

        client.newCall(request).execute().use { response ->
            when (response.code) {
                304 -> {
                    val cached = etagStore.readCachedRelease()
                    if (cached != null) {
                        ReleaseFetch.Fetched(
                            json.decodeFromString(GitHubRelease.serializer(), cached),
                        )
                    } else {
                        ReleaseFetch.NotModified
                    }
                }

                200 -> {
                    val body = response.body?.string()
                        ?: throw IOException("Respuesta vacía de GitHub Releases.")
                    val release = json.decodeFromString(GitHubRelease.serializer(), body)
                    etagStore.writeETag(response.header("ETag"))
                    etagStore.writeCachedRelease(body)
                    ReleaseFetch.Fetched(release)
                }

                else -> throw IOException("GitHub Releases respondió HTTP ${response.code}.")
            }
        }
    }
}

private class MemoryETagStore : ETagStore {
    private var etag: String? = null
    private var releaseJson: String? = null
    override fun readETag(): String? = etag
    override fun writeETag(value: String?) {
        etag = value
    }

    override fun readCachedRelease(): String? = releaseJson
    override fun writeCachedRelease(value: String?) {
        releaseJson = value
    }
}
