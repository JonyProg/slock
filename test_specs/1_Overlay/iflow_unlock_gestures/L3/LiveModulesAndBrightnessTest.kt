package com.jonyprog.slock

import com.jonyprog.slock.domain.AdaptiveBrightnessCalculator
import com.jonyprog.slock.domain.integration.ElRhinoRestTimerParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L3 unit tests for Adaptive Lux Brightness and El Rhino Satzpause parser
 * (including seamless negative overtime counting after 00:00).
 */
class LiveModulesAndBrightnessTest {

    // --- AdaptiveBrightnessCalculator ---

    @Test
    fun adaptiveBrightness_mapsAllFourLuxTiersMonotonically() {
        val night = AdaptiveBrightnessCalculator.levelsForLux(1f)
        val dim = AdaptiveBrightnessCalculator.levelsForLux(20f)
        val gym = AdaptiveBrightnessCalculator.levelsForLux(120f)
        val bright = AdaptiveBrightnessCalculator.levelsForLux(600f)

        assertTrue(night.windowBrightness < dim.windowBrightness)
        assertTrue(dim.windowBrightness < gym.windowBrightness)
        assertTrue(gym.windowBrightness < bright.windowBrightness)
        assertTrue(night.clockAlpha < dim.clockAlpha)
        assertTrue(dim.clockAlpha < gym.clockAlpha)
        assertTrue(gym.clockAlpha < bright.clockAlpha)
    }

    @Test
    fun adaptiveBrightness_smoothingHandlesInitialAndInvalidInputs() {
        assertEquals(100f, AdaptiveBrightnessCalculator.smoothLux(null, 100f), 0.01f)
        assertEquals(0f, AdaptiveBrightnessCalculator.smoothLux(null, -10f), 0.01f)
        assertEquals(0f, AdaptiveBrightnessCalculator.smoothLux(null, Float.NaN), 0.01f)
        val smoothed = AdaptiveBrightnessCalculator.smoothLux(100f, 200f, factor = 0.25f)
        assertEquals(125f, smoothed, 0.01f)
    }

    @Test
    fun adaptiveBrightness_fixedLevelsUseSystemOverrideNone() {
        val fixed = AdaptiveBrightnessCalculator.fixedLevels()
        assertEquals(-1f, fixed.windowBrightness, 0.001f)
        assertTrue(fixed.clockAlpha in 200..255)
    }

    // --- ElRhinoRestTimerParser ---

    @Test
    fun elRhinoParser_ignoresOtherPackages() {
        val parsed = ElRhinoRestTimerParser.parseActiveNotification(
            packageName = "com.example.other",
            notificationId = 999,
            channelId = ElRhinoRestTimerParser.TIMER_CHANNEL_ID,
            endTimeEpochMs = 100_000L,
            title = "Satzpause",
            nowEpochMs = 10_000L
        )
        assertNull(parsed)
    }

    @Test
    fun elRhinoParser_parsesActiveTimerFormatsAndComputesProgress() {
        val now = 1_000_000L
        val snap = ElRhinoRestTimerParser.parseActiveNotification(
            packageName = ElRhinoRestTimerParser.EL_RHINO_PACKAGE,
            notificationId = ElRhinoRestTimerParser.TIMER_NOTIFICATION_ID,
            channelId = ElRhinoRestTimerParser.TIMER_CHANNEL_ID,
            endTimeEpochMs = now + 90_000L,
            title = "Satzpause",
            nowEpochMs = now
        )
        assertNotNull(snap)
        assertFalse(snap!!.isExpired)
        assertEquals(90, snap.initialDurationSec)
        assertEquals(90, ElRhinoRestTimerParser.remainingSeconds(snap, now))
        assertEquals(90, ElRhinoRestTimerParser.signedRemainingSeconds(snap, now))
        assertEquals("01:30", ElRhinoRestTimerParser.formatCountdown(90))
        assertEquals("00:09", ElRhinoRestTimerParser.formatCountdown(9))
        assertEquals("00:00", ElRhinoRestTimerParser.formatCountdown(0))
        assertEquals(0.5f, ElRhinoRestTimerParser.progressFraction(snap, now + 45_000L), 0.02f)
    }

    @Test
    fun elRhinoParser_countsNegativeOvertimeContinuouslyAfterExpiry() {
        val endMs = 2_000_000L
        val active = ElRhinoRestTimerParser.parseActiveNotification(
            packageName = ElRhinoRestTimerParser.EL_RHINO_PACKAGE,
            notificationId = ElRhinoRestTimerParser.TIMER_NOTIFICATION_ID,
            channelId = ElRhinoRestTimerParser.TIMER_CHANNEL_ID,
            endTimeEpochMs = endMs,
            title = "Satzpause",
            nowEpochMs = endMs - 60_000L
        )!!

        // Alert notification (998) posted 5s after expiry preserves original endTimeEpochMs!
        val expired = ElRhinoRestTimerParser.parseActiveNotification(
            packageName = ElRhinoRestTimerParser.EL_RHINO_PACKAGE,
            notificationId = ElRhinoRestTimerParser.EXPIRED_ALERT_ID,
            channelId = ElRhinoRestTimerParser.ALERT_CHANNEL_ID,
            endTimeEpochMs = endMs + 5_000L,
            title = "Pause beendet",
            nowEpochMs = endMs + 5_000L,
            previous = active
        )!!

        assertTrue(expired.isExpired)
        assertEquals(endMs, expired.endTimeEpochMs)
        assertEquals(0, ElRhinoRestTimerParser.signedRemainingSeconds(expired, endMs))
        assertEquals(-1, ElRhinoRestTimerParser.signedRemainingSeconds(expired, endMs + 1_200L))
        assertEquals(-45, ElRhinoRestTimerParser.signedRemainingSeconds(expired, endMs + 45_500L))
        assertEquals(-72, ElRhinoRestTimerParser.signedRemainingSeconds(expired, endMs + 72_100L))
        assertEquals("-00:01", ElRhinoRestTimerParser.formatCountdown(-1))
        assertEquals("-00:45", ElRhinoRestTimerParser.formatCountdown(-45))
        assertEquals("-01:12", ElRhinoRestTimerParser.formatCountdown(-72))
        assertFalse(ElRhinoRestTimerParser.shouldHideExpired(expired, endMs + 120_000L))
        assertTrue(ElRhinoRestTimerParser.shouldHideExpired(expired, endMs + 31L * 60L * 1_000L))
    }

    @Test
    fun elRhinoParser_distinguishesEarlyCancelFromNormalExpiry() {
        val endMs = 5_000_000L
        val active = ElRhinoRestTimerParser.parseActiveNotification(
            packageName = ElRhinoRestTimerParser.EL_RHINO_PACKAGE,
            notificationId = ElRhinoRestTimerParser.TIMER_NOTIFICATION_ID,
            channelId = ElRhinoRestTimerParser.TIMER_CHANNEL_ID,
            endTimeEpochMs = endMs,
            title = "Satzpause",
            nowEpochMs = endMs - 60_000L
        )!!

        assertTrue(ElRhinoRestTimerParser.isEarlyCancel(active, endMs - 20_000L))
        assertFalse(ElRhinoRestTimerParser.isEarlyCancel(active, endMs - 500L))
        assertFalse(ElRhinoRestTimerParser.isEarlyCancel(active, endMs + 1_000L))
    }
}
