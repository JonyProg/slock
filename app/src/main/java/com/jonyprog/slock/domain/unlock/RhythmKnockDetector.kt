package com.jonyprog.slock.domain.unlock

/**
 * Pure state machine for the "Takt-Schlüssel" 2-1 secret rhythm unlock:
 *   Tap 1 -> (100..420 ms) -> Tap 2 -> (deliberate pause 260..950 ms) -> Tap 3 => UNLOCKED
 *
 * Random rapid tapping (< 260 ms after Tap 2) resets immediately to IDLE.
 */
class RhythmKnockDetector(
    private val doubleTapMinMs: Long = 100L,
    private val doubleTapMaxMs: Long = 420L,
    private val pauseMinMs: Long = 260L,
    private val pauseMaxMs: Long = 950L
) {
    enum class Phase {
        IDLE,
        TAP_1,
        DOUBLE_TAP_DONE,
        UNLOCKED
    }

    data class TapResult(
        val phase: Phase,
        val unlocked: Boolean = false,
        val doubleTapRecognized: Boolean = false
    )

    var phase: Phase = Phase.IDLE
        private set

    private var lastTapMs: Long = -1L

    fun reset() {
        phase = Phase.IDLE
        lastTapMs = -1L
    }

    fun onTap(nowMs: Long): TapResult {
        if (phase == Phase.UNLOCKED) {
            return TapResult(phase, unlocked = true)
        }

        val elapsed = if (lastTapMs >= 0L) nowMs - lastTapMs else Long.MAX_VALUE

        return when (phase) {
            Phase.IDLE -> {
                phase = Phase.TAP_1
                lastTapMs = nowMs
                TapResult(phase)
            }

            Phase.TAP_1 -> {
                if (elapsed in doubleTapMinMs..doubleTapMaxMs) {
                    phase = Phase.DOUBLE_TAP_DONE
                    lastTapMs = nowMs
                    TapResult(phase, doubleTapRecognized = true)
                } else {
                    // Restart sequence from this tap as Tap 1
                    phase = Phase.TAP_1
                    lastTapMs = nowMs
                    TapResult(phase)
                }
            }

            Phase.DOUBLE_TAP_DONE -> {
                when {
                    elapsed in pauseMinMs..pauseMaxMs -> {
                        phase = Phase.UNLOCKED
                        lastTapMs = nowMs
                        TapResult(phase, unlocked = true)
                    }
                    elapsed < pauseMinMs -> {
                        // Too fast / spam tap -> silently reset
                        reset()
                        TapResult(phase)
                    }
                    else -> {
                        // Pause expired -> start a fresh Tap 1
                        phase = Phase.TAP_1
                        lastTapMs = nowMs
                        TapResult(phase)
                    }
                }
            }

            Phase.UNLOCKED -> TapResult(phase, unlocked = true)
        }
    }
}
