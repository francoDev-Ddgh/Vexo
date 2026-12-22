# Vexo

Vexo es un cliente de código abierto para Android enfocado en ligereza, privacidad local y
reproducción sin anuncios ni interrupciones. Usa **NewPipe Extractor** para obtener los flujos y
**Media3 (ExoPlayer)** para reproducirlos.

- **Paquete:** `io.github.francodev_ddgh.vexo`
- **Versión mínima:** Android 9 (API 28)
- **Licencia:** GPLv3 (ver `LICENSE`)
- **Distribución:** GitHub Releases; no se publica en Google Play ni en F-Droid
- **Sin afiliación con Google ni YouTube**

## Alcance de v1

Incluido:

- Búsqueda de videos, canales y listas, con filtros locales.
- Pantallas de canal y suscripción local.
- Reproducción con Media3, selección de calidad, pista de audio e idioma, velocidad
  0.25x–2x, cola, autoplay, precarga del siguiente elemento, solo audio y reproducción en
  segundo plano con la pantalla apagada, notificación y controles en pantalla de bloqueo.
- Picture-in-Picture: automático en Android 12+ y por `onUserLeaveHint` en Android 9–11.
- Feed mixto de tendencias, suscripciones y relacionados con el historial, sin repetidos,
  con carga continua, pull-to-refresh y estados de carga/error.
- Historial, likes, dislikes, suscripciones, guardados, listas locales y búsquedas recientes en
  una única base Room.
- Biblioteca inspirada en la pestaña “Tú”: carrusel de historial, accesos a likes, dislikes,
  listas y guardados.
- Ajustes divididos en Apariencia, Reproducción, Privacidad, Respaldos, Cuenta, Actualizaciones
  y Acerca de.
- Importación de suscripciones desde el CSV de Google Takeout.
- Exportación/importación independiente por lista en JSON versionado.
- Modo incógnito centralizado y honesto: es local.
- Login opcional por WebView, cookies cifradas y exportación Netscape.
- Auto-actualización desde GitHub Releases con ETag, SHA-256 cuando el release lo publica,
  permiso de instalación y `PackageInstaller`.

Diferido a v2:

- Gestor y servicio de descargas de audio/video. La pantalla Descargas y la interfaz
  `DownloadFeature` quedan reservadas, pero no descargan nada en v1.
- Reproducción de listas completas.

Vexo **no** incluye `yt-dlp`, Python ni FFmpeg. El APK se mantiene ligero.

## Arquitectura

| Módulo | Responsabilidad |
| --- | --- |
| `:app` | Arranque, Compose, tema, navegación, pantallas, PIP, actualización y Baseline Profile. |
| `:extractor` | Frontera `StreamProvider`, implementación NewPipe Extractor v0.27.2, `Downloader` con inyección de cookies y selección de flujos. |
| `:player` | `ExoPlayer`, `MediaSessionService`, cola, autoplay, precarga, foco de audio, desconexión de auriculares, `WAKE_MODE_NETWORK`, solo audio. |
| `:data` | Room única, repositorios, compuerta de incógnito/pausa, respaldos por lista, Takeout y bóveda de cookies con Keystore. |
| `:updater` | GitHub Releases con ETag, verificación SHA-256, permiso de instalación e instalación con `PackageInstaller`. |

Las dependencias compartidas entre módulos están deliberadamente invertidas con interfaces
pequeñas (`StreamProvider`, `PlaybackHistorySink`) para evitar ciclos.

## Compilar

Requisitos:

- JDK 17
- Android SDK 35
- Gradle 8.14.3 (Kotlin 2.5 y KSP requieren una versión reciente; AGP 8.13.2 se mantiene en la serie 8.x)

Con `minSdk = 28`, NewPipe Extractor requiere *core library desugaring*; el módulo
`:app` ya activa `desugar_jdk_libs_nio` en `build.gradle.kts`.

```bash
gradle :app:assembleRelease
```

Si compilas localmente, define `sdk.dir` en `local.properties` o exporta `ANDROID_HOME`.
El APK release se genera **sin firmar** en `app/build/outputs/apk/release/`. El workflow de
GitHub Actions `.github/workflows/android.yml` hace exactamente esta compilación y sube el APK
como artefacto. No se necesitan secrets ni keystore.

### Firma y auto-actualización

Android no instala un APK sin firmar. Para probarlo, fírmalo con `apksigner` y tu propia clave:

```bash
apksigner sign --ks mi-keystore.jks --out vexo-release.apk app-release-unsigned.apk
```

Para que el auto-update funcione, cada versión nueva debe estar firmada con **la misma clave**
que la instalada. Si cambia la firma, Android rechazará la actualización y habrá que desinstalar
la versión anterior. La instalación también requiere que el usuario permita instalar apps
desconocidas para Vexo (`REQUEST_INSTALL_PACKAGES` + ajustes del sistema).

## Login, cookies y privacidad

El login es opcional. Vexo abre un WebView con User-Agent de Chrome móvil (sin el token `wv`),
extrae las cookies con `CookieManager.flush()` y las guarda cifradas con una clave AES-GCM de
Android Keystore. Usa una **cuenta secundaria**.

Desde Ajustes se puede exportar un archivo Netscape en un toque. El archivo se escribe en
`Download/Vexo/Export/cookies.txt` (ruta mencionada solo en documentación) usando siempre el
mismo nombre y truncándolo, sin duplicados tipo `cookies (1).txt`. En Android 9 hace falta el
permiso de almacenamiento; en Android 10+ se usa MediaStore. Las cookies equivalen a una
contraseña: no las compartas, guárdalas con cuidado y rota la sesión si se filtran. Las cookies
de sesión se exportan con expiración `0`; si caducan, vuelve a iniciar sesión y exporta de nuevo.

El **modo incógnito** es local:

- Mantiene la sesión existente, pero no renueva cookies.
- No guarda historial, posiciones, búsquedas recientes ni caché de imágenes en disco (solo RAM);
  la caché de medios y de red también se evita.
- Bloquea likes, dislikes y suscripciones locales, además de importaciones y guardado de cookies.
- No personaliza recomendaciones con datos locales.
- **No** oculta la actividad a la red ni a Google/YouTube.

Vexo no tiene analítica ni backend propio. Las peticiones de contenido van a YouTube/Google a
través de NewPipe Extractor, y la comprobación de updates va a la API pública de GitHub.

## Descargas (v2)

La pantalla Descargas muestra un estado reservado y explica que el gestor completo llega en
Vexo v2. `DownloadFeature` define el contrato; `V2DownloadFeature` no implementa descargas. No
hay servicios, binarios ni rutas de descarga en v1.

## Licencias y atribuciones

Vexo se distribuye bajo **GNU GPL v3** (`LICENSE`). Dependencias principales:

- **NewPipe Extractor** — GPLv3, proyecto de Team NewPipe. Vexo lo usa como biblioteca de
  extracción, sin afiliación.
- **AndroidX Media3 / ExoPlayer** — Apache License 2.0.
- **AndroidX Compose, Room, Lifecycle, Navigation, DataStore** — Apache License 2.0.
- **OkHttp** — Apache License 2.0.
- **Coil** — Apache License 2.0.
- **Kotlin, kotlinx.coroutines, kotlinx.serialization** — Apache License 2.0.

Vexo no está afiliado, patrocinado ni respaldado por Google, YouTube, Team NewPipe ni
JetBrains. YouTube es una marca de Google LLC.

Copyright (C) 2026 Vexo contributors.
