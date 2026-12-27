# sLock

Schlanke, effiziente Android-Native-App (Kotlin), die einen schwarzen Bildschirm-Overlay über laufende Apps (z. B. YouTube im Fitnessstudio) legt und Touch-Eingaben blockiert, bis sie über eine clevere Entsperr-Geste wieder freigegeben wird.

## Tech-Stack
- **Plattform:** Android Native (`minSdk 26`, `compileSdk 35`, `targetSdk 35`)
- **Sprache:** Kotlin 2.0 (Java 17)
- **UI:** Jetpack Compose (Konfiguration) + schlanke native Android `View` (geplantes OLED-Overlay)
- **Build:** Gradle Wrapper 8.12 (`com.jonyprog.slock`)
- **Repository:** https://github.com/JonyProg/slock

## Entwicklung & Agent-Setup
- **Regeln & Direktiven:** `AGENTS.md` und `.agents/rules/`
- **2-Experten-Swarm:** Software Design & Security + App Design (GUI & Schönheit), orchestriert mit token-sparendem Modell-Routing (siehe `.agents/rules/dev/TWO_EXPERT_SWARM_WORKFLOW.md`).
- **Eigenes App-Design:** Design-Richtlinien werden separat für sLock definiert (keine Übernahme von Estilo/Loro).
- **Autonomer GitHub-Workflow:** Siehe `.agents/rules/dev/GITHUB_AUTONOMOUS_WORKFLOW.md`.

## 3-stufiges Testsystem (`test_specs/`)
- **L1 (Maestro UI-Flows & Golden Screenshots):** `test_specs/1_<screen>/<iflow>/<flow>.yaml`
- **L2 (Pseudo-Python App-Spezifikation):** `test_specs/1_<screen>/<iflow>/<flow>.l2.py`
- **L3 (Kotlin JUnit-Tests):** `test_specs/1_<screen>/<iflow>/L3/<Flow>Test.kt` (automatisch in Gradle `test` sourceSet eingebunden)

## Wichtige Befehle
```powershell
# L3 Kotlin Unit-Tests ausführen
.\gradlew.bat testDebugUnitTest

# Debug-APK bauen
.\gradlew.bat assembleDebug

# Android Lint prüfen
.\gradlew.bat lintDebug

# Pixel 10 Pro AVD sichtbar starten
python test_specs\2_test_runner\run_visible_emulator.py

# Test-Stufe über Runner ausführen (Sanity | Dev | Full)
powershell -File .agents\skills\test-runner\scripts\run_tier.ps1 -Tier Dev -Flow smoke_app_launch

# Golden Screenshots vergleichen
python test_specs\2_test_runner\golden_screenshot_test\compare_screenshots.py --flow iflow_smoke_app_launch
```
