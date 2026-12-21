package io.github.francodev_ddgh.vexo.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TrackedList { HISTORY, SEARCH_HISTORY }

/**
 * User-controlled pause switches for local tracking. Values survive process restarts.
 */
class TrackingPolicy(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _historyPaused = MutableStateFlow(prefs.getBoolean(KEY_HISTORY, false))
    val historyPaused: StateFlow<Boolean> = _historyPaused.asStateFlow()

    private val _searchHistoryPaused = MutableStateFlow(prefs.getBoolean(KEY_SEARCH, false))
    val searchHistoryPaused: StateFlow<Boolean> = _searchHistoryPaused.asStateFlow()

    fun setPaused(list: TrackedList, paused: Boolean) {
        when (list) {
            TrackedList.HISTORY -> {
                prefs.edit().putBoolean(KEY_HISTORY, paused).apply()
                _historyPaused.value = paused
            }

            TrackedList.SEARCH_HISTORY -> {
                prefs.edit().putBoolean(KEY_SEARCH, paused).apply()
                _searchHistoryPaused.value = paused
            }
        }
    }

    fun canRecord(list: TrackedList, incognito: IncognitoState): Boolean {
        if (incognito.isEnabled) return false
        return when (list) {
            TrackedList.HISTORY -> !historyPaused.value
            TrackedList.SEARCH_HISTORY -> !searchHistoryPaused.value
        }
    }

    private companion object {
        const val PREFS_NAME = "vexo_tracking"
        const val KEY_HISTORY = "history_paused"
        const val KEY_SEARCH = "search_history_paused"
    }
}
