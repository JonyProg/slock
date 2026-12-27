package com.jonyprog.slock

import com.jonyprog.slock.domain.BurnInShiftCalculator
import com.jonyprog.slock.domain.LockPhase
import com.jonyprog.slock.domain.LockSessionState
import com.jonyprog.slock.domain.LockTriggerMode
import com.jonyprog.slock.domain.SlockConfig
import com.jonyprog.slock.domain.UnlockMode
import com.jonyprog.slock.domain.unlock.BubbleTapRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * L3 Deep Test Specification (Kotlin / JUnit 4)
 * Derived from: test_specs/1_Main/iflow_smoke_app_launch/smoke_app_launch.l2.py
 */
class SmokeAppLaunchTest {

    @Test
    fun initialState_isIdleWithoutLockTimestamp() {
        val state = LockSessionState()

        assertEquals(LockPhase.IDLE, state.phase)
        assertFalse(state.isLocked)
        assertNull(state.lockedAtEpochMillis)
    }

    @Test
    fun lock_transitionsIdleToLockedAndStoresTimestamp() {
        val locked = LockSessionState().lock(nowEpochMillis = 1_700_000_000_000L)

        assertEquals(LockPhase.LOCKED, locked.phase)
        assertTrue(locked.isLocked)
        assertEquals(1_700_000_000_000L, locked.lockedAtEpochMillis)
    }

    @Test
    fun lock_isIdempotentAndPreservesOriginalTimestamp() {
        val locked = LockSessionState().lock(nowEpochMillis = 1_000L)
        val lockedAgain = locked.lock(nowEpochMillis = 9_999L)

        assertEquals(locked, lockedAgain)
        assertEquals(1_000L, lockedAgain.lockedAtEpochMillis)
    }

    @Test
    fun unlock_transitionsLockedToIdleAndIsIdempotent() {
        val unlocked = LockSessionState().lock(500L).unlock()
        val unlockedAgain = unlocked.unlock()

        assertEquals(LockPhase.IDLE, unlocked.phase)
        assertFalse(unlocked.isLocked)
        assertNull(unlocked.lockedAtEpochMillis)
        assertEquals(unlocked, unlockedAgain)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invariant_idleWithTimestampIsRejected() {
        LockSessionState(phase = LockPhase.IDLE, lockedAtEpochMillis = 123L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invariant_lockedWithoutTimestampIsRejected() {
        LockSessionState(phase = LockPhase.LOCKED, lockedAtEpochMillis = null)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invariant_negativeTimestampIsRejected() {
        LockSessionState().lock(nowEpochMillis = -1L)
    }

    @Test
    fun configDefaults_useMenuTapChronoEclipseAndValidBubbleBounds() {
        val cfg = SlockConfig()
        assertEquals(LockTriggerMode.MENU_TAP, cfg.lockTriggerMode)
        assertEquals(UnlockMode.CHRONO_ECLIPSE, cfg.unlockMode)
        assertTrue(cfg.dimOledScreen)
        assertTrue(cfg.showClock)
        assertTrue(cfg.hapticFeedback)
        assertFalse(cfg.hasCompletedOnboarding)
        assertTrue(cfg.bubbleXFraction in 0f..1f)
        assertTrue(cfg.bubbleYFraction in 0f..1f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun configInvariant_rejectsOutOfBoundsBubbleX() {
        SlockConfig(bubbleXFraction = 1.2f)
    }

    @Test
    fun burnInShift_staysWithinBoundsAndChangesOverTime() {
        val maxX = 10f
        val maxY = 14f
        for (minute in 0L..500L) {
            val (dx, dy) = BurnInShiftCalculator.offsetDpForMinute(minute, maxX, maxY)
            assertTrue("dx=$dx out of bounds", abs(dx) <= maxX + 0.001f)
            assertTrue("dy=$dy out of bounds", abs(dy) <= maxY + 0.001f)
        }
        val t0 = BurnInShiftCalculator.offsetDpForMinute(0L)
        val t10 = BurnInShiftCalculator.offsetDpForMinute(10L)
        assertNotEquals(t0, t10)
    }

    // --- BubbleTapRouter (Sperrmethode) ---

    @Test
    fun bubbleTapRouter_menuTapAlwaysOpensMenu() {
        val router = BubbleTapRouter()
        assertEquals(BubbleTapRouter.Action.OPEN_MENU, router.onShortTap(LockTriggerMode.MENU_TAP, 0L))
        assertEquals(BubbleTapRouter.Action.OPEN_MENU, router.onLongPress())
    }

    @Test
    fun bubbleTapRouter_singleTapLocksAndLongPressOpensMenu() {
        val router = BubbleTapRouter()
        assertEquals(BubbleTapRouter.Action.LOCK_NOW, router.onShortTap(LockTriggerMode.SINGLE_TAP_LOCK, 0L))
        assertEquals(BubbleTapRouter.Action.OPEN_MENU, router.onLongPress())
    }

    @Test
    fun bubbleTapRouter_doubleTapLocksWithinWindow() {
        val router = BubbleTapRouter(doubleTapWindowMs = 320L)
        assertEquals(
            BubbleTapRouter.Action.WAIT_FOR_DOUBLE_TAP,
            router.onShortTap(LockTriggerMode.DOUBLE_TAP_LOCK, 100L)
        )
        assertEquals(
            BubbleTapRouter.Action.LOCK_NOW,
            router.onShortTap(LockTriggerMode.DOUBLE_TAP_LOCK, 350L)
        )
    }

    @Test
    fun bubbleTapRouter_singleTapTimeoutOpensMenuInDoubleTapMode() {
        val router = BubbleTapRouter(doubleTapWindowMs = 320L)
        assertEquals(
            BubbleTapRouter.Action.WAIT_FOR_DOUBLE_TAP,
            router.onShortTap(LockTriggerMode.DOUBLE_TAP_LOCK, 100L)
        )
        assertEquals(
            BubbleTapRouter.Action.NONE,
            router.onDoubleTapTimeout(LockTriggerMode.DOUBLE_TAP_LOCK, 250L)
        )
        assertEquals(
            BubbleTapRouter.Action.OPEN_MENU,
            router.onDoubleTapTimeout(LockTriggerMode.DOUBLE_TAP_LOCK, 430L)
        )
    }

    @Test
    fun bubbleTapRouter_longPressCancelsPendingDoubleTapAndOpensMenu() {
        val router = BubbleTapRouter(doubleTapWindowMs = 320L)
        router.onShortTap(LockTriggerMode.DOUBLE_TAP_LOCK, 100L)
        assertEquals(BubbleTapRouter.Action.OPEN_MENU, router.onLongPress())
        assertEquals(
            BubbleTapRouter.Action.NONE,
            router.onDoubleTapTimeout(LockTriggerMode.DOUBLE_TAP_LOCK, 500L)
        )
    }
}
