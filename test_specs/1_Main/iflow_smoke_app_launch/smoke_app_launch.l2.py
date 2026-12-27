"""
L2 Technical Specification: Smoke App Launch & Configuration
==========================================================
Linked L1 Flow:  test_specs/1_Main/iflow_smoke_app_launch/smoke_app_launch.yaml
Scope & Intent:  Formalizes LockSessionState, SlockConfig invariants,
                 direct-launch vs. setup routing, and BurnInShiftCalculator bounds.
"""

from dataclasses import dataclass
from enum import Enum
import math
from typing import Optional, Tuple


class LockPhase(Enum):
    IDLE = "IDLE"
    LOCKED = "LOCKED"


class UnlockMode(Enum):
    CHRONO_ECLIPSE = "CHRONO_ECLIPSE"
    RHYTHM_KNOCK = "RHYTHM_KNOCK"
    HOUR_TO_MINUTE_HOLD = "HOUR_TO_MINUTE_HOLD"


@dataclass
class SlockConfig:
    unlock_mode: UnlockMode = UnlockMode.CHRONO_ECLIPSE
    dim_oled_screen: bool = True
    show_clock: bool = True
    haptic_feedback: bool = True
    bubble_x_fraction: float = 0.88
    bubble_y_fraction: float = 0.42
    has_completed_onboarding: bool = False


def should_direct_launch_bubble(
    opened_settings_explicitly: bool,
    has_overlay_permission: bool,
    has_completed_onboarding: bool,
) -> bool:
    """
    Direct-launch rule:
    Tapping the launcher icon spawns the floating bubble immediately only when
    overlay permission is granted, onboarding is done, and settings weren't requested.
    """
    return (not opened_settings_explicitly) and has_overlay_permission and has_completed_onboarding


def burn_in_shift_dp(epoch_minute: int, max_x: float = 10.0, max_y: float = 14.0) -> Tuple[float, float]:
    """Deterministic Lissajous pixel drift staying strictly inside [-max_x..max_x, -max_y..max_y]."""
    assert max_x >= 0 and max_y >= 0
    return (math.sin(epoch_minute * 0.23) * max_x, math.cos(epoch_minute * 0.17) * max_y)
