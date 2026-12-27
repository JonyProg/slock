package com.jonyprog.slock.domain

enum class LockPhase {
    IDLE,
    LOCKED
}

enum class OverlayServiceState {
    STOPPED,
    FLOATING_BUBBLE,
    BLACK_LOCK
}

data class LockSessionState(
    val phase: LockPhase = LockPhase.IDLE,
    val lockedAtEpochMillis: Long? = null
) {
    init {
        if (phase == LockPhase.IDLE) {
            require(lockedAtEpochMillis == null) {
                "lockedAtEpochMillis must be null while phase is IDLE"
            }
        } else {
            require(lockedAtEpochMillis != null && lockedAtEpochMillis >= 0L) {
                "lockedAtEpochMillis must be non-negative while phase is LOCKED"
            }
        }
    }

    val isLocked: Boolean
        get() = phase == LockPhase.LOCKED

    fun lock(nowEpochMillis: Long): LockSessionState {
        require(nowEpochMillis >= 0L) { "Timestamp must be non-negative" }
        return if (phase == LockPhase.LOCKED) {
            this
        } else {
            copy(phase = LockPhase.LOCKED, lockedAtEpochMillis = nowEpochMillis)
        }
    }

    fun unlock(): LockSessionState = copy(phase = LockPhase.IDLE, lockedAtEpochMillis = null)
}
