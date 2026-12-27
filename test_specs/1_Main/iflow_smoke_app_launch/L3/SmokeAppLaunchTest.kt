package com.jonyprog.slock

import com.jonyprog.slock.domain.LockPhase
import com.jonyprog.slock.domain.LockSessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
        val initial = LockSessionState()
        val locked = initial.lock(nowEpochMillis = 1_700_000_000_000L)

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
        val unlocked = LockSessionState()
            .lock(nowEpochMillis = 500L)
            .unlock()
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
    fun boundary_zeroTimestampIsAccepted() {
        val locked = LockSessionState().lock(nowEpochMillis = 0L)

        assertTrue(locked.isLocked)
        assertEquals(0L, locked.lockedAtEpochMillis)
    }
}
