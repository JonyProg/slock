# Lessons Learned & Mandatory Rule: Independent Ticket Review & Closure Gate

## 1. Context & Root Causes (Lessons Learned)
From cross-project multi-agent development (Swarm `share`-worktrees & multi-ticket execution), two critical failure modes were identified:

1. **Silent Worktree Overwrite Trap:**
   - Parallel workers in `share` worktrees branched from an earlier `HEAD` before prior fixes were committed.
   - Landing a later worker by copying whole files silently overwrote earlier ticket fixes in shared files, even though unrelated tests still passed.
2. **Self-Certification Blind Spot:**
   - The implementing agent/coordinator assumed all tickets were complete based on worker status reports instead of independently verifying the final merged workspace against each ticket's original requirements.

---

## 2. Mandatory Rule: Independent Review & Ticket-Closer Subagent

### A. Strict Separation of Duties (Implementer ≠ Closer)
- The agent or coordinator that implemented changes **MUST NOT** close GitHub issues/tickets directly.
- Ticket closure **MUST** be delegated to an **independent review subagent** (fresh conversation context with no prior implementation bias).

### B. Mandatory Verification Checklist Before Closing Any Ticket
The independent reviewer subagent **MUST** verify every item directly against the **final merged workspace on disk** (never from memory or worker summaries):

1. **Fetch Original Requirements:** Read the full issue description, comments, and any attached screenshots directly from GitHub (`gh issue view <NR> -R JonyProg/slock --comments`).
2. **Verify Final Disk State:** Inspect the exact implementation files (`app/src/`, `test_specs/`) in the main workspace to confirm every requirement, UI element/`contentDescription`, edge case, security constraint, and regression test is genuinely present after all merges.
3. **Verify Green Checks After Final Edit:** Run:
   - `.\gradlew.bat testDebugUnitTest`
   - `.\gradlew.bat assembleDebug`
   - `.\gradlew.bat lintDebug` (when touching Android code/manifest/resources)
   - L1/L2 checks where applicable (respecting the Golden Screenshot gate).
4. **Gate Decision:**
   - **PASS:** Only if 100% verified, post a concise closing comment citing verified files and test results, and close the issue (`gh issue close`).
   - **FAIL / GAP:** Do **NOT** close the ticket. Report the exact gap back to the coordinator for repair and re-review.

### C. Worktree Merge & Patch Discipline
- Never overwrite shared files across parallel `share` worktrees via blind whole-file copy when worktrees share a stale `HEAD`.
- Commit or rebase between waves, enforce strictly disjoint file ownership, or run a deterministic diff-audit confirming every prior fix hunk remains intact before final review.
