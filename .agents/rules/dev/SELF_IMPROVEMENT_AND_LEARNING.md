# Autonomous Self-Improvement & Continuous Learning Standards (sLock)

## 1. Core Mandate: The Evolving Agent

Whenever the developer provides feedback, corrects an approach, establishes a new design pattern, or clarifies project conventions, the Agent **MUST autonomously persist this learning into its rules and skills repositories** (`.agents/rules/` and `.agents/skills/`).

---

## 2. Learning Triggers & Action Protocol

1. **Direct Correction or Preference**: Identify the affected domain/rule and immediately update the relevant file in `.agents/rules/` or `.agents/skills/`.
2. **Repeated Workflow (2+ occurrences)**: Propose packaging the workflow into a reusable Skill with deterministic Python/PowerShell scripts.
3. **Architecture / Tooling Evolution**: Update project standard instructions and verification gates immediately.
4. **Discovered Quirks / Edge Cases**: Document Android/Overlay/Maestro gotchas directly in the relevant rule file.

---

## 3. Ironclad Invariant: App Code Protection During Testing

- **The Golden Reference Principle:** Test specifications (`test_specs/`) are the definitive reference for app quality.
- **Strict Authorization Requirement:** If any failure, missing selector, or defect occurs during the creation, debugging, or execution of L1, L2, or L3 tests, the Agent **MUST NOT** modify application code (`app/src/...`) autonomously — even under Turbo settings. Propose the exact fix and wait for explicit developer approval.

---

## 4. Proactive Automation-First Mandate (Python & Tooling over Manual Work)

Repetitive, multi-step, mechanical, or error-prone activities (screenshot syncing, device prep, fixture seeding, test report generation) must be automated through deterministic Python/PowerShell scripts with `--dry-run`, validation checks, and audit logging.
