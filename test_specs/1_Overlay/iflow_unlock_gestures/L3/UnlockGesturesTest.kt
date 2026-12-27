package com.jonyprog.slock

import com.jonyprog.slock.domain.unlock.ChronoEclipseDetector
import com.jonyprog.slock.domain.unlock.HourToMinuteHoldDetector
import com.jonyprog.slock.domain.unlock.PointF2
import com.jonyprog.slock.domain.unlock.RectZone
import com.jonyprog.slock.domain.unlock.RhythmKnockDetector
import com.jonyprog.slock.domain.unlock.UnlockGeometry
import com.jonyprog.slock.domain.unlock.VolumeEmergencyDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/**
 * L3 Deep Test Specification (Kotlin / JUnit 4)
 * Derived from: test_specs/1_Overlay/iflow_unlock_gestures/unlock_gestures.l2.py
 */
class UnlockGesturesTest {

    private val hourZone = RectZone(left = 100f, top = 100f, right = 300f, bottom = 300f)
    private val hourCenter = PointF2(200f, 200f)
    private val minuteZone = RectZone(left = 100f, top = 400f, right = 300f, bottom = 600f)
    private val minuteCenter = PointF2(200f, 500f)
    private val orbitRadius = 150f

    private fun orbitPoint(angleDeg: Float, radius: Float = orbitRadius): PointF2 {
        val rad = Math.toRadians(angleDeg.toDouble())
        return PointF2(
            x = minuteCenter.x + (cos(rad) * radius).toFloat(),
            y = minuteCenter.y + (sin(rad) * radius).toFloat()
        )
    }

    // --- Geometry ---

    @Test
    fun shortestAngleDelta_handlesWrapAroundCleanly() {
        assertEquals(20f, UnlockGeometry.shortestSignedAngleDeltaDegrees(170f, -170f), 0.01f)
        assertEquals(-20f, UnlockGeometry.shortestSignedAngleDeltaDegrees(-170f, 170f), 0.01f)
        assertEquals(90f, UnlockGeometry.shortestSignedAngleDeltaDegrees(0f, 90f), 0.01f)
    }

    // --- ChronoEclipseDetector ---

    @Test
    fun chrono_strayTapsOutsideHourZoneAreIgnored() {
        val d = ChronoEclipseDetector()
        d.onDown(PointF2(10f, 10f), 0L, hourZone, minuteCenter, orbitRadius)
        d.onUp(50L)
        d.onDown(PointF2(10f, 10f), 150L, hourZone, minuteCenter, orbitRadius)
        assertEquals(ChronoEclipseDetector.Phase.IDLE, d.phase)
    }

    @Test
    fun chrono_doubleTapHourArmsRingAnd180ClockwiseUnlocks() {
        val d = ChronoEclipseDetector()
        d.onDown(hourCenter, 0L, hourZone, minuteCenter, orbitRadius)
        d.onUp(40L)
        val armed = d.onDown(hourCenter, 220L, hourZone, minuteCenter, orbitRadius)
        assertTrue(armed.armedJustNow)
        assertEquals(ChronoEclipseDetector.Phase.ARMED, d.phase)
        d.onUp(260L)

        // Start dragging on orbit at 0 deg and sweep clockwise across 180 deg
        d.onDown(orbitPoint(0f), 400L, hourZone, minuteCenter, orbitRadius)
        var unlocked = false
        var ticks = 0
        for (deg in 20..180 step 20) {
            val res = d.onMove(orbitPoint(deg.toFloat()), 400L + deg * 2L, minuteCenter, orbitRadius)
            if (res.hapticTick) ticks++
            if (res.unlocked) unlocked = true
        }
        assertTrue(unlocked)
        assertTrue(ticks >= 5)
        assertEquals(ChronoEclipseDetector.Phase.UNLOCKED, d.phase)
    }

    @Test
    fun chrono_counterClockwiseCrossMeridianUnlocks() {
        val d = ChronoEclipseDetector()
        d.onDown(hourCenter, 0L, hourZone, minuteCenter, orbitRadius)
        d.onUp(30L)
        d.onDown(hourCenter, 200L, hourZone, minuteCenter, orbitRadius)
        d.onUp(230L)

        // Cross the -180/+180 meridian counter-clockwise: -120 -> -150 -> 180 -> 150 -> 120 -> 90 -> 60
        val angles = listOf(-120f, -150f, 180f, 150f, 120f, 90f, 60f)
        d.onDown(orbitPoint(angles.first()), 400L, hourZone, minuteCenter, orbitRadius)
        var unlocked = false
        for (i in 1 until angles.size) {
            val res = d.onMove(orbitPoint(angles[i]), 400L + i * 50L, minuteCenter, orbitRadius)
            if (res.unlocked) unlocked = true
        }
        assertTrue(unlocked)
    }

    @Test
    fun chrono_shortSweepResetsProgressOnLiftAndTimesOut() {
        val d = ChronoEclipseDetector(armTimeoutMs = 4_000L)
        d.onDown(hourCenter, 0L, hourZone, minuteCenter, orbitRadius)
        d.onUp(20L)
        d.onDown(hourCenter, 150L, hourZone, minuteCenter, orbitRadius)
        d.onUp(180L)

        d.onDown(orbitPoint(0f), 300L, hourZone, minuteCenter, orbitRadius)
        d.onMove(orbitPoint(60f), 350L, minuteCenter, orbitRadius)
        assertTrue(d.progressFraction > 0.2f)
        d.onUp(400L)
        assertEquals(0f, d.progressFraction, 0.001f)
        assertEquals(ChronoEclipseDetector.Phase.ARMED, d.phase)

        assertTrue(d.checkTimeout(5_000L))
        assertEquals(ChronoEclipseDetector.Phase.IDLE, d.phase)
    }

    @Test
    fun chrono_slowDoubleTapDoesNotArm() {
        val d = ChronoEclipseDetector(doubleTapWindowMs = 450L)
        d.onDown(hourCenter, 0L, hourZone, minuteCenter, orbitRadius)
        d.onUp(20L)
        val res = d.onDown(hourCenter, 700L, hourZone, minuteCenter, orbitRadius)
        assertFalse(res.armedJustNow)
        assertEquals(ChronoEclipseDetector.Phase.FIRST_HOUR_TAP, d.phase)
    }

    // --- RhythmKnockDetector ---

    @Test
    fun rhythm_valid2_1SecretPatternUnlocks() {
        val d = RhythmKnockDetector()
        assertFalse(d.onTap(0L).unlocked)
        val second = d.onTap(200L)
        assertTrue(second.doubleTapRecognized)
        assertFalse(second.unlocked)
        val third = d.onTap(650L) // pause = 450ms inside 260..950ms
        assertTrue(third.unlocked)
        assertEquals(RhythmKnockDetector.Phase.UNLOCKED, d.phase)
    }

    @Test
    fun rhythm_rapidSpamResetsToIdle() {
        val d = RhythmKnockDetector()
        d.onTap(0L)
        d.onTap(180L)
        val spam = d.onTap(300L) // pause = 120ms (< 260ms) -> spam rejected
        assertFalse(spam.unlocked)
        assertEquals(RhythmKnockDetector.Phase.IDLE, d.phase)
    }

    @Test
    fun rhythm_expiredPauseStartsFreshTap1() {
        val d = RhythmKnockDetector()
        d.onTap(0L)
        d.onTap(200L)
        val late = d.onTap(1_500L) // pause = 1300ms (> 950ms)
        assertFalse(late.unlocked)
        assertEquals(RhythmKnockDetector.Phase.TAP_1, d.phase)
    }

    // --- HourToMinuteHoldDetector ---

    @Test
    fun holdBridge_hourHoldThenSlideToMinuteHoldUnlocks() {
        val d = HourToMinuteHoldDetector(hourHoldMs = 550L, minuteHoldMs = 350L)
        d.onDown(hourCenter, 0L, hourZone)
        assertEquals(HourToMinuteHoldDetector.Phase.HOLDING_HOUR, d.phase)

        assertFalse(d.onTick(400L).hourArmedJustNow)
        assertTrue(d.onTick(600L).hourArmedJustNow)
        assertEquals(HourToMinuteHoldDetector.Phase.HOUR_ARMED, d.phase)

        d.onMove(minuteCenter, 750L, hourZone, minuteZone)
        assertEquals(HourToMinuteHoldDetector.Phase.HOLDING_MINUTE, d.phase)

        assertFalse(d.onTick(950L).unlocked)
        assertTrue(d.onTick(1_150L).unlocked)
        assertEquals(HourToMinuteHoldDetector.Phase.UNLOCKED, d.phase)
    }

    @Test
    fun holdBridge_liftingEarlyResetsToIdle() {
        val d = HourToMinuteHoldDetector()
        d.onDown(hourCenter, 0L, hourZone)
        d.onTick(600L)
        d.onUp()
        assertEquals(HourToMinuteHoldDetector.Phase.IDLE, d.phase)
    }

    @Test
    fun holdBridge_startingOutsideHourZoneDoesNothing() {
        val d = HourToMinuteHoldDetector()
        d.onDown(minuteCenter, 0L, hourZone)
        assertEquals(HourToMinuteHoldDetector.Phase.IDLE, d.phase)
    }

    // --- VolumeEmergencyDetector ---

    @Test
    fun emergency_fivePressesWithinWindowUnlock() {
        val d = VolumeEmergencyDetector(requiredPresses = 5, windowMs = 2_500L)
        assertFalse(d.onVolumeDown(0L))
        assertFalse(d.onVolumeDown(300L))
        assertFalse(d.onVolumeDown(600L))
        assertFalse(d.onVolumeDown(900L))
        assertTrue(d.onVolumeDown(1_200L))
    }

    @Test
    fun emergency_oldPressesExpireOutOfWindow() {
        val d = VolumeEmergencyDetector(requiredPresses = 5, windowMs = 2_000L)
        assertFalse(d.onVolumeDown(0L))
        assertFalse(d.onVolumeDown(200L))
        assertFalse(d.onVolumeDown(3_000L))
        assertFalse(d.onVolumeDown(3_200L))
        assertFalse(d.onVolumeDown(3_400L))
        assertFalse(d.onVolumeDown(3_600L))
        assertTrue(d.onVolumeDown(3_800L))
    }
}
