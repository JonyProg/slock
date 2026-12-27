# Lessons Learned: Maestro UI Testing & Android Idempotency (sLock)

## 1. Context
These standards prevent flaky, non-idempotent Maestro UI flows on Android Native (Jetpack Compose & Android Views) and `Pixel_10_Pro` (API 35).

---

## 2. Invariant Rules & Standards

### Rule 1: Strict Anchoring of File & System Selectors
- When interacting with Android system lists or file pickers, anchor selectors with literal file extensions (`\\.json`, `\\.zip`) using double backslashes inside YAML quotes.

### Rule 2: Deterministic Starting State & Idempotency
- Every flow must pass **both** on a fresh state AND on an immediate consecutive rerun without manual cleanup.
- Use `launchApp` with explicit `clearState` only when intended and never leave overlay/lock states stuck behind between tests.

### Rule 3: Prohibition of `hideKeyboard` Inside Dialogs & Bottom Sheets
- **Never** call `- hideKeyboard` inside Android dialogs or modal bottom sheets: it dispatches `KEYCODE_BACK` and can prematurely dismiss the modal.

### Rule 4: Android Gesture Zones vs Edge Swipes
- Swiping from `< 4%` near the left/right screen edge triggers Android system Back navigation.
- Intentional swipe/unlock gestures must start safely inside the viewport (`8%` to `92%`) or explicitly document why an edge is tested.

### Rule 5: Disambiguating Identical Selectors
- When multiple buttons/labels share similar text, anchor selectors with `id` (from Compose `testTag` / View resource ID) or spatial constraints (`below`, `above`, `rightOf`).

### Rule 6: Overlay & Permission Flows
- Keep system-settings flows (e.g. `SYSTEM_ALERT_WINDOW` "Über anderen Apps einblenden") separated in reusable subflows under `test_specs/2_common/`, since Android system settings text depends on OS version and locale.
- Always test both granted and denied permission states cleanly.
