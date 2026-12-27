# Test Lifecycle, Change Detection & Synchronization Standards (sLock)

## 1. Overview & Core Mandate

To prevent **specification drift**, the Agent operates under a **Proactive Co-Pilot Mandate**: whenever code, UI, or requirements change, evaluate the 3-layer hierarchy (`L1 -> L2 -> L3`) and keep specifications synchronized.

### Absolute Invariant: Zero Autonomous App Modifications During Testing
- **Golden Reference Principle:** Test specifications (`test_specs/`) are the golden reference for app quality.
- **3-Step Permission Gate:**
  1. **Identify & Detail:** State clearly what failed or what element cannot be found/interacted with.
  2. **Propose & Justify:** Explain concisely what code modification in `app/src/` would be needed and **why**.
  3. **Wait for Approval:** Ask for developer permission and **WAIT** for explicit authorization before touching any application file (even under Turbo settings).

---

## 2. Change Detection Triggers

| Trigger | Agent Obligation |
| :--- | :--- |
| 1. New Screen / Surface in `app/src/` | Alert developer that `test_specs/1_<screen>/` is needed; offer to scaffold L1 + L2 blueprint |
| 2. UI / Compose `contentDescription` / Overlay Modified | Alert developer that affected iFlow needs sync; update Golden Samples **only after explicit approval** |
| 3. Domain Logic / Service / Security Rule Modified | Review corresponding `.l2.py`; update invariants; re-derive & run affected Kotlin L3 tests |
| 4. User Creates / Edits L1 Flow | Perform L1 quality review; propose missing assertions/edge cases; update L2 & L3 |

---

## 3. L1 Flow Review Checklist
1. **Zero-Coordinate Rule**: Semantic selectors (`text`, `contentDescription`, `testTag`) for all standard controls (explicit swipe gestures only for unlock/pattern gestures).
2. **Exhaustive GUI Interaction Coverage**: All buttons, switches, dialogs, bottom sheets, scrollables, sliders, and lock/unlock paths exercised.
3. **Visible Outcome Assertions**: Every action verified via `assertVisible` / `assertNotVisible` / status changes.
4. **Mandatory Screenshot Milestones**: Dedicated `takeScreenshot: test_specs/3_temp/screenshots/<iflow>/<NN_state>.png` for every screen, dialog, sheet, overlay state, and error/hint state.
5. **Idempotency**: Passes cleanly on consecutive reruns (`Run 1 -> Run 2`).

---

## 4. The 4-Step Synchronization Pipeline

```text
[ Step 1: L1 User Flow (.yaml) ]
          |
          v
[ Step 2: L2 Technical Spec (.l2.py) ]
          |
          v
[ Step 3: L3 Deep Automated Tests (L3/<FlowName>Test.kt) ]
          |
          v
[ Step 4: Quality Gate Verification ]
  1. .\gradlew.bat testDebugUnitTest
  2. .\gradlew.bat assembleDebug (and lintDebug on code/manifest changes)
  3. maestro test test_specs/.../<flow>.yaml
  4. python test_specs/2_test_runner/golden_screenshot_test/compare_screenshots.py --flow <flow>
```

---

## 5. Golden Screenshot Regression Protocol
- `<= TH0` (0.20%): PASS
- `> TH0` to `TH1` (0.21% - 2.00%): WARNING (TH0)
- `> TH1` to `TH2` (2.01% - 8.00%): REVIEW_REQUIRED (TH1)
- `> TH2` (> 8.00%): CRITICAL_FAIL (TH2) -> Quality Gate blocked
- `[NEW]` / `[ORPHAN]`: Sync **only** via `copy_golden_screenshots.py` after explicit developer authorization.

---

## 6. Screen Lifecycle & Archival
- **New Screen**: Create `test_specs/1_<screen_name>/` (ask developer if prefix is ambiguous) and register in `all_tests_suite.yaml`.
- **Deprecated Screen**: Move to `test_specs/_archive/1_<screen_name>/` (never delete permanently without confirmation) and remove from active suites.
