package com.jonyprog.slock

import com.jonyprog.slock.domain.AdaptiveBrightnessCalculator
import com.jonyprog.slock.domain.integration.ElRhinoRestTimerParser
import com.jonyprog.slock.domain.integration.YouTubeAdStatus
import com.jonyprog.slock.domain.integration.YouTubeSkipNodeMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L3 unit tests for Adaptive Lux Brightness, El Rhino Satzpause parser,
 * and YouTube Skip-Ad accessibility node matcher.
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
        assertEquals("01:30", ElRhinoRestTimerParser.formatCountdown(90))
        assertEquals("00:09", ElRhinoRestTimerParser.formatCountdown(9))
        assertEquals(0.5f, ElRhinoRestTimerParser.progressFraction(snap, now + 45_000L), 0.02f)
    }

    @Test
    fun elRhinoParser_handlesExpiredNotificationAndAutoHideWindow() {
        val now = 2_000_000L
        val expired = ElRhinoRestTimerParser.parseActiveNotification(
            packageName = ElRhinoRestTimerParser.EL_RHINO_PACKAGE,
            notificationId = ElRhinoRestTimerParser.EXPIRED_ALERT_ID,
            channelId = ElRhinoRestTimerParser.ALERT_CHANNEL_ID,
            endTimeEpochMs = now,
            title = "Pause beendet",
            nowEpochMs = now
        )
        assertNotNull(expired)
        assertTrue(expired!!.isExpired)
        assertEquals("BEREIT", expired.label)
        assertFalse(ElRhinoRestTimerParser.shouldHideExpired(expired, now + 3_000L, holdMs = 6_000L))
        assertTrue(ElRhinoRestTimerParser.shouldHideExpired(expired, now + 6_500L, holdMs = 6_000L))
    }

    // --- YouTubeSkipNodeMatcher ---

    @Test
    fun youtubeMatcher_recognizesGermanAndEnglishSkipButtons() {
        assertEquals(
            YouTubeAdStatus.SKIPPABLE,
            YouTubeSkipNodeMatcher.classifyNode(
                resourceId = null,
                text = "Werbung überspringen",
                contentDescription = null,
                isClickable = true
            )
        )
        assertEquals(
            YouTubeAdStatus.SKIPPABLE,
            YouTubeSkipNodeMatcher.classifyNode(
                resourceId = null,
                text = "Überspringen",
                contentDescription = null,
                isClickable = true
            )
        )
        assertEquals(
            YouTubeAdStatus.SKIPPABLE,
            YouTubeSkipNodeMatcher.classifyNode(
                resourceId = "com.google.android.youtube:id/skip_ad_button",
                text = null,
                contentDescription = "Skip ad",
                isClickable = true
            )
        )
    }

    @Test
    fun youtubeMatcher_extractsCountdownAndDoesNotMarkSkippableEarly() {
        val statusDe = YouTubeSkipNodeMatcher.classifyNode(
            resourceId = "com.google.android.youtube:id/skip_ad_button_text",
            text = "Überspringen in 4",
            contentDescription = null,
            isClickable = false
        )
        assertEquals(YouTubeAdStatus.COUNTDOWN(4), statusDe)

        val statusEn = YouTubeSkipNodeMatcher.classifyNode(
            resourceId = null,
            text = "Skip in 3",
            contentDescription = null,
            isClickable = false
        )
        assertEquals(YouTubeAdStatus.COUNTDOWN(3), statusEn)
    }

    @Test
    fun youtubeMatcher_ignoresNormalVideoTitles() {
        assertEquals(
            YouTubeAdStatus.NONE,
            YouTubeSkipNodeMatcher.classifyNode(
                resourceId = "com.google.android.youtube:id/title",
                text = "Bankdrücken Technik Tutorial 10 Minuten",
                contentDescription = null,
                isClickable = true
            )
        )
    }
}
