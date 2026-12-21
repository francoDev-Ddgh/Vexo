package io.github.francodev_ddgh.vexo.player

import android.content.Context
import android.content.SharedPreferences

/**
 * Small playback preferences shared by the service and the Compose UI.
 */
class PlaybackPreferences(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var autoplay: Boolean
        get() = prefs.getBoolean(KEY_AUTOPLAY, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTOPLAY, value).apply()

    var preloadNext: Boolean
        get() = prefs.getBoolean(KEY_PRELOAD, true)
        set(value) = prefs.edit().putBoolean(KEY_PRELOAD, value).apply()

    var audioOnly: Boolean
        get() = prefs.getBoolean(KEY_AUDIO_ONLY, false)
        set(value) = prefs.edit().putBoolean(KEY_AUDIO_ONLY, value).apply()

    var preferredHeight: Int?
        get() = prefs.getInt(KEY_HEIGHT, 0).takeIf { it > 0 }
        set(value) = prefs.edit().putInt(KEY_HEIGHT, value ?: 0).apply()

    var preferredAudioLanguage: String?
        get() = prefs.getString(KEY_AUDIO_LANGUAGE, null)
        set(value) = prefs.edit().putString(KEY_AUDIO_LANGUAGE, value).apply()

    fun register(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregister(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val PREFS_NAME = "vexo_playback"
        const val KEY_AUTOPLAY = "autoplay"
        const val KEY_PRELOAD = "preload_next"
        const val KEY_AUDIO_ONLY = "audio_only"
        const val KEY_HEIGHT = "preferred_height"
        const val KEY_AUDIO_LANGUAGE = "preferred_audio_language"
    }
}
