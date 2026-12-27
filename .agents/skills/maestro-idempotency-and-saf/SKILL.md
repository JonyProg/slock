---
name: maestro-idempotency-and-saf
description: Best practices, patterns, and checklists for writing idempotent Maestro UI tests for sLock, including Android system settings, overlay permissions, and anchored selectors.
---

# Maestro Idempotency & Android System Settings Skill (sLock)

## 1. Core Principles
1. **Idempotence by Design**: Every flow must remain green when executed back-to-back (`Run 1 -> Run 2`) without manual cleanup.
2. **Clean Lock Teardown**: Flows that activate the black overlay MUST verify unlocking and return the app to `IDLE` so subsequent flows are not blocked.
3. **Strict Selector Anchoring**: Anchor file/system list selectors literally (`\\.json`, `\\.zip`) and disambiguate identical labels using `id` (`testTag` / resource ID) or spatial constraints (`below`, `above`).

## 2. Shared System-Permission Subflows
Keep Android OS dialogs (such as `SYSTEM_ALERT_WINDOW` / „Über anderen Apps einblenden“) isolated in `test_specs/2_common/` subflows so OS-locale changes are updated in one place.

## 3. Pre-Flight Authoring Checklist
- [ ] All standard UI interactions use semantic text / `contentDescription` / `testTag` (no `point: X%, Y%`).
- [ ] Intentional unlock swipe gestures are documented and avoid edge Back zones (`< 4%` / `> 96%`).
- [ ] Every screen, dialog, sheet, and overlay state captures a screenshot to `test_specs/3_temp/screenshots/<iflow>/`.
- [ ] No `hideKeyboard` calls inside dialogs or bottom sheets.
- [ ] Verified idempotency across two consecutive runs.
