package com.jonyprog.slock.integration

import com.jonyprog.slock.domain.integration.RestTimerSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory bridge connecting the strictly scoped El Rhino NotificationListenerService
 * to the pure-View OLED lock overlay.
 */
object LiveModulesBridge {
    private val _restTimerState = MutableStateFlow<RestTimerSnapshot?>(null)
    val restTimerState: StateFlow<RestTimerSnapshot?> = _restTimerState.asStateFlow()

    fun updateRestTimer(snapshot: RestTimerSnapshot?) {
        _restTimerState.value = snapshot
    }
}
