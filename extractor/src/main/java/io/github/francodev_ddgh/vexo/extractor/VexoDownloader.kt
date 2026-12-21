package io.github.francodev_ddgh.vexo.extractor

import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import android.net.Uri
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as NewPipeRequest
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException

/**
 * NewPipe Downloader backed by Vexo's OkHttp client. Session cookies are injected read-only
 * when available and are never refreshed by this class.
 *
 * Targets the Downloader API of NewPipe Extractor v0.27.2 (abstract execute(Request)).
 */
class VexoDownloader(
    private val client: OkHttpClient,
    private val cookies: CookieProvider = CookieProvider.None,
) : Downloader() {

    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: NewPipeRequest): Response {
        val method = request.httpMethod().uppercase()
        val contentType = request.headers()
            .entries
            .firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }
            ?.value
            ?.firstOrNull()
            ?.toMediaTypeOrNull()
        val body = if (method == "GET" || method == "HEAD") {
            null
        } else {
            (request.dataToSend() ?: ByteArray(0)).toRequestBody(contentType)
        }

        val builder = Request.Builder()
            .url(request.url())
            .method(method, body)

        request.headers().forEach { (name, values) ->
            values.forEach { value -> builder.addHeader(name, value) }
        }

        val cookieHeader = cookies.cookieHeader()
        val host = Uri.parse(request.url()).host.orEmpty()
        if (!cookieHeader.isNullOrBlank() &&
            isYouTubeOrGoogleHost(host) &&
            request.headers().keys.none { it.equals("Cookie", ignoreCase = true) }
        ) {
            builder.header("Cookie", cookieHeader)
        }
        if (request.headers().keys.none { it.equals("User-Agent", ignoreCase = true) }) {
            builder.header("User-Agent", DEFAULT_USER_AGENT)
        }
        request.localization()?.let { localization ->
            if (request.headers().keys.none { it.equals("Accept-Language", ignoreCase = true) }) {
                builder.header("Accept-Language", localization.localizationCode)
            }
        }

        client.newCall(builder.build()).execute().use { response ->
            if (response.code == 429) {
                throw ReCaptchaException("Rate limited by the service", request.url())
            }
            return Response(
                response.code,
                response.message,
                response.headers.toMultimap(),
                response.body?.string().orEmpty(),
                response.request.url.toString(),
            )
        }
    }

    private companion object {
        const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

        fun isYouTubeOrGoogleHost(host: String): Boolean =
            host == "youtube.com" || host.endsWith(".youtube.com") ||
                host == "google.com" || host.endsWith(".google.com")
    }
}
