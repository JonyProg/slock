package com.jonyprog.slock.domain

data class SlockConfig(
    val lockTriggerMode: LockTriggerMode = LockTriggerMode.MENU_TAP,
    val unlockMode: UnlockMode = UnlockMode.CHRONO_ECLIPSE,
    val dimOledScreen: Boolean = true,
    val showClock: Boolean = true,
    val hapticFeedback: Boolean = true,
    val enableElRhinoTimer: Boolean = true,
    val enableYouTubeAdSkip: Boolean = true,
    val bubbleXFraction: Float = 0.88f,
    val bubbleYFraction: Float = 0.42f,
    val hasCompletedOnboarding: Boolean = false
) {
    init {
        require(bubbleXFraction in 0f..1f) { "bubbleXFraction must be within 0..1" }
        require(bubbleYFraction in 0f..1f) { "bubbleYFraction must be within 0..1" }
    }
}
