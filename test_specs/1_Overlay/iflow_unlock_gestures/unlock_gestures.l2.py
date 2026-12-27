"""
L2 Technical Specification: Unlock Gestures, Adaptive Brightness & El Rhino Timer
=================================================================================
Linked L1 Flow:  test_specs/1_Overlay/iflow_unlock_gestures/unlock_gestures.yaml
Linked L3 Tests: L3/UnlockGesturesTest.kt, L3/LiveModulesAndBrightnessTest.kt
Scope & Intent:  Formalizes the 3 stealth unlock state machines, the 5x Volume-Down
                 emergency failsafe, the 4-tier ambient lux brightness calculator,
                 and the El Rhino Satzpause parser incl. negative overtime.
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

5. ADAPTIVE_BRIGHTNESS_CALCULATOR (Sensor.TYPE_LIGHT)
   - EMA smoothing: previous + (raw - previous) * factor; negative / NaN clamped to 0.
   - 4 monotonic lux tiers:
       * < 5 lux   (Nacht):          brightness 0.05, clockAlpha 120, dateAlpha 78
       * 5..40 lux (Gedimmt):        brightness 0.14, clockAlpha 172, dateAlpha 112
       * 40..300   (Fitnessstudio):  brightness 0.28, clockAlpha 224, dateAlpha 152
       * >= 300    (Hell/Tageslicht):brightness 0.52, clockAlpha 252, dateAlpha 182
   - Fixed fallback (disabled or practiceMode): brightness -1 (system default), clockAlpha 235.

6. EL_RHINO_REST_TIMER_PARSER ("com.jonyprog.gymdata")
   - Package whitelist: ignores every notification outside "com.jonyprog.gymdata".
   - Parses notification ID 999 (ongoing timer) and ID 998 (expired alert).
   - Signed countdown: positive ceil((end - now)/1000) before expiry, negative -floor((now - end)/1000) after.
   - Preserves original endTimeEpochMs across 999 -> 998 handoff for seamless negative overtime ("-00:01", "-01:12").
   - Distinguishes manual early cancel (> 2 s before end) from normal expiry handoff.
   - Safety cap auto-hides expired overtime after 30 minutes (DEFAULT_OVERTIME_HOLD_MS).
"""
