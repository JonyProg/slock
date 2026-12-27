package com.jonyprog.slock.domain.unlock

/**
 * Pure state machine for the "Stunden-Brücke" one-handed unlock:
 * 1) Press & hold inside Hour ("HH") zone for [hourHoldMs].
 * 2) Without lifting, glide into Minute ("mm") zone.
 * 3) Hold inside Minute zone for [minuteHoldMs] -> UNLOCKED.
 */
class HourToMinuteHoldDetector(
    private val hourHoldMs: Long = 550L,
    private val minuteHoldMs: Long = 350L
) {
    enum class Phase {
        IDLE,
        HOLDING_HOUR,
        HOUR_ARMED,
        HOLDING_MINUTE,
        UNLOCKED
    }

    data class UpdateResult(
        val phase: Phase,
        val unlocked: Boolean = false,
        val hourArmedJustNow: Boolean = false
    )

    var phase: Phase = Phase.IDLE
        private set

    private var stageEnteredMs: Long = -1L

    fun reset() {
        phase = Phase.IDLE
        stageEnteredMs = -1L
    }

    fun minuteHoldProgress(nowMs: Long): Float {
        if (phase != Phase.HOLDING_MINUTE || stageEnteredMs < 0L) return 0f
        return ((nowMs - stageEnteredMs).toFloat() / minuteHoldMs.toFloat()).coerceIn(0f, 1f)
    }

    fun hourHoldProgress(nowMs: Long): Float {
        if (phase == Phase.HOUR_ARMED || phase == Phase.HOLDING_MINUTE || phase == Phase.UNLOCKED) return 1f
        if (phase != Phase.HOLDING_HOUR || stageEnteredMs < 0L) return 0f
        return ((nowMs - stageEnteredMs).toFloat() / hourHoldMs.toFloat()).coerceIn(0f, 1f)
    }

    fun onDown(point: PointF2, nowMs: Long, hourZone: RectZone): UpdateResult {
        return if (hourZone.contains(point)) {
            phase = Phase.HOLDING_HOUR
            stageEnteredMs = nowMs
            UpdateResult(phase)
        } else {
            reset()
            UpdateResult(phase)
        }
    }

    fun onMove(
        point: PointF2,
        nowMs: Long,
        hourZone: RectZone,
        minuteZone: RectZone
    ): UpdateResult {
        return when (phase) {
            Phase.HOLDING_HOUR -> {
                if (!hourZone.contains(point)) {
                    reset()
                    UpdateResult(phase)
                } else if (nowMs - stageEnteredMs >= hourHoldMs) {
                    phase = Phase.HOUR_ARMED
                    stageEnteredMs = nowMs
                    UpdateResult(phase, hourArmedJustNow = true)
                } else {
                    UpdateResult(phase)
                }
            }

            Phase.HOUR_ARMED -> {
                if (minuteZone.contains(point)) {
                    phase = Phase.HOLDING_MINUTE
                    stageEnteredMs = nowMs
                }
                UpdateResult(phase)
            }

            Phase.HOLDING_MINUTE -> {
                if (!minuteZone.contains(point)) {
                    phase = Phase.HOUR_ARMED
                    stageEnteredMs = nowMs
                    UpdateResult(phase)
                } else if (nowMs - stageEnteredMs >= minuteHoldMs) {
                    phase = Phase.UNLOCKED
                    UpdateResult(phase, unlocked = true)
                } else {
                    UpdateResult(phase)
                }
            }

            Phase.IDLE, Phase.UNLOCKED -> UpdateResult(phase, unlocked = phase == Phase.UNLOCKED)
        }
    }

    /** Called periodically by a frame/handler tick while the finger rests still. */
    fun onTick(nowMs: Long): UpdateResult {
        return when (phase) {
            Phase.HOLDING_HOUR -> {
                if (nowMs - stageEnteredMs >= hourHoldMs) {
                    phase = Phase.HOUR_ARMED
                    stageEnteredMs = nowMs
                    UpdateResult(phase, hourArmedJustNow = true)
                } else {
                    UpdateResult(phase)
                }
            }

            Phase.HOLDING_MINUTE -> {
                if (nowMs - stageEnteredMs >= minuteHoldMs) {
                    phase = Phase.UNLOCKED
                    UpdateResult(phase, unlocked = true)
                } else {
                    UpdateResult(phase)
                }
            }

            else -> UpdateResult(phase, unlocked = phase == Phase.UNLOCKED)
        }
    }

    fun onUp(): UpdateResult {
        if (phase != Phase.UNLOCKED) {
            reset()
        }
        return UpdateResult(phase, unlocked = phase == Phase.UNLOCKED)
    }
}
