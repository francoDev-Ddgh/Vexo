package io.github.francodev_ddgh.vexo.extractor

/**
 * Supplies the current WebView cookie header. The implementation must read from encrypted
 * storage; the extractor never writes cookies back.
 */
fun interface CookieProvider {
    fun cookieHeader(): String?

    companion object {
        val None = CookieProvider { null }
    }
}
