# Test Specification Architecture & Standards (sLock)

## 1. Overview & Core Philosophy

Testing in **sLock** follows a **3-Layer Architecture (L1 -> L2 -> L3)** organized from **generic to specific**.
All test specifications reside in `test_specs/`, versioned via Git.

```text
       +-------------------------------------------------------+
       | L1: User Flow (Maestro YAML)                          |  Owner: User
       | Realistic end-to-end device interaction & screenshots |  (Agent reviews & assists)
       +-------------------------------------------------------+
                                  |
                                  v
       +-------------------------------------------------------+
       | L2: Technical Spec (Pseudo-Python `.l2.py`)           |  Owner: Shared (User + Agent)
       | Formal logic, state transitions, constraints & safety |  (Human-readable, machine-precise)
       +-------------------------------------------------------+
                                  |
                                  v
       +-------------------------------------------------------+
       | L3: Deep Implementation Tests (Kotlin / JUnit 4)      |  Owner: Agent
       | Isolated unit/state tests & tricky edge cases         |  (Auto-linked into Gradle `test`)
       +-------------------------------------------------------+
```

### The Golden Reference Mandate
Test specifications are the definitive source of truth and golden reference for application quality. Under **NO circumstances** may the Agent silently or autonomously adapt application code (`app/src/...`) to satisfy test flows. Any proposed changes must be explained clearly with rationale, and the Agent must wait for explicit developer approval (even under Turbo settings).

---

## 2. Directory Structure & Naming Conventions

`test_specs/` uses strict **numerical prefixes (`1_` Screens, `2_` Data & Helpers, `3_` Temp)**:

```text
test_specs/
├── config.yaml                     # Maestro global configuration (workspace flows)
├── all_tests_suite.yaml            # Master regression test orchestrator
├── smoke_suite.yaml                # Fast sanity suite across core flows
│
├── 1_<screen_name>/                # [PREFIX 1_]: Screen Folders (e.g., 1_Main, 1_Overlay, 1_Settings)
│   ├── <screen_name>_suite.yaml    # Optional screen-level test orchestrator
│   └── iflow_<intuitive_name>/     # E.g., iflow_smoke_app_launch, iflow_overlay_lock
│       ├── <flow_name>.yaml        # [L1] Maestro UI Flow (Accessibility-driven)
│       ├── <flow_name>.l2.py       # [L2] Pseudo-Python Technical Specification
│       ├── golden_screenshots/     # [GOLDEN SAMPLES]: Frozen approved visual baselines (Git-tracked)
│       └── L3/                     # [L3] Agent-owned Kotlin JUnit tests (auto-discovered by Gradle)
│           └── <FlowName>Test.kt
│
├── 2_<helper_data>/                # [PREFIX 2_]: Data & Helper Folders
│   ├── 2_test_data/                # Shared static test datasets & fixtures
│   ├── 2_common/                   # Shared reusable Maestro subflows
│   └── 2_test_runner/              # Automated Test Runners & Visual Engines
│       └── golden_screenshot_test/ # compare_screenshots.py, copy_golden_screenshots.py, rules.yaml, waiver.yaml
│
└── 3_<runtime_temp>/               # [PREFIX 3_]: Runtime Only (Ignored in .gitignore)
    └── 3_temp/
        ├── screenshots/            # Fresh runtime screenshots & /diffs
        └── run_logs/               # Execution logs & visual comparison JSON reports
```

### Naming Conventions:
- **`1_<screen_name>`**: Application screens / UI surfaces (`1_Main`, `1_Overlay`, `1_Settings`).
- **`2_<helper_data>`**: Auxiliary datasets, shared subflows, and runners.
- **`3_<runtime_temp>`**: Temporary runtime outputs, logs, and screenshots (`3_temp`, gitignored).
- **Clarification Requirement**: If the Agent needs to create a new folder under `test_specs/` and the category prefix (`1_`, `2_`, or `3_`) is not 100% clear, the Agent **MUST ASK THE DEVELOPER** first.
- **Flow Files**: Exact same logical name across L1, L2, and L3:
  - L1: `<flow_name>.yaml` (`appId: com.jonyprog.slock`)
  - L2: `<flow_name>.l2.py`
  - L3: `L3/<FlowName>Test.kt` (Kotlin JUnit 4 class, auto-included in Gradle `test` sourceSet via `app/build.gradle.kts`)

---

## 3. Specification Layers & Ownership

### 3.1 Layer 1 (L1) — Maestro User Flow Specification
- **Owner**: **User** (Agent proactively assists, reviews, and suggests improvements).
- **Format**: Maestro YAML (`.yaml`), `appId: com.jonyprog.slock`.
- **Core Scope**: Exhaustive interaction coverage, explicit GUI assertions (`assertVisible`, `assertNotVisible`), mandatory screenshots (`- takeScreenshot: test_specs/3_temp/screenshots/<iflow>/<NN_state>.png`), semantic selectors without coordinates.

### 3.2 Layer 2 (L2) — Technical Semantic Specification
- **Owner**: **Shared** (User + Agent co-creation).
- **Format**: Pseudo-Python (`.l2.py`).
- **Scope**: Formal state transitions, overlay & touch-blocking invariants, unlock gesture rules, battery/WakeLock lifecycle guarantees, permission transitions.

### 3.3 Layer 3 (L3) — Deep Automated Implementation Tests
- **Owner**: **Agent**.
- **Format**: Kotlin / JUnit 4 tests (`L3/<FlowName>Test.kt`).
- **Scope**: Fast headless unit/state tests executed via `.\gradlew.bat testDebugUnitTest` (zero emulator required).

---

## 4. Golden Screenshot Visual Regression
- **Golden Samples (`<iflow_folder>/golden_screenshots/`)**: Git-tracked approved baselines. Never updated autonomously without explicit user approval.
- **Runtime Screenshots (`test_specs/3_temp/screenshots/`)**: Ignored in `.gitignore`.
- **Comparison Engine (`compare_screenshots.py`)**:
  - `<= TH0` (0.20%): PASS
  - `> TH0` to `TH1` (0.21% - 2.00%): WARNING (TH0)
  - `> TH1` to `TH2` (2.01% - 8.00%): REVIEW_REQUIRED (TH1)
  - `> TH2` (> 8.00%): CRITICAL_FAIL (TH2) -> Quality Gate blocked
  - `[NEW]`: `NEW_UNAPPROVED` (requires user approval + `copy_golden_screenshots.py --mode new`)
  - `[ORPHAN]`: `MISSING_IN_RUNTIME` -> Quality Gate blocked (requires user approval + `--mode clean-orphans`)
