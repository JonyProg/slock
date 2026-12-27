param (
    [ValidateSet("Full", "Dev", "Sanity")]
    [string]$Tier = "Dev",
    [string]$Screen = "",
    [string]$Flow = "",
    [switch]$SkipDevice
)

$ErrorActionPreference = "Stop"

Write-Host "======================================================" -ForegroundColor Cyan
Write-Host " sLock EXECUTING TEST TIER: $Tier" -ForegroundColor Cyan
if ($Screen) { Write-Host " Target Screen: $Screen" -ForegroundColor Cyan }
if ($Flow)   { Write-Host " Target Flow:   $Flow" -ForegroundColor Cyan }
Write-Host "======================================================" -ForegroundColor Cyan

# Ensure JAVA_HOME is set for Gradle if needed
if (-not $env:JAVA_HOME -and (Test-Path "C:\Program Files\Eclipse Adoptium\jdk-17.0.12.7-hotspot")) {
    $env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.12.7-hotspot"
}

# ------------------------------------------------------------------------------
# STEP 1: Fast Headless L3 Kotlin Specs (Fail-Fast)
# ------------------------------------------------------------------------------
Write-Host "`n[Step 1] Running L3 Headless Kotlin Specs (Gradle testDebugUnitTest)..." -ForegroundColor Yellow
if ($Tier -eq "Sanity") {
    Write-Host "Skipping deep L3 tests in Sanity mode." -ForegroundColor Gray
} else {
    .\gradlew.bat testDebugUnitTest
    if ($LASTEXITCODE -ne 0) {
        Write-Error "[FAIL-FAST] L3 Kotlin unit tests failed. Halting before L1 UI flows."
        exit 1
    }
    Write-Host "[OK] L3 Kotlin Specs passed successfully." -ForegroundColor Green
}

if ($SkipDevice) {
    Write-Host "`n[INFO] -SkipDevice set. Skipping L1 Maestro & Golden Screenshot steps." -ForegroundColor Cyan
    exit 0
}

# ------------------------------------------------------------------------------
# STEP 0 (Device): Pre-Flight Check before L1 Maestro
# ------------------------------------------------------------------------------
Write-Host "`n[Step 2] Running Device Pre-Flight Check..." -ForegroundColor Yellow
. "$PSScriptRoot\preflight_check.ps1"
if ($LASTEXITCODE -ne 0) {
    Write-Error "Pre-flight check failed. Aborting L1 execution."
    exit 1
}

# ------------------------------------------------------------------------------
# STEP 3: L1 Maestro UI Execution
# ------------------------------------------------------------------------------
Write-Host "`n[Step 3] Executing L1 Maestro Flows..." -ForegroundColor Yellow
if ($Flow) {
    $flowFile = Get-ChildItem -Path "test_specs" -Filter "$Flow.yaml" -Recurse | Select-Object -First 1
    if (-not $flowFile) {
        Write-Error "Flow '$Flow.yaml' not found in test_specs."
        exit 1
    }
    maestro test "$($flowFile.FullName)"
} elseif ($Tier -eq "Dev" -and $Screen) {
    $targetDir = if (Test-Path "test_specs\$Screen") { "test_specs\$Screen" } elseif (Test-Path "test_specs\1_$Screen") { "test_specs\1_$Screen" } else { "test_specs\$Screen" }
    $cleanName = $Screen -replace '^1_', ''
    $screenSuite = "$targetDir\${cleanName}_suite.yaml"
    if (Test-Path $screenSuite) {
        maestro test $screenSuite
    } else {
        $flows = Get-ChildItem -Path $targetDir -Filter "*.yaml" -Recurse | Where-Object { $_.Name -notmatch "suite" }
        foreach ($f in $flows) {
            Write-Host "Running Flow: $($f.Name)..." -ForegroundColor Cyan
            maestro test "$($f.FullName)"
            if ($LASTEXITCODE -ne 0) { break }
        }
    }
} elseif ($Tier -eq "Sanity") {
    $smokeSuite = "test_specs\smoke_suite.yaml"
    if (Test-Path $smokeSuite) {
        maestro test $smokeSuite
    } else {
        Write-Host "No smoke_suite.yaml found." -ForegroundColor Gray
    }
} else {
    $allSuite = "test_specs\all_tests_suite.yaml"
    if (Test-Path $allSuite) {
        maestro test $allSuite
    } else {
        $flows = Get-ChildItem -Path "test_specs" -Filter "*.yaml" -Recurse | Where-Object { $_.Name -notmatch "suite|common" }
        foreach ($f in $flows) {
            Write-Host "Running Flow: $($f.Name)..." -ForegroundColor Cyan
            maestro test "$($f.FullName)"
            if ($LASTEXITCODE -ne 0) { break }
        }
    }
}

if ($LASTEXITCODE -ne 0) {
    Write-Error "[FAIL] L1 Maestro Flow execution failed."
    exit 1
}
Write-Host "[OK] L1 Maestro Flows passed successfully." -ForegroundColor Green

# ------------------------------------------------------------------------------
# STEP 3.5: Synchronize Fresh Runtime Screenshots from Maestro Output
# ------------------------------------------------------------------------------
$latestTest = Get-ChildItem "$env:USERPROFILE\.maestro\tests" -ErrorAction SilentlyContinue | Sort-Object LastWriteTime -Descending | Select-Object -First 1
if ($latestTest) {
    $freshScreenshots = Get-ChildItem -Path "$($latestTest.FullName)" -Filter "*.png" -Recurse -ErrorAction SilentlyContinue | Where-Object { $_.FullName -match "takeScreenshot" }
    foreach ($shot in $freshScreenshots) {
        if ($shot.FullName -match 'test_specs\\3_temp\\screenshots\\(.*)') {
            $rel = $Matches[1]
            $dest = Join-Path "test_specs\3_temp\screenshots" $rel
            $destDir = Split-Path $dest
            if (-not (Test-Path $destDir)) { New-Item -ItemType Directory -Path $destDir -Force | Out-Null }
            Copy-Item $shot.FullName $dest -Force
        }
    }
}

# ------------------------------------------------------------------------------
# STEP 4: Visual Regression & Golden Screenshot Evaluation
# ------------------------------------------------------------------------------
Write-Host "`n[Step 4] Running Golden Screenshot Comparison Engine..." -ForegroundColor Yellow
$compareScript = "test_specs\2_test_runner\golden_screenshot_test\compare_screenshots.py"
if (Test-Path $compareScript) {
    if ($Flow) {
        python $compareScript --flow $Flow
    } else {
        python $compareScript
    }
} else {
    Write-Host "Golden Screenshot comparison script not found. Skipping." -ForegroundColor Gray
}

if ($LASTEXITCODE -ne 0) {
    Write-Error "[FAIL] Visual regression detected: Screenshot comparison exceeded TH2 critical threshold or has orphans."
    exit 1
}
Write-Host "[OK] Visual Regression Quality Gate passed." -ForegroundColor Green
