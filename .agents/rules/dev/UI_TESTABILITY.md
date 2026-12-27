# UI Testability & Semantic Automation Standards (Android Native & Maestro)

## 1. Core Principle

Flaky and brittle UI tests are almost always caused by ambiguous selectors or reliance on screen coordinates. In **sLock**, UI testing with **Maestro** is a first-class citizen.

**Core Mandate:**
Every standard user interface control must be architected so Maestro can identify and interact with it deterministically via **semantic text, `contentDescription`, or `testTag` / resource ID**, with **zero reliance on screen coordinates**.

---

## 2. Interactive Element Requirements (Jetpack Compose & Android Views)

### A. Jetpack Compose Elements With Explicit Text
Buttons/rows with visible German text (`Button`, `TextButton`, `ListItem`) are directly testable via `tapOn: "<Exakter Text>"`.
- Also attach stable `Modifier.testTag("<snake_case_id>")` for disambiguation when needed.

### B. Icon-Only & Custom Controls (Mandatory `contentDescription` / `semantics`)
Any interactive control without permanent text **MUST** declare a clear German `contentDescription`:

```kotlin
IconButton(
    onClick = { ... },
    modifier = Modifier
        .testTag("settings_button")
        .semantics { contentDescription = "Einstellungen öffnen" }
) {
    Icon(imageVector = Icons.Default.Settings, contentDescription = null)
}
```

For custom clickable containers:
```kotlin
Box(
    modifier = Modifier
        .testTag("lock_card")
        .semantics(mergeDescendants = true) {
            contentDescription = "Sperrmodus aktivieren"
            role = Role.Button
        }
        .clickable { ... }
) { ... }
```

### C. Native Android Overlay `View`
The lightweight OLED black-screen overlay `View` MUST also expose meaningful German accessibility metadata (`view.contentDescription = "sLock Sperrbildschirm aktiv"`, clear `view.id` / resource name) so Maestro and Accessibility services can verify lock state without fragile pixel guesses.

---

## 3. Semantic Wording & Language Standards
- **Language**: All `contentDescription` and visible UI labels must be clear, descriptive **German**.
- **Intent-Driven**: Describe the **action** (`"Sperrmodus aktivieren"`, `"Einstellungen öffnen"`), never the icon graphic (`"Schloss"`, `"Zahnrad"`).

---

## 4. Zero-Coordinate Enforcement & Code Change Permissions
- **Prohibition:** `point: X%, Y%` taps are forbidden for standard UI controls.
- **Exception:** Intentional physical unlock gestures (e.g. drawing/swiping an unlock pattern across the black overlay) may use explicit percentage swipes when documented clearly in the L1 flow.
- **Strict Authorization Rule:** The Agent is **STRICTLY PROHIBITED** from silently adding or modifying `contentDescription` / `testTag` in `app/src/` during testing. Propose the exact change and **WAIT for explicit permission**.

---

## 5. Development Workflow Checklist
- [ ] Every icon-only button has an explicit German `contentDescription`.
- [ ] Every custom clickable container uses `semantics(mergeDescendants = true)` + `Role`.
- [ ] Every key control has a stable `testTag` or View ID.
- [ ] Verified in Maestro / `Pixel_10_Pro` AVD accessibility hierarchy.
