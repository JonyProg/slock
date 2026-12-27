package com.jonyprog.slock.domain.unlock

import kotlin.math.abs

/**
 * Pure state machine for the "Eclipse-Drehrad" unlock mechanism:
 * 1) Double-tap inside the Hour ("HH") zone within [doubleTapWindowMs] to arm the eclipse ring.
 * 2) Drag along the orbit ring around the Minute ("mm") center by at least [requiredSweepDegrees]
 *    (clockwise OR counter-clockwise).
 *
 * Accidental taps anywhere outside the hour zone give zero feedback and never arm the ring.
 */
class ChronoEclipseDetector(
    private val doubleTapWindowMs: Long = 450L,
    private val armTimeoutMs: Long = 4_500L,
    private val requiredSweepDegrees: Float = 180f,
    private val minOrbitRadiusFactor: Float = 0.45f,
    private val maxOrbitRadiusFactor: Float = 1.65f,
    private val directionReversalToleranceDeg: Float = 28f
) {
    enum class Phase {
        IDLE,
        FIRST_HOUR_TAP,
        ARMED,
        UNLOCKED
    }

    data class UpdateResult(
        val phase: Phase,
        val unlocked: Boolean = false,
        val armedJustNow: Boolean = false,
        val hapticTick: Boolean = false
    )

    var phase: Phase = Phase.IDLE
        private set

    var accumulatedDegrees: Float = 0f
        private set

    var sweepStartAngleDeg: Float = 0f
        private set

    private var firstTapMs: Long = -1L
    private var armedAtMs: Long = -1L
    private var lastAngleDeg: Float = 0f
    private var isTrackingRing: Boolean = false
    private var lastHapticStep: Int = 0

    val progressFraction: Float
        get() = (abs(accumulatedDegrees) / requiredSweepDegrees).coerceIn(0f, 1f)

    val hapticStepIndex: Int
        get() = (abs(accumulatedDegrees) / 30f).toInt()

    fun reset() {
        phase = Phase.IDLE
        accumulatedDegrees = 0f
        sweepStartAngleDeg = 0f
        firstTapMs = -1L
        armedAtMs = -1L
        lastAngleDeg = 0f
        isTrackingRing = false
        lastHapticStep = 0
    }

    fun checkTimeout(nowMs: Long): Boolean {
        if (phase == Phase.FIRST_HOUR_TAP && nowMs - firstTapMs > doubleTapWindowMs) {
            reset()
            return true
        }
        if (phase == Phase.ARMED && !isTrackingRing && nowMs - armedAtMs > armTimeoutMs) {
            reset()
            return true
        }
        return false
    }

    fun onDown(
        point: PointF2,
        nowMs: Long,
        hourZone: RectZone,
        minuteCenter: PointF2,
        orbitRadius: Float
    ): UpdateResult {
        checkTimeout(nowMs)

        return when (phase) {
            Phase.IDLE -> {
                if (hourZone.contains(point)) {
                    phase = Phase.FIRST_HOUR_TAP
                    firstTapMs = nowMs
                }
                UpdateResult(phase)
            }

            Phase.FIRST_HOUR_TAP -> {
                if (hourZone.contains(point) && (nowMs - firstTapMs) in 0L..doubleTapWindowMs) {
                    phase = Phase.ARMED
                    armedAtMs = nowMs
                    accumulatedDegrees = 0f
                    lastHapticStep = 0
                    UpdateResult(phase, armedJustNow = true)
                } else if (hourZone.contains(point)) {
                    firstTapMs = nowMs
                    UpdateResult(phase)
                } else {
                    reset()
                    UpdateResult(phase)
                }
            }

            Phase.ARMED -> {
                val dist = UnlockGeometry.distance(point, minuteCenter)
                val minR = orbitRadius * minOrbitRadiusFactor
                val maxR = orbitRadius * maxOrbitRadiusFactor
                if (dist in minR..maxR) {
                    isTrackingRing = true
                    accumulatedDegrees = 0f
                    lastHapticStep = 0
                    val angle = UnlockGeometry.angleDegrees(minuteCenter, point)
                    sweepStartAngleDeg = angle
                    lastAngleDeg = angle
                    armedAtMs = nowMs
                } else if (hourZone.contains(point)) {
                    // Refresh arm timeout silently if user taps hour again
                    armedAtMs = nowMs
                }
                UpdateResult(phase)
            }

            Phase.UNLOCKED -> UpdateResult(phase, unlocked = true)
        }
    }

    fun onMove(
        point: PointF2,
        nowMs: Long,
        minuteCenter: PointF2,
        orbitRadius: Float
    ): UpdateResult {
        if (phase != Phase.ARMED || !isTrackingRing) {
            checkTimeout(nowMs)
            return UpdateResult(phase)
        }

        val dist = UnlockGeometry.distance(point, minuteCenter)
        val minR = orbitRadius * (minOrbitRadiusFactor * 0.6f)
        val maxR = orbitRadius * (maxOrbitRadiusFactor * 1.25f)
        if (dist !in minR..maxR) {
            return UpdateResult(phase)
        }

        val angle = UnlockGeometry.angleDegrees(minuteCenter, point)
        val delta = UnlockGeometry.shortestSignedAngleDeltaDegrees(lastAngleDeg, angle)
        lastAngleDeg = angle
        armedAtMs = nowMs

        // If user reverses direction sharply after building progress, reset sweep cleanly
        val sameDirection = accumulatedDegrees == 0f || (accumulatedDegrees * delta >= 0f)
        if (!sameDirection && abs(delta) > directionReversalToleranceDeg) {
            accumulatedDegrees = delta
            sweepStartAngleDeg = angle
            lastHapticStep = 0
        } else {
            accumulatedDegrees += delta
        }

        val step = hapticStepIndex
        val tick = step > lastHapticStep
        if (tick) {
            lastHapticStep = step
        }

        return if (abs(accumulatedDegrees) >= requiredSweepDegrees) {
            phase = Phase.UNLOCKED
            isTrackingRing = false
            UpdateResult(phase, unlocked = true, hapticTick = true)
        } else {
            UpdateResult(phase, hapticTick = tick)
        }
    }

    fun onUp(nowMs: Long): UpdateResult {
        if (phase == Phase.ARMED && isTrackingRing) {
            isTrackingRing = false
            accumulatedDegrees = 0f
            lastHapticStep = 0
            armedAtMs = nowMs
        }
        return UpdateResult(phase, unlocked = phase == Phase.UNLOCKED)
    }
}
