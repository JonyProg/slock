package com.jonyprog.slock.domain.unlock

import com.jonyprog.slock.domain.LockTriggerMode

/**
 * Pure Kotlin routing state machine translating floating bubble taps / long-presses
 * into LOCK_NOW or OPEN_MENU actions based on the selected [LockTriggerMode].
 */
class BubbleTapRouter(
    private val doubleTapWindowMs: Long = 320L
) {
    enum class Action {
        NONE,
        WAIT_FOR_DOUBLE_TAP,
        OPEN_MENU,
        LOCK_NOW
    }

    private var waitingSinceMs: Long = -1L

    fun reset() {
        waitingSinceMs = -1L
    }

    fun onShortTap(mode: LockTriggerMode, nowMs: Long): Action {
        return when (mode) {
            LockTriggerMode.MENU_TAP -> {
                reset()
                Action.OPEN_MENU
            }

            LockTriggerMode.SINGLE_TAP_LOCK -> {
                reset()
                Action.LOCK_NOW
            }

            LockTriggerMode.DOUBLE_TAP_LOCK -> {
                if (waitingSinceMs >= 0L && (nowMs - waitingSinceMs) in 0L..doubleTapWindowMs) {
                    reset()
                    Action.LOCK_NOW
                } else {
                    waitingSinceMs = nowMs
                    Action.WAIT_FOR_DOUBLE_TAP
                }
            }
        }
    }

    fun onDoubleTapTimeout(mode: LockTriggerMode, nowMs: Long): Action {
        if (mode != LockTriggerMode.DOUBLE_TAP_LOCK || waitingSinceMs < 0L) {
            return Action.NONE
        }
        return if (nowMs - waitingSinceMs >= doubleTapWindowMs) {
            reset()
            Action.OPEN_MENU
        } else {
            Action.NONE
        }
    }

    fun onLongPress(): Action {
        reset()
        return Action.OPEN_MENU
    }
}
