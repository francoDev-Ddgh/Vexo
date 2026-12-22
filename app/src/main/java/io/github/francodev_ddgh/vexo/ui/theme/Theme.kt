package io.github.francodev_ddgh.vexo.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode { SYSTEM, LIGHT, DARK }

val VexoBlue = Color(0xFF1E63F0)
val VexoBlueDark = Color(0xFF4C8DFF)
val VexoBlack = Color(0xFF000000)
val VexoSurfaceDark = Color(0xFF0F1115)
val VexoSurfaceVariantDark = Color(0xFF1A1D24)
val VexoSurfaceLight = Color(0xFFF4F6FB)
val VexoError = Color(0xFFFF6B6B)
val VexoErrorLight = Color(0xFFB3261E)

private val DarkColors = darkColorScheme(
    primary = VexoBlueDark,
    onPrimary = Color(0xFF001A41),
    primaryContainer = Color(0xFF102A54),
    onPrimaryContainer = Color(0xFFD9E6FF),
    secondary = Color(0xFF9DB9E8),
    onSecondary = Color(0xFF0B203B),
    background = VexoBlack,
    onBackground = Color(0xFFF4F6FA),
    surface = VexoSurfaceDark,
    onSurface = Color(0xFFF4F6FA),
    surfaceVariant = VexoSurfaceVariantDark,
    onSurfaceVariant = Color(0xFFB8BEC9),
    surfaceDim = Color(0xFF07080A),
    surfaceBright = Color(0xFF23262E),
    surfaceContainerLowest = Color(0xFF050608),
    surfaceContainerLow = Color(0xFF0C0E12),
    surfaceContainer = VexoSurfaceDark,
    surfaceContainerHigh = Color(0xFF15181E),
    surfaceContainerHighest = VexoSurfaceVariantDark,
    outline = Color(0xFF2A2E38),
    error = VexoError,
    onError = Color(0xFF3A0000),
)

private val LightColors = lightColorScheme(
    primary = VexoBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF001A41),
    secondary = Color(0xFF3D5C8C),
    background = Color.White,
    onBackground = Color(0xFF111318),
    surface = VexoSurfaceLight,
    onSurface = Color(0xFF111318),
    surfaceVariant = Color(0xFFE6EAF2),
    onSurfaceVariant = Color(0xFF444A55),
    surfaceDim = Color(0xFFD9DCE3),
    surfaceBright = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F8FC),
    surfaceContainer = VexoSurfaceLight,
    surfaceContainerHigh = Color(0xFFECEFF6),
    surfaceContainerHighest = Color(0xFFE6EAF2),
    outline = Color(0xFFC5CAD4),
    error = VexoErrorLight,
)

private val VexoShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(32.dp),
)

@Suppress("DEPRECATION")
@Composable
fun VexoTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    forceDark: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = forceDark || when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = colors.background.toArgb()
            window.navigationBarColor = colors.background.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colors,
        typography = Typography(),
        shapes = VexoShapes,
        content = content,
    )
}
