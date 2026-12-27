"""
L2 Technical Specification: Innovative Unlock Gestures & Emergency Fallback
==========================================================================
Linked L1 Flow:  test_specs/1_Overlay/iflow_unlock_gestures/unlock_gestures.yaml
Scope & Intent:  Formalizes the 3 stealth unlock state machines and the
                 5x Volume-Down hardware emergency failsafe.
"""

"""
1. CHRONO_ECLIPSE ("Eclipse-Drehrad")
   - Double-tap inside HH zone within 450 ms -> ARMED (subtle ring fades in around mm).
   - Stray taps outside HH zone while IDLE -> silently ignored (zero visual feedback).
   - Drag along orbit ring around mm center by >= 180° (CW or CCW) -> UNLOCKED.
   - Shortest signed angle delta normalized into (-180°, +180°] prevents meridian jumps.
   - Timeout 4500 ms without active drag -> resets silently to IDLE.
   - Haptic tick emitted every 30° milestone.

2. RHYTHM_KNOCK ("Takt-Schlüssel")
   - Secret 2-1 rhythm: Tap 1 -> (100..420 ms) -> Tap 2 -> (260..950 ms) -> Tap 3 -> UNLOCKED.
   - Rapid random tapping (< 260 ms after Tap 2) -> resets immediately to IDLE.
   - Pause > 950 ms -> Tap 3 treated as a fresh Tap 1.

3. HOUR_TO_MINUTE_HOLD ("Stunden-Brücke")
   - Down inside HH zone -> hold >= 550 ms -> HOUR_ARMED (vertical light filament appears).
   - Without lifting, drag into mm zone -> hold >= 350 ms -> UNLOCKED.
   - Lifting finger before completion -> resets immediately to IDLE.

4. VOLUME_EMERGENCY_FALLBACK
   - 5 presses of KEYCODE_VOLUME_DOWN within 2500 ms -> instant unlock.
"""
