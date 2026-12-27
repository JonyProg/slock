"""
L2 Technical Specification: Smoke App Launch & Configuration
==========================================================
Linked L1 Flow:  test_specs/1_Main/iflow_smoke_app_launch/smoke_app_launch.yaml
Scope & Intent:  Formalizes LockSessionState, SlockConfig invariants,
                 configurable LockTriggerMode & BubbleTapRouter routing,
                 direct-launch vs. setup routing, and BurnInShiftCalculator bounds.
"""

from dataclasses import dataclass
from enum import Enum
import math
from typing import Tuple


class LockPhase(Enum):
    IDLE = "IDLE"
    LOCKED = "LOCKED"


class LockTriggerMode(Enum):
    MENU_TAP = "MENU_TAP"
    SINGLE_TAP_LOCK = "SINGLE_TAP_LOCK"
    DOUBLE_TAP_LOCK = "DOUBLE_TAP_LOCK"


class UnlockMode(Enum):
    CHRONO_ECLIPSE = "CHRONO_ECLIPSE"
    RHYTHM_KNOCK = "RHYTHM_KNOCK"
    HOUR_TO_MINUTE_HOLD = "HOUR_TO_MINUTE_HOLD"


@dataclass
class SlockConfig:
    lock_trigger_mode: LockTriggerMode = LockTriggerMode.MENU_TAP
    unlock_mode: UnlockMode = UnlockMode.CHRONO_ECLIPSE
    dim_oled_screen: bool = True
    show_clock: bool = True
    haptic_feedback: bool = True
    bubble_x_fraction: float = 0.88
    bubble_y_fraction: float = 0.42
    has_completed_onboarding: bool = False


def route_bubble_short_tap(mode: LockTriggerMode) -> str:
    """
    BubbleTapRouter rules:
    - MENU_TAP: short tap -> OPEN_MENU; long press -> OPEN_MENU
    - SINGLE_TAP_LOCK: short tap -> LOCK_NOW; long press -> OPEN_MENU
    - DOUBLE_TAP_LOCK: 2 taps within 320 ms -> LOCK_NOW; single tap timeout -> OPEN_MENU; long press -> OPEN_MENU
    """
    if mode == LockTriggerMode.MENU_TAP:
        return "OPEN_MENU"
    if mode == LockTriggerMode.SINGLE_TAP_LOCK:
        return "LOCK_NOW"
    return "WAIT_FOR_DOUBLE_TAP"


def should_direct_launch_bubble(
    opened_settings_explicitly: bool,
    has_overlay_permission: bool,
    has_completed_onboarding: bool,
) -> bool:
    return (not opened_settings_explicitly) and has_overlay_permission and has_completed_onboarding


def burn_in_shift_dp(epoch_minute: int, max_x: float = 10.0, max_y: float = 14.0) -> Tuple[float, float]:
    assert max_x >= 0 and max_y >= 0
    return (math.sin(epoch_minute * 0.23) * max_x, math.cos(epoch_minute * 0.17) * max_y)
