# L3 Deep Test Specification Standard (Automated Kotlin / JUnit 4 Tests)

## 1. Purpose & Agent Ownership

Layer 3 (L3) is **100% owned and engineered by the Agent**.
While L1 verifies the user experience on device glass and L2 defines the technical logic and invariants, **L3 provides fast, automated, isolated verification of internal logic, security constraints, and edge cases**.

- **Format**: Native Kotlin JUnit 4 test files (`test_specs/1_<screen>/<iflow>/L3/<FlowName>Test.kt`).
- **Owner**: **Agent** (autonomous derivation from L2, implementation, and execution).
- **Execution Target**: Gradle unit test runner (`.\gradlew.bat testDebugUnitTest`), headless, zero emulator/device required.
- **Auto-Discovery**: `app/build.gradle.kts` automatically registers every active `test_specs/**/L3` directory (excluding `3_temp` and `_archive`) into the `test` sourceSet.

---

## 2. Derivation Pipeline (L2 -> L3)

Every L3 test suite systematically covers four categories derived from its companion `.l2.py`:

1. **System Invariants**: Invalid state combinations are rejected (e.g. `IDLE` with non-null `lockedAtEpochMillis`, `LOCKED` with negative timestamp).
2. **Algorithms & Heuristics**: Unlock gesture matching, timing windows, debounce logic, timeout calculations.
3. **State Machine Transitions**: Valid/idempotent/invalid transitions (`IDLE -> LOCKED -> IDLE`, double-lock, double-unlock).
4. **Tricky Edge Cases & Safety**: Rapid repeated events, clock boundaries (`0L`, `Long.MAX_VALUE`), interrupted lifecycles, zero-leak resource cleanup contracts.

---

## 3. Execution Commands

```powershell
# Run all L3 Kotlin tests (plus any unit tests in app/src/test)
.\gradlew.bat testDebugUnitTest

# Run a single L3 test class
.\gradlew.bat testDebugUnitTest --tests "com.jonyprog.slock.SmokeAppLaunchTest"

# Inspect XML reports
Get-ChildItem app\build\test-results\testDebugUnitTest\*.xml
```

### Isolation Rules:
- Zero network I/O, zero Android emulator dependency, zero real system overlays.
- Keep domain logic and state machines in pure Kotlin classes (`com.jonyprog.slock.domain.*`) so L3 tests run in milliseconds.

---

## 4. Concrete L3 Blueprint Example

```kotlin
package com.jonyprog.slock

import com.jonyprog.slock.domain.LockPhase
import com.jonyprog.slock.domain.LockSessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmokeAppLaunchTest {

    @Test
    fun initialState_isIdleWithoutLockTimestamp() {
        val state = LockSessionState()
        assertEquals(LockPhase.IDLE, state.phase)
        assertFalse(state.isLocked)
        assertNull(state.lockedAtEpochMillis)
    }

    @Test
    fun lock_transitionsIdleToLockedAndIsIdempotent() {
        val initial = LockSessionState()
        val locked = initial.lock(nowEpochMillis = 1_000L)
        val lockedAgain = locked.lock(nowEpochMillis = 5_000L)

        assertTrue(locked.isLocked)
        assertEquals(1_000L, locked.lockedAtEpochMillis)
        assertEquals(locked, lockedAgain)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invariant_idleWithTimestampIsRejected() {
        LockSessionState(phase = LockPhase.IDLE, lockedAtEpochMillis = 42L)
    }
}
```
