---
name: test-spec-manager
description: Manage, scaffold, review, and synchronize sLock's 3-layer test specifications (L1 Maestro YAML, L2 Pseudo-Python specs, L3 Kotlin JUnit 4 tests) and screen lifecycle.
---

# Test Specification Manager (sLock: L1, L2, L3)

Related Rules:
- `.agents/rules/test/01_TEST_SPEC_ARCHITECTURE.md`
- `.agents/rules/test/02_L2_PSEUDO_PYTHON_STANDARD.md`
- `.agents/rules/test/03_L3_DEEP_SPEC_STANDARD.md`
- `.agents/rules/test/04_TEST_LIFECYCLE_AND_SYNC.md`
- `.agents/rules/dev/UI_TESTABILITY.md`

---

## 1. iFlow Directory Structure
```text
test_specs/1_<screen_name>/iflow_<name>/
├── <name>.yaml              # L1 Maestro flow (appId: com.jonyprog.slock)
├── <name>.l2.py             # L2 Pseudo-Python technical spec
├── golden_screenshots/      # Git-tracked approved baselines
└── L3/
    └── <Name>Test.kt        # L3 Kotlin JUnit 4 test (auto-linked by app/build.gradle.kts)
```

## 2. Scaffolding Workflow
1. Check `test_specs/` prefix clarity (`1_` Screens, `2_` Data/Helpers/Runners, `3_` Runtime Temp). Ask the developer if ambiguous.
2. Copy templates from `./resources/`:
   - `l1_template.yaml`
   - `l2_template.l2.py`
   - `l3_template_test.kt`
3. Register new L1 flows in `test_specs/all_tests_suite.yaml` (and `smoke_suite.yaml` if core smoke path).
4. Run `.\gradlew.bat testDebugUnitTest` to verify L3 discovery and execution.
5. Never touch `app/src/` autonomously if a selector is missing; ask the developer first.
6. Never overwrite `golden_screenshots/` autonomously; use `copy_golden_screenshots.py` only after explicit developer approval.

## 3. Deprecation / Archival
Move deprecated screen folders to `test_specs/_archive/1_<screen_name>/` (excluded from Gradle L3 discovery automatically) and remove references from active suite YAMLs.
