# L2 Technical Specification Standard (Deep System Logic & State)

## 1. Purpose & Core Philosophy

Layer 2 (L2) is the **technical specification of sLock's internal engine**.
While Layer 1 (L1) defines the observable user journey on the GUI, **L2 defines the invisible logic running under the hood**:

- **Format**: Pseudo-Python (`<flow_name>.l2.py`).
- **Owner**: **Shared** (User functional requirements + Agent technical formalization).
- **Scope**:
  - Internal state machines and lifecycle transitions (e.g. `IDLE -> LOCKED -> UNLOCKING -> IDLE`).
  - Overlay / touch-blocking / WakeLock / Foreground-Service contracts.
  - Unlock gesture algorithms (timing windows, tap/swipe sequences, debounce, emergency fallback).
  - Permission preconditions (`SYSTEM_ALERT_WINDOW`, notification permission) and failure handling.
  - System invariants and boundary conditions.

> [!NOTE]
> **No Screenshots in L2**: Visual appearance and screenshots belong strictly to L1.
> L2 operates on **state, logic, timing, security invariants, and contracts**.

---

## 2. Mandatory Documentation & Intention Standard

Every `.l2.py` file must contain intention-revealing comments:
1. **Explain the "Why"**: Document architectural, security, battery, and gym-usability reasoning.
2. **Explicit Algorithms**: Outline step-by-step logic (e.g. unlock gesture matching, debounce, timeout resets).
3. **Side-Effect Contracts**: Explicitly document what touches Android system services (`WindowManager`, `PowerManager`, `NotificationManager`) vs. pure in-memory state.

---

## 3. Structural Blueprint of an `.l2.py` File (sLock Example)

```python
"""
L2 Technical Specification: <Feature Name>
===========================================
Linked L1 Flow:  test_specs/1_<screen>/<iflow>/<flow_name>.yaml
Scope & Intent:  Formalizes the state machine, unlock logic, and safety invariants
                 triggered during <Feature Name>.
"""

from dataclasses import dataclass
from enum import Enum
from typing import Optional


# ==============================================================================
# 1. STATE & DATA CONTRACTS
# ==============================================================================

class LockPhase(Enum):
    IDLE = "IDLE"
    LOCKED = "LOCKED"


@dataclass
class LockSessionState:
    phase: LockPhase = LockPhase.IDLE
    locked_at_epoch_millis: Optional[int] = None


# ==============================================================================
# 2. INTERNAL ALGORITHMS & TRANSITIONS
# ==============================================================================

def transition_lock(state: LockSessionState, now_epoch_millis: int) -> LockSessionState:
    """
    Transition: IDLE -> LOCKED (idempotent when already LOCKED).

    Intent: Accidental double-taps in the gym must never reset the original
    lock timestamp or duplicate overlay attachments.
    """
    assert now_epoch_millis >= 0, "Timestamp must be non-negative"
    if state.phase == LockPhase.LOCKED:
        return state
    return LockSessionState(phase=LockPhase.LOCKED, locked_at_epoch_millis=now_epoch_millis)


def transition_unlock(state: LockSessionState) -> LockSessionState:
    """
    Transition: LOCKED -> IDLE (idempotent when already IDLE).

    Side Effects (future overlay engine):
    - Detach black overlay View from WindowManager
    - Release any active WakeLock
    - Stop foreground lock service cleanly
    """
    return LockSessionState(phase=LockPhase.IDLE, locked_at_epoch_millis=None)


# ==============================================================================
# 3. SYSTEM INVARIANTS (Never-Violated Rules)
# ==============================================================================

def verify_invariants(state: LockSessionState) -> None:
    if state.phase == LockPhase.IDLE:
        assert state.locked_at_epoch_millis is None
    else:
        assert state.locked_at_epoch_millis is not None and state.locked_at_epoch_millis >= 0
```

---

## 4. Connection Between L1, L2, and L3

```text
[ L1: Maestro Flow (.yaml) ]
   - tapOn: "Sperrmodus testen"
          |
          v
[ L2: Technical Spec (.l2.py) ]
   - transition_lock(state, now_epoch_millis)
   - verify_invariants(state)
          |
          v
[ L3: Kotlin JUnit Tests (L3/<FlowName>Test.kt) ]
   - lock_transitionsIdleToLockedAndStoresTimestamp()
   - lock_isIdempotentWhenAlreadyLocked()
   - constructor_rejectsInvalidInvariantCombinations()
```
