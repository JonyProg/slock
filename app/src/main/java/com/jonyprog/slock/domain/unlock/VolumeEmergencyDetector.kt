package com.jonyprog.slock.domain.unlock

/**
 * Hardware failsafe: pressing Volume Down [requiredPresses] times within [windowMs]
 * always unlocks the black screen overlay cleanly.
 */
class VolumeEmergencyDetector(
    private val requiredPresses: Int = 5,
    private val windowMs: Long = 2_500L
) {
    private val pressTimestamps = ArrayDeque<Long>()

    fun reset() {
        pressTimestamps.clear()
    }

    fun onVolumeDown(nowMs: Long): Boolean {
        while (pressTimestamps.isNotEmpty() && nowMs - pressTimestamps.first() > windowMs) {
            pressTimestamps.removeFirst()
        }
        pressTimestamps.addLast(nowMs)
        return if (pressTimestamps.size >= requiredPresses) {
            pressTimestamps.clear()
            true
        } else {
            false
        }
    }
}
