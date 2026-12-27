# ==============================================================================
# L2 TECHNICAL SPECIFICATION (Pseudo-Python) — sLock
# Purpose: Specify internal state machines, overlay/touch-lock logic,
#          unlock gestures, security rules, and system invariants.
# Companion to: <flow_name>.yaml (L1)
# Note: Do NOT include UI screenshots or pixel coordinates here.
# ==============================================================================

from dataclasses import dataclass
from typing import Optional

"""
SPECIFICATION INTENT:
[Describe in plain language what domain/security behavior this flow verifies,
what state transitions happen, and what system side effects or edge cases exist.]
"""


@dataclass
class ExampleState:
    is_locked: bool = False
    locked_at_epoch_millis: Optional[int] = None


def verify_invariants(state: ExampleState) -> None:
    if not state.is_locked:
        assert state.locked_at_epoch_millis is None
    else:
        assert state.locked_at_epoch_millis is not None and state.locked_at_epoch_millis >= 0
