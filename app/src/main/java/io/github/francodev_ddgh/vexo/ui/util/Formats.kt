package io.github.francodev_ddgh.vexo.ui.util

import java.util.Locale

fun formatDuration(durationMs: Long?): String {
    val totalSeconds = ((durationMs ?: 0L) / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

fun formatPosition(positionMs: Long): String = formatDuration(positionMs)

fun formatCount(count: Long?): String {
    if (count == null || count < 0) return ""
    return when {
        count >= 1_000_000_000 -> String.format(Locale.US, "%.1f mil M", count / 1_000_000_000.0)
        count >= 1_000_000 -> String.format(Locale.US, "%.1f M", count / 1_000_000.0)
        count >= 1_000 -> String.format(Locale.US, "%.1f mil", count / 1_000.0)
        else -> count.toString()
    }
}
