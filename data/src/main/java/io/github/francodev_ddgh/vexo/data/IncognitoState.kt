package io.github.francodev_ddgh.vexo.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single in-memory gate for private browsing.
 *
 * Repositories, caches and cookie persistence consult this object before writing.
 * It deliberately starts disabled on every cold start.
 */
class IncognitoState {
    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    val isEnabled: Boolean
        get() = _enabled.value

    fun setEnabled(value: Boolean) {
        _enabled.value = value
    }

    fun resetForColdStart() {
        _enabled.value = false
    }

    inline fun <T> whenAllowed(default: T, block: () -> T): T =
        if (isEnabled) default else block()
}
