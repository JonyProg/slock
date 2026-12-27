# sLock Agent Directives & Invariant Project Rules

> [!CRITICAL]
> **GOLDEN REFERENCE MANDATE: ZERO AUTONOMOUS APP CODE CHANGES DURING TESTING**
>
> 1. **Test Specs are the Golden Reference**:
>    Test specifications (`test_specs/`: L1 Maestro flows, L2 Technical specs, L3 Kotlin JUnit tests) exist to guarantee and measure application quality against real requirements. Silently adapting or modifying the application code (`app/src/...`) to make tests pass completely invalidates the integrity and purpose of automated testing.
>
> 2. **Strict Prohibition of Unauthorized App Modifications**:
>    Whenever errors, missing selectors, unexpected UI behaviors, or test failures occur during the creation, debugging, or execution of L1, L2, or L3 tests:
>    - **The Agent is STRICTLY FORBIDDEN from modifying any application code (`app/src/...`) autonomously.**
>    - **Protocol Required**:
>      1. **Describe Clearly**: Provide a structured, transparent summary detailing:
>         - What error occurred during test execution or authoring.
>         - What in the app code would need to be changed, in which file, and **why**.
>         - Whether alternative test-side adjustments are possible.
>      2. **Wait for Explicit Approval**: Ask for developer permission and **WAIT** for explicit authorization before modifying a single line of application code.
>
> 3. **Universal Applicability (Even in Turbo Mode)**:
>    This rule applies unconditionally across all environments and modes, **including Turbo project settings (`AGENT_PERMISSION_PRESET_TURBO`)**. Turbo permissions grant tool execution autonomy, NOT architectural or code-change authority without developer consent when testing.

> [!IMPORTANT]
> **PROACTIVE AUTOMATION-FIRST MANDATE: PYTHON & TOOLING OVER MANUAL REPETITION**
>
> **Leitprinzip: "Weniger Fehler, weniger Tokens, schneller"**
> - Bei sämtlichen Arbeitsabläufen, wiederkehrenden Schritten, Datenmanipulationen, Synchronisationen, Resets oder Validierungen soll der Agent **immer aktiv und selbstständig vorschlagen**, diese Aufgaben durch deterministische Python- oder PowerShell-Skripte zu lösen.
> - **Protokoll**:
>   1. **Selbstständig vorschlagen & mit Entwickler diskutieren**: Sobald manuelle oder wiederkehrende Abläufe auftreten, schlägt der Agent ein konkretes Automatisierungs-/Skript-Konzept vor.
>   2. **Implementieren & gründlich testen**: Skripte fehlertolerant, deterministisch (Validierungen, Checksummen, Logging) und performant erstellen.
>   3. **Skills & Instructions sofort aktualisieren**: Den neuen Ablauf unmittelbar in den zugehörigen Skills (`.agents/skills/`) und Regeln (`.agents/rules/`) verankern.

> [!CRITICAL]
> **EXHAUSTIVE GUI INTERACTION & MANDATORY SCREENSHOT DIRECTIVE (L1 IFLOWS)**
>
> **Leitprinzip: "Lückenlose GUI-Erprobung & 100% visuelle Change-Detection"**
> 1. **Vollständige Interaktions-Abdeckung in allen iFlows**:
>    - **Alle Buttons & Klickflächen**: Jeder Button, Icon-Button, Switch, Card, Quick-Settings-Tile-Trigger und Tab im getesteten Bereich muss interaktiv bedient werden.
>    - **Alle Screens & Modale**: Jeder Screen, Unter-Screen, Dialog, Bottom Sheet und Berechtigungs-Prompt-Hinweis muss aufgerufen und angezeigt werden.
>    - **Alle Listen & scrollbaren Ansichten**: Jede Liste muss gescrollt werden (Top, Bottom, Re-Scroll).
>    - **Alle Eingabefelder & Slider**: Jedes Feld und jeder Slider (z. B. Helligkeit, Entsperr-Schwelle, Timer) muss in relevanten Zuständen erprobt werden.
>    - **Alle Sonder-Interaktionen**: Sperr-/Overlay-Aktivierung, Touch-Block-Prüfung und Entsperr-Gesten müssen verifiziert werden.
>
> 2. **Sichtbare Auswirkungen zwingend in der GUI überprüfen**:
>    - Reine Klicks ohne Überprüfung sind verboten. Jede Benutzeraktion muss über explizite Assertions (`assertVisible`, `assertNotVisible`, veränderte Status-Texte/Badges) direkt in der GUI bestätigt werden.
>
> 3. **Lückenlose Screenshot-Dokumentation für jeden visuellen Zustand**:
>    - Von **JEDEM Dialog**, **JEDEM Screen**, **JEDEM Bottom Sheet**, **JEDER Meldung** sowie **JEDEM relevanten Zwischenzustand** (inkl. aktivem Sperr-Overlay) **MUSS zwingend ein Screenshot** (`- takeScreenshot: test_specs/3_temp/screenshots/...`) aufgenommen werden!
>    - Dies stellt über den Deviation Index (`compare_screenshots.py`) eine zuverlässige Change-Detection sicher.

---

## 1. Directory System & Folder Prefixes (`test_specs/`)

```text
test_specs/
├── 1_<screen_name>/            # [Prefix 1_]: Screen folders (e.g. 1_Main, 1_Overlay, 1_Settings)
│   └── iflow_<name>/
│       ├── <name>.yaml         # L1 Maestro flow
│       ├── <name>.l2.py        # L2 Technical spec (Pseudo-Python)
│       ├── golden_screenshots/ # Frozen, approved visual golden samples (Git-tracked)
│       └── L3/                 # Headless Kotlin JUnit tests (auto-linked into Gradle `test`)
│           └── <Flow>Test.kt
│
├── 2_<helper_data>/            # [Prefix 2_]: Data, helpers & test runners
│   ├── 2_test_data/            # Fixtures & static test inputs
│   ├── 2_common/               # Shared Maestro subflows
│   └── 2_test_runner/          # Test runners & tooling
│       └── golden_screenshot_test/ # compare_screenshots.py, copy_golden_screenshots.py, rules.yaml, waiver.yaml
│
├── 3_<runtime_temp>/           # [Prefix 3_]: Runtime temporary artifacts (in .gitignore)
│   └── 3_temp/
│       ├── screenshots/        # Fresh runtime screenshots & /diffs
│       └── run_logs/           # Execution logs & visual comparison JSON reports
│
├── all_tests_suite.yaml
├── config.yaml
└── smoke_suite.yaml
```

> [!IMPORTANT]
> **Mandatory Folder Categorization Clarification**:
> Whenever the Agent needs to create a new folder under `test_specs/` and the category prefix (`1_`, `2_`, or `3_`) is not 100% unambiguous, the Agent **MUST ASK THE DEVELOPER** for clarification before creating the folder.

---

## 2. Golden Screenshot Visual Regression Lifecycle & Threshold Protocol

sLock uses automated visual regression testing comparing runtime screenshots (`3_temp/screenshots/`) against versioned Golden Samples (`golden_screenshots/`).

### A. Lifecycle & Update Gate
1. **GUI Change Detection**: When application UI code changes in `app/src/`, the Agent **MUST remind the developer** to update the affected iFlow.
2. **Delegation & Execution**: If the developer agrees, the Agent adapts the iFlow (selectors, assertions) and runs the test on the device.
3. **Strict Approval Gate**: Golden Samples (`golden_screenshots/`) are **ONLY updated/overwritten with explicit developer permission**. The Agent never overrides Golden Samples autonomously.

### B. Automated Post-L1 Comparison & Intelligent Deviation Index
At the end of every L1 test run, `test_specs/2_test_runner/golden_screenshot_test/compare_screenshots.py` outputs an **Intelligent Deviation Index (% abweichende Pixel)**:
- **`<= TH0` (0.20%)**: PASS – Identisch / vernachlässigbare Render-Schwankungen.
- **`> TH0` bis `TH1` (0.21% - 2.00%)**: WARNING (TH0) – Kleinere Text- oder Icon-Abweichungen. Test besteht mit Hinweis.
- **`> TH1` bis `TH2` (2.01% - 8.00%)**: REVIEW_REQUIRED (TH1) – Signifikante visuelle Änderungen. Müssen geprüft werden, brechen den Lauf aber nicht ab.
- **`> TH2` (> 8.00%)**: CRITICAL_FAIL (TH2) – Gravierende Abweichung -> **Testabbruch & Quality Gate blockiert**.

### C. Waiver Registry (`waiver.yaml`)
Screenshots mit unvermeidbar dynamischen Inhalten (z. B. YouTube-Playback hinter einem halbtransparenten Zustand oder System-Dialoge) werden in `waiver.yaml` erfasst.

### D. Bidirektionaler Abgleich (`[NEW]` & `[ORPHAN]`)
1. **`[NEW]` (`NEW_UNAPPROVED`)**: Neuer Screenshot ohne Golden Sample -> Hinweis im Report. Übernahme (`--mode new` / `--mode sync`) **nur nach ausdrücklicher Entwickler-Freigabe**.
2. **`[ORPHAN]` (`MISSING_IN_RUNTIME`)**: Golden Sample fehlt im Testlauf -> `CRITICAL_FAIL`. Bereinigung (`--mode clean-orphans` / `--mode sync`) **nur nach ausdrücklicher Entwickler-Freigabe**.
3. **Striktes Verbot autonomer Synchronisation**: `copy_golden_screenshots.py` darf niemals eigenmächtig mit schreibenden Modi ausgeführt werden.

### E. Deterministisches Kopieren (`copy_golden_screenshots.py`)
```powershell
python test_specs/2_test_runner/golden_screenshot_test/copy_golden_screenshots.py --flow <flow> --mode all
python test_specs/2_test_runner/golden_screenshot_test/copy_golden_screenshots.py --flow <flow> --mode new
python test_specs/2_test_runner/golden_screenshot_test/copy_golden_screenshots.py --flow <flow> --files <file1.png>
python test_specs/2_test_runner/golden_screenshot_test/copy_golden_screenshots.py --flow <flow> --mode clean-orphans
python test_specs/2_test_runner/golden_screenshot_test/copy_golden_screenshots.py --flow <flow> --mode sync
python test_specs/2_test_runner/golden_screenshot_test/copy_golden_screenshots.py --flow <flow> --dry-run
```

---

## 3. UI/UX Design System Standards (sLock-eigen – folgt separat)

> [!NOTE]
> **Keine Übernahme von Estilo/Loro Design-Guidelines!**
> sLock erhält eigene Design-Instructions (z. B. OLED-schwarzes Sperr-Design, Einhand-Bedienung im Fitnessstudio, minimalistische Konfigurations-UI). Bis diese Richtlinien explizit definiert und hier / in `.agents/skills/slock-ui-design-system/` verankert sind, dürfen keine fremden Farb- oder Komponenten-Vorgaben angenommen werden.

---

## 4. Android Native Efficiency, Architecture & Security Standards
- **Kotlin First & Lean Footprint**: Reine Android-Native-Entwicklung in Kotlin (`minSdk 26`, `compileSdk 35`, `targetSdk 35`), keine unnötigen Libraries, kein Flutter.
- **Minimal RAM & Battery**: Das schwarze OLED-Sperr-Overlay soll als extrem schlanke native Android `View` (kein Compose-Tree im Dauerbetrieb) laufen; Jetpack Compose nur für Konfiguration / Haupt-UI.
- **Overlay & Security Hygiene**:
  - Nur minimal nötige Berechtigungen anfordern (Least Privilege, klare Nutzerführung).
  - Kein Internet-Zugriff, keine Telemetrie, keine Secrets im Repo.
  - Sicheres Handling von Overlay-Fenstern (`WindowManager`), Foreground-Service-Lifecycle, WakeLock-Freigabe und Touch-Blockierung.
  - Kein ungewolltes Aussperren des Nutzers (Fallback-/Notfall-Entsperrkonzept durch `software-security-expert` absichern).
- **UI Testability**: Alle interaktiven Compose-/View-Elemente tragen eindeutige deutsche `contentDescription` / `Semantics` bzw. `testTag` (siehe [.agents/rules/dev/UI_TESTABILITY.md](./.agents/rules/dev/UI_TESTABILITY.md)).
- **Language**: Kommunikation mit dem Entwickler sowie alle App-UI-Texte sind strikt auf **Deutsch**.

---

## 5. Default Development & Review Workflow (2-Experten-Swarm & Token-Spar-Routing)

Für **alle Feature-Implementierungen, Bugfixes, Refactors, Security- und UI-Änderungen** ist der **2-Experten-Swarm Workflow** aus [.agents/rules/dev/TWO_EXPERT_SWARM_WORKFLOW.md](./.agents/rules/dev/TWO_EXPERT_SWARM_WORKFLOW.md) verbindlicher Standard:
- **Experte 1 – `software-security-expert` (Software Design & Security)** -> Architektur, Overlay/Service/Touch-Lock, RAM-/Akku-Effizienz, Android-Security & Code-Qualität (`100% ZUFRIEDEN [ARCHITEKTUR/SECURITY]`).
- **Experte 2 – `app-designer` (App Design – GUI & Schönheit)** -> Visuelles Design, Fitnessstudio-Usability, Ästhetik, `Semantics`/`contentDescription` & Overflow-Freiheit (`100% ZUFRIEDEN [UI/DESIGN]`).
- **Besseres Modell für Experten:** Beide Experten laufen auf **`Gemini Neon (High)`** (bzw. `XHigh` bei besonders kritischen Architektur-/Security-Reviews).
- **Token-sparendes Orchestrator-Routing:** Routine-Implementierung, L3-Kotlin-Tests, Gradle-/Maestro-Ausführung und Monitoring werden vom Orchestrator auf schlankere/schnellere Modelle (`Gemini Carbon (Medium)` / `Gemini Hydrogen (Medium)` / `flash`) delegiert.
- **Konvergenz-Gate:** Iteration über Plan -> disjunkte Umsetzung -> Kreuz-Review, bis **beide Experten explizit `100% ZUFRIEDEN` melden**.
- **Antwortstil:** Kurz, sachlich, übersichtlich.

---

## 6. Autonomous GitHub Workflow & Independent Ticket Closure Gate
- **Repository:** `https://github.com/JonyProg/slock` (via `gh` CLI).
- **Autonomer Ablauf:** Siehe [.agents/rules/dev/GITHUB_AUTONOMOUS_WORKFLOW.md](./.agents/rules/dev/GITHUB_AUTONOMOUS_WORKFLOW.md).
- **Implementer ≠ Closer:** GitHub-Tickets dürfen **niemals** vom umsetzenden Agenten/Orchestrator selbst geschlossen werden. Vor dem Schließen prüft ein unabhängiger Review-Subagent (frischer Kontext) den finalen gemergten Workspace, Gradle-Checks (`testDebugUnitTest`, `assembleDebug`, `lintDebug`) und alle Ticket-Akzeptanzkriterien (siehe [.agents/rules/dev/LESSONS_LEARNED_TICKET_CLOSURE_AND_WORKTREE_INTEGRITY.md](./.agents/rules/dev/LESSONS_LEARNED_TICKET_CLOSURE_AND_WORKTREE_INTEGRITY.md)).
