# ==============================================================================
# Pre-Flight Device & Environment Verification Script (sLock)
# ==============================================================================

Write-Host "--- Pre-Flight Check: ADB & Device Readiness ---" -ForegroundColor Cyan

# 1. Check ADB Devices
if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
    if (Test-Path "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe") {
        $env:PATH = "$env:LOCALAPPDATA\Android\Sdk\platform-tools;$env:PATH"
    }
}
$devices = adb devices | Select-String -Pattern "device$"
if (-not $devices) {
    Write-Error "No authorized Android device found. Please connect your device or launch Pixel_10_Pro AVD."
    exit 1
}

$deviceId = ($devices[0] -split '\s+')[0]
Write-Host "[OK] Connected Device: $deviceId" -ForegroundColor Green

# 2. Wake device screen if sleeping
Write-Host "Ensuring screen is awake..." -ForegroundColor Gray
adb -s $deviceId shell input keyevent 224 # KEYCODE_WAKEUP
adb -s $deviceId shell wm dismiss-keyguard

# 3. Check if app is installed
$appPkg = "com.jonyprog.slock"
$isInstalled = adb -s $deviceId shell pm list packages | Select-String -Pattern "^package:$appPkg`$"
if ($isInstalled) {
    Write-Host "[OK] App '$appPkg' is installed on device." -ForegroundColor Green
} else {
    Write-Warning "App '$appPkg' is NOT currently installed. Build & install with: .\gradlew.bat installDebug"
}

Write-Host "--- Pre-Flight Check Complete ---" -ForegroundColor Cyan
exit 0
