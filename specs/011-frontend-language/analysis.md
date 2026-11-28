# Specification Analysis Report: S1-F11

**Date**: 2026-11-26, before implementation (G5). Inputs: spec.md (4 ACs from FE-13), plan.md,
tasks.md, constitution 2.1.0.

| ID | Category | Severity | Location | Summary | Action |
| --- | --- | --- | --- | --- | --- |
| C1 | Coverage | MEDIUM | AC-S1-F11-001-03 | "Every interface text" cannot be checked one by one in tests. | `tsc` enforces the same keys in both dictionaries (FR-001); tests check one string per area (shell, form, error, housing) plus date and money. |
| U1 | Underspecification | LOW | AC-S1-F11-001-04 | Enum values (role, status) are interface text, not user data. | Enum labels are translated; free text from people is not. |
| P1 | Constitution | LOW | Principle X | `localStorage` holds a preference. | Allowed: Principle X forbids credentials only; the value is `vi` or `en`. |

Metrics: 4 ACs, 2 FRs; 0 CRITICAL, 0 HIGH, 1 MEDIUM, 2 LOW.
