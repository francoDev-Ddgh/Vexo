package io.github.francodev_ddgh.vexo.updater

import android.content.Context

interface ETagStore {
    fun readETag(): String?
    fun writeETag(value: String?)
    fun readCachedRelease(): String? = null
    fun writeCachedRelease(value: String?) {}
}

class UpdatePreferences(context: Context) : ETagStore {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var autoUpdateEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_UPDATE, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_UPDATE, value).apply()

    var skippedTag: String?
        get() = prefs.getString(KEY_SKIPPED_TAG, null)
        set(value) = prefs.edit().putString(KEY_SKIPPED_TAG, value).apply()

    var lastCheckAt: Long
        get() = prefs.getLong(KEY_LAST_CHECK, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_CHECK, value).apply()

    override fun readETag(): String? = prefs.getString(KEY_ETAG, null)

    override fun writeETag(value: String?) {
        prefs.edit().putString(KEY_ETAG, value).apply()
    }

    override fun readCachedRelease(): String? = prefs.getString(KEY_RELEASE_JSON, null)

    override fun writeCachedRelease(value: String?) {
        prefs.edit().putString(KEY_RELEASE_JSON, value).apply()
    }

    private companion object {
        const val PREFS_NAME = "vexo_updater"
        const val KEY_AUTO_UPDATE = "auto_update"
        const val KEY_SKIPPED_TAG = "skipped_tag"
        const val KEY_LAST_CHECK = "last_check"
        const val KEY_ETAG = "release_etag"
        const val KEY_RELEASE_JSON = "release_json"
    }
}
