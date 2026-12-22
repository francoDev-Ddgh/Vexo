package io.github.francodev_ddgh.vexo.ui.login

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.ui.components.EmptyState

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    var message by remember { mutableStateOf<String?>(null) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    val incognito = container.incognito.isEnabled

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Iniciar sesión") },
            windowInsets = WindowInsets(0, 0, 0, 0),
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Volver")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
        )

        Text(
            text = "Usa una cuenta secundaria. Las cookies de sesión son equivalentes a una contraseña: " +
                "se guardan cifradas y puedes borrarlas desde aquí. Google puede limitar el login dentro de un WebView." +
                if (incognito) " En modo incógnito no se guardan cookies nuevas." else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        Box(Modifier.weight(1f)) {
            if (incognito) {
                EmptyState(
                    title = "Incógnito activo",
                    body = "Desactiva el modo incógnito para iniciar sesión. La sesión existente se mantiene, pero no se renuevan cookies.",
                )
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            val web = this
                            webView = web
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            settings.userAgentString = CHROME_MOBILE_USER_AGENT
                            CookieManager.getInstance().apply {
                                setAcceptCookie(true)
                                setAcceptThirdPartyCookies(web, true)
                            }
                            webViewClient = WebViewClient()
                            loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fwww.youtube.com%2F")
                        }
                    },
                    onRelease = { view ->
                        view.stopLoading()
                        view.destroy()
                        if (webView === view) webView = null
                    },
                )
            }
        }

        message?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = {
                    CookieManager.getInstance().removeAllCookies {
                        CookieManager.getInstance().flush()
                    }
                    WebStorage.getInstance().deleteAllData()
                    webView?.clearCache(true)
                    webView?.clearHistory()
                    container.cookieVault.clear()
                    message = "Sesión y cookies eliminadas."
                },
            ) { Text("Cerrar sesión") }

            Button(
                modifier = Modifier.weight(1f),
                enabled = !incognito,
                onClick = {
                    CookieManager.getInstance().flush()
                    val manager = CookieManager.getInstance()
                    val primary = manager.getCookie("https://www.youtube.com")
                        ?.takeUnless { it.isBlank() }
                    val fallback = manager.getCookie("https://accounts.google.com")
                    val cookies = mergeCookieHeaders(listOf(primary ?: fallback))
                    if (cookies.isBlank()) {
                        message = "No hay cookies de sesión para guardar."
                    } else {
                        val saved = runCatching { container.cookieVault.save(cookies) }.isSuccess
                        message = if (saved) {
                            "Sesión guardada de forma cifrada."
                        } else {
                            "No se pudo guardar la sesión."
                        }
                    }
                },
            ) { Text("Guardar sesión") }
        }
    }
}

private const val CHROME_MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

private fun mergeCookieHeaders(headers: List<String?>): String {
    val cookies = linkedMapOf<String, String>()
    headers.filterNotNull().forEach { header ->
        header.split(';').forEach { raw ->
            val pair = raw.trim()
            if (pair.isEmpty()) return@forEach
            val name = pair.substringBefore('=', "").trim()
            val value = pair.substringAfter('=', "").trim()
            if (name.isNotEmpty() && !cookies.containsKey(name)) cookies[name] = value
        }
    }
    return cookies.entries.joinToString("; ") { (name, value) -> "$name=$value" }
}
