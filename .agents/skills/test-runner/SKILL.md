---
name: test-runner
description: Execute, orchestrate, and verify sLock test suites across 3 release tiers (Full, Dev, Sanity). Runs fail-fast L3 Kotlin Gradle unit tests before L1 Maestro flows, performs device pre-flight checks, and evaluates Golden Screenshots.
---

# Test Runner & Quality Gate Verification Skill (sLock)

Related Rules:
- Architecture: `.agents/rules/test/01_TEST_SPEC_ARCHITECTURE.md`
- Lifecycle & Sync: `.agents/rules/test/04_TEST_LIFECYCLE_AND_SYNC.md`
- UI Testability: `.agents/rules/dev/UI_TESTABILITY.md`

---

## 1. The 3 Release & Testing Tiers

| Tier | Scope | Execution Depth |
| :--- | :--- | :--- |
| **Full** (Big Release) | Pre-release, architecture/overlay/security changes | Full L3 Kotlin suite (`testDebugUnitTest`) + all L1 Maestro flows + full Golden Screenshot QA |
| **Dev** (Scoped Dev) | Single screen / feature / bugfix | L3 Kotlin suite + targeted screen/flow L1 Maestro + Golden Screenshot QA |
| **Sanity** (Smoke) | Fast smoke check | `smoke_suite.yaml` only |

---

## 2. Commands

```powershell
# Headless L3 Kotlin tests only (no device needed)
powershell -File .agents/skills/test-runner/scripts/run_tier.ps1 -Tier Dev -SkipDevice

# Targeted flow (L3 -> Pre-Flight -> L1 -> Golden Screenshots)
powershell -File .agents/skills/test-runner/scripts/run_tier.ps1 -Tier Dev -Flow smoke_app_launch

# Targeted screen
powershell -File .agents/skills/test-runner/scripts/run_tier.ps1 -Tier Dev -Screen Main

# Full regression
powershell -File .agents/skills/test-runner/scripts/run_tier.ps1 -Tier Full

# Smoke sanity check
powershell -File .agents/skills/test-runner/scripts/run_tier.ps1 -Tier Sanity
```

### Direct Tools
- **L3 Kotlin JUnit:** `.\gradlew.bat testDebugUnitTest`
- **Build Debug APK:** `.\gradlew.bat assembleDebug`
- **Install Debug APK:** `.\gradlew.bat installDebug`
- **Android Lint:** `.\gradlew.bat lintDebug`
- **L1 Maestro:** `maestro test test_specs/1_Main/iflow_smoke_app_launch/smoke_app_launch.yaml`
- **Golden Diff:** `python test_specs/2_test_runner/golden_screenshot_test/compare_screenshots.py --flow iflow_smoke_app_launch`
- **Golden Sync (NUR nach Entwickler-Freigabe!):** `python test_specs/2_test_runner/golden_screenshot_test/copy_golden_screenshots.py --flow <flow> --mode new`

---

## 3. Quality Gate Thresholds
- `<= TH0` (0.20%): PASS
- `> TH0` bis `TH1` (2.00%): WARNING
- `> TH1` bis `TH2` (8.00%): REVIEW_REQUIRED
- `> TH2` (> 8.00%): CRITICAL_FAIL (blocked)
- `[NEW]`: `NEW_UNAPPROVED` (approval required before `--mode new` / `--add-new`)
- `[ORPHAN]`: `MISSING_IN_RUNTIME` (blocked until verified / approved `--mode clean-orphans`)

> [!IMPORTANT]
> Never modify `app/src/` autonomously during test runs, and never update `golden_screenshots/` without explicit developer permission.
