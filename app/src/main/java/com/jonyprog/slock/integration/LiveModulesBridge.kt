package com.jonyprog.slock.integration

import com.jonyprog.slock.domain.integration.RestTimerSnapshot
import com.jonyprog.slock.domain.integration.YouTubeAdStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory bridge connecting strictly scoped OS listener services
 * (El Rhino NotificationListener & YouTube AccessibilityService) to the overlay View.
 */
object LiveModulesBridge {
    private val _restTimerState = MutableStateFlow<RestTimerSnapshot?>(null)
    val restTimerState: StateFlow<RestTimerSnapshot?> = _restTimerState.asStateFlow()

    private val _youTubeAdState = MutableStateFlow<YouTubeAdStatus>(YouTubeAdStatus.NONE)
    val youTubeAdState: StateFlow<YouTubeAdStatus> = _youTubeAdState.asStateFlow()

    @Volatile
    var onSkipYouTubeAdRequest: (() -> Boolean)? = null

    fun updateRestTimer(snapshot: RestTimerSnapshot?) {
        _restTimerState.value = snapshot
    }

    fun updateYouTubeAdState(status: YouTubeAdStatus) {
        _youTubeAdState.value = status
    }

    fun requestSkipYouTubeAd(): Boolean = onSkipYouTubeAdRequest?.invoke() ?: false
}
