# Default 2-Experten Development & Review Workflow (sLock)

> [!IMPORTANT]
> **Standard-Arbeitsweise für alle Entwicklungsaufgaben in sLock**
> Sobald Architektur, Code, Overlay-/Service-Logik, Security, UI oder Tests geändert werden, arbeitet der Orchestrator selbstständig mit diesem **2-Experten-Swarm** (`swarm`-Tool) und **token-sparendem Modell-Routing**, bis beide Experten explizit **100 % Zufriedenheit** melden.

---

## 1. Team-Besetzung & Modell-Routing (Token sparen)

Der Orchestrator wählt bewusst das passende Modell je Aufgabe:

| Roster-Name | Rolle | Modell-Tier | Verantwortung & Abnahme-Tag |
| :--- | :--- | :--- | :--- |
| `software-security-expert` | **Software Design & Security** | **`Gemini Neon (High)`** (bei hochkritischem Security-/Lock-Review ggf. `XHigh`) | Android-Native-Architektur, `WindowManager`-Overlay, ForegroundService, WakeLock, Touch-Blocking, Notfall-Entsperrung, RAM-/Akku-Effizienz, Least-Privilege-Berechtigungen, Code-Qualität → **`100% ZUFRIEDEN [ARCHITEKTUR/SECURITY]`** |
| `app-designer` | **App Design (GUI & Schönheit)** | **`Gemini Neon (High)`** | Visuelle Ästhetik, Einhand-Bedienbarkeit im Fitnessstudio, OLED-Minimalismus, Konsistenz der eigenen sLock-Designsprache, Compose `Semantics`/`contentDescription` & `393px @ 1.3x` Overflow-Freiheit → **`100% ZUFRIEDEN [UI/DESIGN]`** |
| `builder-*` *(optional bei Bedarf)* | Umsetzung / Routine-Code | `Gemini Carbon (Medium)` oder `Gemini Hydrogen (Medium)` | Klar spezifizierte, disjunkte Implementierungs-Slices nach Vorgabe der beiden Experten |
| `qa-runner` *(optional bei Bedarf)* | L3-Tests & Build/Verification | `Gemini Hydrogen (Medium)` oder `flash` | Erstellung/Ausführung von L3-Kotlin-JUnit-Tests, `.\gradlew.bat testDebugUnitTest`, `assembleDebug`, `lintDebug`, Maestro-L1-Checks |
| `monitor` *(optional bei langen Swarms)* | Swarm-Stall-Monitor | `flash` / `Gemini Hydrogen (Low)` | Überwacht Hänger und stößt blockierte Mitglieder an |

**Grundprinzip:**
- Die **starken Modelle (`Gemini Neon (High)` / `XHigh`)** denken, entwerfen, bewerten Security/Architektur/GUI und führen das finale Kreuz-Review durch.
- **Günstigere/schnellere Modelle** erledigen mechanische Umsetzungen, Boilerplate, Test-Ausführungen und Log-Prüfungen.

---

## 2. Verbindlicher 3-Phasen-Ablauf

1. **Phase 1 – Plan & Schnittstellen-Freeze:**
   - Beide Experten inspizieren die betroffenen Dateien und legen Architektur, Security-Invarianten, UI-Struktur sowie **strikte, überschneidungsfreie Datei-Ownerships** auf dem Board fest.
2. **Phase 2 – Parallele Umsetzung (token-effizient):**
   - Disjunkte Datei-Bearbeitung durch die Experten oder nachgelagerte `builder-*` Worker.
   - Parallele Erstellung/Aktualisierung von L2-Spezifikationen (`.l2.py`) und L3-Kotlin-Tests (`L3/*Test.kt`).
3. **Phase 3 – Strenges Kreuz-Review bis 100 % Zufriedenheit:**
   - Beide Experten prüfen die finalen Dateien auf der Festplatte in ihrem Fachgebiet (kein blindes Abnicken!).
   - Jeder `BLOCKER` oder jede relevante `VERBESSERUNG` wird behoben; danach laufen `.\gradlew.bat testDebugUnitTest`, `assembleDebug` (und ggf. `lintDebug` / L1) erneut.
   - Erst wenn **beide Experten** explizit `100% ZUFRIEDEN` melden, wird die Aufgabe abgeschlossen (und bei GitHub-Tickets an den unabhängigen Review- & Ticket-Closer-Subagent übergeben).

---

## 3. Verbindliche Schutzregeln
- `AGENTS.md` bleibt uneingeschränkt gültig (Golden Reference Mandate, Golden-Screenshot-Gate, keine fremden Design-Guidelines).
- **Implementer ≠ Closer:** GitHub-Tickets werden niemals vom umsetzenden Agenten/Orchestrator selbst geschlossen (siehe [LESSONS_LEARNED_TICKET_CLOSURE_AND_WORKTREE_INTEGRITY.md](./LESSONS_LEARNED_TICKET_CLOSURE_AND_WORKTREE_INTEGRITY.md)).
