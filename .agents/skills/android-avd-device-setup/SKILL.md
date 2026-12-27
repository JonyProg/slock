---
name: android-avd-device-setup
description: Guide and automation instructions for creating, configuring, and running the Pixel_10_Pro AVD (Android 15 API 35) visibly on Windows for sLock Android Native & Maestro testing.
---

# Android Virtual Device (AVD) Setup: Pixel 10 Pro (API 35)

This skill documents how to set up and run the project's golden reference AVD (**Pixel_10_Pro**, Android 15 / API 35) for **sLock** (`com.jonyprog.slock`).

---

## 1. Prerequisites & Required SDK Components

```powershell
$SDK = "$env:LOCALAPPDATA\Android\Sdk"
& "$SDK\cmdline-tools\latest\bin\sdkmanager.bat" `
    "platform-tools" `
    "emulator" `
    "platforms;android-35" `
    "system-images;android-35;google_apis_playstore;x86_64"
```

> [!CRITICAL]
> Always use `system-images;android-35;google_apis_playstore;x86_64` (Android 15). Do **not** use API 36 preview images for Maestro Golden Screenshot baselines.

---

## 2. Launching the Emulator Visibly on Windows (`WinSta0\Default`)

Background subshells isolate GUI processes in non-interactive desktops. Always use the dedicated launcher script:

```powershell
python test_specs\2_test_runner\run_visible_emulator.py
```

Or manually:
```powershell
.\start_pixel_10_pro.bat
```

---

## 3. Stability Settings for Maestro Testing

Applied automatically by `run_visible_emulator.py` (or manually via ADB):
```powershell
adb -s emulator-5554 shell settings put system screen_off_timeout 2147483647
adb -s emulator-5554 shell settings put secure back_gesture_inset_scale_left 0
adb -s emulator-5554 shell settings put secure back_gesture_inset_scale_right 0
adb -s emulator-5554 shell settings put global window_animation_scale 0
adb -s emulator-5554 shell settings put global transition_animation_scale 0
adb -s emulator-5554 shell settings put global animator_duration_scale 0
adb -s emulator-5554 shell wm density reset
```

---

## 4. Android Native & Compose Testability Invariants
- Never use `hideKeyboard` inside Android dialogs or modal bottom sheets (`KEYCODE_BACK` closes the modal).
- Keep swipe gestures safely inside `8%..92%` so Android gesture navigation Back is not triggered accidentally.
- Provide clear German `contentDescription` / `Modifier.semantics` and stable `testTag` on every interactive Compose control and native overlay `View`.
