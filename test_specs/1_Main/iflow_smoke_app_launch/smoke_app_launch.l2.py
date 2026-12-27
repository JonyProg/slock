"""
L2 Technical Specification: Smoke App Launch
============================================
Linked L1 Flow:  test_specs/1_Main/iflow_smoke_app_launch/smoke_app_launch.yaml
Scope & Intent:  Formalizes the initial LockSessionState lifecycle, idempotent
                 lock/unlock transitions, and invariant constraints exercised
                 when sLock launches and toggles the placeholder lock state.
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
# 2. STATE MACHINE TRANSITIONS
# ==============================================================================

def transition_lock(state: LockSessionState, now_epoch_millis: int) -> LockSessionState:
    """
    Transition: IDLE -> LOCKED.

    Intent: Repeated lock triggers (e.g. accidental double-tap) must be
    idempotent and preserve the original lock timestamp.
    """
    assert now_epoch_millis >= 0, "Timestamp must be non-negative"
    if state.phase == LockPhase.LOCKED:
        return state
    return LockSessionState(phase=LockPhase.LOCKED, locked_at_epoch_millis=now_epoch_millis)


def transition_unlock(state: LockSessionState) -> LockSessionState:
    """
    Transition: LOCKED -> IDLE (idempotent when already IDLE).
    """
    return LockSessionState(phase=LockPhase.IDLE, locked_at_epoch_millis=None)


# ==============================================================================
# 3. SYSTEM INVARIANTS (Never-Violated Rules)
# ==============================================================================

def verify_invariants(state: LockSessionState) -> None:
    if state.phase == LockPhase.IDLE:
        assert state.locked_at_epoch_millis is None, "IDLE state must not carry a lock timestamp"
    else:
        assert state.locked_at_epoch_millis is not None and state.locked_at_epoch_millis >= 0, (
            "LOCKED state must carry a non-negative lock timestamp"
        )
