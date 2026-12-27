# Autonomer GitHub-Workflow (sLock)

Repository: `https://github.com/JonyProg/slock` (`JonyProg/slock`)

Authentifizierung erfolgt über die systemweit konfigurierte GitHub CLI (`gh`) und den Git-Credential-Helper (`gh auth git-credential`). Zugangsdaten werden **niemals** im Repository gespeichert.

---

## 1. End-to-End Ticket-Lebenszyklus

1. **Offene Tickets abrufen:**
   ```powershell
   gh issue list -R JonyProg/slock --state open --json number,title,labels,assignees,body
   ```
   Einzelnes Ticket vollständig inkl. Kommentare lesen:
   ```powershell
   gh issue view <NR> -R JonyProg/slock --comments
   ```

2. **Ticket übernehmen (Status sichtbar machen):**
   ```powershell
   gh issue comment <NR> -R JonyProg/slock --body "Übernommen: Planung & Umsetzung über 2-Experten-Swarm gestartet."
   ```

3. **Umsetzung & Verifikation im 2-Experten-Swarm:**
   - Plan & Schnittstellen-Freeze (`software-security-expert` + `app-designer`).
   - Disjunkte Implementierung (delegiert auf token-sparende Modelle bei Routine-Arbeit).
   - Synchronisation der betroffenen 3-Layer-Testspezifikationen (`L1` / `L2` / `L3`).
   - Pflicht-Checks nach dem letzten Edit:
     ```powershell
     .\gradlew.bat testDebugUnitTest
     .\gradlew.bat assembleDebug
     .\gradlew.bat lintDebug
     ```
   - Bei UI-Änderungen zusätzlich: Entwickler an iFlow-/Golden-Screenshot-Prüfung erinnern (Golden Samples niemals autonom überschreiben!).

4. **Commit & Push:**
   ```powershell
   git status
   git add <geänderte-dateien>
   git commit -m "feat(#<NR>): <kurze präzise beschreibung>"
   git push
   ```
   *(Niemals `local.properties`, Secrets, Keystores oder `test_specs/3_temp/` committen.)*

5. **Unabhängiges Review & Ticket-Schließung (Implementer ≠ Closer):**
   - Einen **unabhängigen Review-Subagenten** mit frischem Kontext starten.
   - Dieser prüft alle Ticket-Anforderungen direkt gegen den finalen Dateistand + grüne Gradle-Checks.
   - Nur bei **100 % PASS** kommentiert und schließt der Review-Subagent das Ticket:
     ```powershell
     gh issue close <NR> -R JonyProg/slock --comment "Verifiziert in Commit <SHA>. Geprüfte Dateien & Tests: ..."
     ```
   - Bei Lücken bleibt das Ticket offen und geht zurück an den Orchestrator zur Nachbesserung.

---

## 2. Sicherheits- & Eskalationsgrenzen
- Keine destruktiven Git-Befehle (`push --force`, `reset --hard` auf gepushten Branches) ohne ausdrückliche Freigabe.
- Bei unklaren Ticket-Anforderungen, potenziell riskanten Android-Berechtigungen oder Golden-Sample-Updates zuerst beim Entwickler nachfragen.
