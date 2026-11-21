# Sprint 1 traceability: candidate coverage baseline (00C)

**Status: CANDIDATE BASELINE. Draft until BA/PO sign-off.** No user story or acceptance criterion is approved. No `approval_ref` is recorded, no AC is `ready`, and every implementation link is empty on purpose. Prepared 2026-11-21.

**Files**

| File | Role |
| --- | --- |
| [`registry.json`](registry.json) | The canonical, machine-readable link index |
| [`TRACEABILITY.md`](TRACEABILITY.md) | A read-only view **generated** by `trace.py matrix`; never edit it by hand |
| This document | Explains the baseline and lists what needs a human decision |

**Wording ownership.** BR wording stays in the original BA files. US and AC wording here is *proposed*; it becomes canonical only when copied into each feature's Spec Kit `spec.md`.

**Paths.** All paths in the registry are relative to the repository root. Original sources are under `backend/docs/` (§1).

## 0 Inputs read, and missing evidence

**Read:** `docs/reviews/sprint1/` (00-source-inventory, 00-requirements-traceability, 00-source-conflicts, 01-ba-decisions, 01-diagram-audit, 01-design-invariants, 01-diagram-to-schema-risks), `docs/design/erd-v1.md` (revision 2.1), and the original BA, API, architecture and access sources they cite. Every registry locator was checked to exist literally in its file before the registry was written.

| Missing or unreadable item | Effect on this baseline |
| --- | --- |
| `02-independent-counter-review.md`, `03-design-decisions.md` and `04-design-gate.md` (named in the request) **do not exist** | The closest equivalents are: 01-diagram-audit §5 and §11 (counter-review by an AI subagent, **not** a human); 01-ba-decisions (BA answers relayed by the user, whose originals `ask.md` and `ask2.md` are untracked at the repository root); and 01-diagram-audit §10 (gate recommendation ACCEPT WITH CONDITIONS, **not** owner approval). With no approved design gate, **no AC can be `ready`.** |
| Original Sprint CSV: **resolved.** Restored by the user and committed (`3b8f255`) at `docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` | Each story now cites its original CSV row (locator `2,<WBS>,`), and ACs cite the CSV acceptance clauses they implement. The file is Windows-1252 encoded; every locator is ASCII and verified. |
| Texts of BR-AUTH-147–149, 151–153 and 162–174 (cited in Auth §10.4) | Not registered: they cannot be invented. ACs AC-S1-F03-002-02 and AC-S1-F03-002-03 are **blocked** (`SRC-MISSING-BR-AUTH-147-174`). |
| Decision registers DMS 1–8, RT-01–RT-27, TD-001–TD-025 | Not referenced as evidence; their content is UNVERIFIED |
| BR-AUTH-08–10, defined only in the DOCX exemplar | Not registered: illustrative template, not the corrected specification |

## 1 Trace layout (TRC-LAYOUT: option B, chosen by the user on 2026-11-21)

**Layout:**

- The registry, the generated matrix and this document live in the repository-root `docs/traceability/`, next to `TRACEABILITY_CONTRACT.md`.
- Spec Kit features live in the repository-root `specs/`.
- Original BA sources stay where they are, in `backend/docs/`.
- Future code and test links will be `backend/src/...`; JUnit reports will be `backend/target/...`.

**Tool change.** `tools/traceability/traceability/trace.py` gained an opt-in, repeatable `--source-prefix` flag. Its default stays `docs/`, so forgetting the flag fails loudly instead of loosening the check. Prefixes must be relative folders ending in `/` and cannot escape `--root`. Existence checks and literal-locator checks are unchanged. Three new tests in `tests/test_trace.py` cover it.

**Commands**, run from the repository root:

```text
python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/
python tools/traceability/traceability/trace.py matrix   --source-prefix backend/docs/ --out docs/traceability
python tools/traceability/traceability/trace.py impact   --source-prefix backend/docs/ --br BR-RM-03
```

The contract's own examples (`TRACEABILITY_CONTRACT.md` §6) omit the flag and use the path `tools/traceability/trace.py`. The actual script is at `tools/traceability/traceability/trace.py`, and the flag is required in this repository.

## 2 Counts

| Item | Count |
| --- | --- |
| Business rules registered | 225 (confirmed 22, draft 180, disputed 3, retired 20) |
| BR coverage | linked to a draft AC: 117; deferred only: 82; blocked only: 3; explicit scope exclusions: 3; retired: 20 |
| User stories | 28 (all `draft`) |
| Acceptance criteria | 119 (draft 103, blocked 8, deferred 8, ready 0) |
| AC basis | BR 74, DECISION 35, TECHNICAL 10, WBS 0 |
| Code, test, database and delivery links | 0 (none exist yet) |
| Design links | 3 (draft ERD v1 and design invariants; not approvals) |

**BR status rules:**

- **`confirmed`** only for Room v0.4 BRs that the owner-approved reconciliation cites (`docs/ba/README.md`, `docs/ba/access-control-matrix.md`, 2026-11-11; the signer cannot be independently verified).
- **`disputed`:** BR-AUTH-42, 84 and 92 (FND-35).
- **`draft`:** every other BR, because both source specifications are marked Draft.
- **`retired`:** rules marked retired in the sources, kept only to stop their IDs being reused.

## 3 WBS coverage

| WBS | Stories | Note |
| --- | --- | --- |
| 1.01 | — | BA deliverable; outside the backend scope; no story |
| 1.02 | — | UX deliverable; outside the backend scope; no story |
| 1.03 | US-S1-F01-002, US-S1-F01-003, US-S1-F02-005, US-S1-F05-002 | Original CSV row `2,1.03,` |
| 1.04 | US-S1-F01-004, US-S1-F01-005, US-S1-F01-006 | Original CSV row `2,1.04,` |
| 1.05 | US-S1-F01-001 | Original CSV row `2,1.05,` |
| 1.06 | US-S1-F02-001, US-S1-F02-002, US-S1-F02-003, US-S1-F02-004, US-S1-F02-005, US-S1-F02-006, US-S1-F02-007, US-S1-F03-002 | Original CSV row `2,1.06,` |
| 1.07 | US-S1-F01-005, US-S1-F02-006, US-S1-F03-001, US-S1-F03-002, US-S1-F03-003, US-S1-F03-004 | Original CSV row `2,1.07,` |
| 1.08 | US-S1-F01-005, US-S1-F02-004, US-S1-F04-001, US-S1-F04-002, US-S1-F04-003, US-S1-F04-004, US-S1-F04-005, US-S1-F04-006, US-S1-F04-007, US-S1-F04-008, US-S1-F04-009, US-S1-F05-001, US-S1-F05-002 | Original CSV row `2,1.08,` |
| 1.09 | US-S1-F01-001 | Cross-cutting QA; covered by the test obligations of every AC and by US-S1-F01-001 |

### CSV clauses superseded by later decisions

The CSV sets the desired scope, but later decisions take precedence (00-source-conflicts §0). These clauses are traced to the decision that replaced them; none is silently dropped.

| WBS | CSV clause | Superseded by | Traced in |
| --- | --- | --- | --- |
| 1.06 | "change password", "Passwords hashed" | Q-01 / DEC-01: Google OIDC only, no local password. **Reinstated 2026-11-21 by BQ-25** (owner). | AC-S1-F02-011-06, AC-S1-F02-012-01 (AC-S1-F02-002-10 superseded) |
| 2.03 | "admin CRUD/import" (the import part) | BQ-34: student CSV/XLSX import is dropped | AC-S1-F02-007-03 (superseded) |
| 1.06 | "Students see their own profile and room" (own room) | Q-15: allocation is Sprint 2 | AC-S1-F05-002-04 (deferred) |
| 1.04, 1.08 | "Bed", "beds", "one active bed per student enforced by DB constraint" | Q-06 (capacity only, no BED entity); BQ-11 (per-student non-overlap from Sprint 2) | AC-S1-F04-009-03 (deferred) |
| 1.07 | "Administrator manages student profiles (CRUD, search, archive)" | DEC-08 role mapping; Q-09 (archive = deactivation); BR-AUTH-68 (no delete) | AC-S1-F03-004-01, AC-S1-F03-004-06 |
| 1.08 | "Administrator manages buildings, rooms, beds and occupancy"; "rooms under maintenance accept no residents" | DEC-08 (Housing Manager and Accommodation Staff); allocation is Sprint 2 (Q-15) | US-S1-F04-*, AC-S1-F04-009-03 (deferred) |

## 4 Proposed user stories and acceptance criteria

The full Given/When/Then text of each AC is in `registry.json` and `TRACEABILITY.md`. Planned `spec.md` paths are per feature (§1).

### S1-F01: Platform foundation and cross-cutting conventions (WBS 1.03, 1.04, 1.05, 1.09)

> **Superseded on 2026-11-21.** S1-F01 is now specified in [specs/001-platform-foundation/spec.md](../../specs/001-platform-foundation/spec.md), which owns its US and AC wording.
>
> - The registry now holds 10 stories and 42 ACs for S1-F01: 41 draft and 1 deferred (AC-S1-F01-010-02, BQ-14).
> - The table below is the original 00C candidate list, kept for history. Its IDs are unchanged.

| Story | Title | Persona | ACs (draft / blocked / deferred) |
| --- | --- | --- | --- |
| US-S1-F01-001 | Buildable, testable backend skeleton with CI | Developer | 3 / 0 / 0 |
| US-S1-F01-002 | Module boundaries are enforced | Developer | 2 / 0 / 0 |
| US-S1-F01-003 | Shared HTTP conventions | API client | 5 / 0 / 0 |
| US-S1-F01-004 | Automatic soft-delete filtering with explicit bypass | Developer | 2 / 0 / 0 |
| US-S1-F01-005 | Audit trail for audited operations | Auditor (System Administrator / Housing Manager) | 3 / 0 / 0 |
| US-S1-F01-006 | Single business calendar for dates | Developer | 1 / 0 / 0 |

| AC | Kind | Status | Basis | BR IDs |
| --- | --- | --- | --- | --- |
| AC-S1-F01-001-01 | positive | draft | TECHNICAL | — |
| AC-S1-F01-001-02 | positive | draft | TECHNICAL | — |
| AC-S1-F01-001-03 | negative | draft | TECHNICAL | — |
| AC-S1-F01-002-01 | negative | draft | TECHNICAL | — |
| AC-S1-F01-002-02 | negative | draft | TECHNICAL | — |
| AC-S1-F01-003-01 | positive | draft | TECHNICAL | — |
| AC-S1-F01-003-02 | security | draft | TECHNICAL | — |
| AC-S1-F01-003-03 | negative | draft | TECHNICAL | — |
| AC-S1-F01-003-04 | boundary | draft | TECHNICAL | — |
| AC-S1-F01-003-05 | security | draft | TECHNICAL | — |
| AC-S1-F01-004-01 | positive | draft | DECISION | — |
| AC-S1-F01-004-02 | positive | draft | DECISION | — |
| AC-S1-F01-005-01 | positive | draft | BR | BR-RM-38, BR-RT-10, BR-AUTH-47, BR-AUTH-96, BR-AUTH-40 |
| AC-S1-F01-005-02 | negative | draft | BR | BR-RT-10, BR-AUTH-86 |
| AC-S1-F01-005-03 | positive | draft | DECISION | — |
| AC-S1-F01-006-01 | boundary | draft | DECISION | — |

### S1-F02: Identity, sign-in and sessions (WBS 1.06, 1.03)

> **Superseded on 2026-11-21.** S1-F02 is now specified in [specs/002-identity-session/spec.md](../../specs/002-identity-session/spec.md), which owns its US and AC wording. The spec keeps every ID below, adds US-S1-F02-008 and 009 and 29 ACs (64 in total), and changes the status of AC-S1-F02-002-08, 003-05, 003-06, 003-07 and 003-08 to `blocked`. The registry and `TRACEABILITY.md` hold the current statuses; the table below is the original baseline. **Revision 2 (BA round 6):** password sign-in, self-registration and profile approval replaced Google-only sign-in; S1-F02 now has 14 stories and 103 ACs, and US-S1-F03-001 is superseded.

| Story | Title | Persona | ACs (draft / blocked / deferred) |
| --- | --- | --- | --- |
| US-S1-F02-001 | Initial System Administrator bootstrap | Technical Operator | 3 / 1 / 0 |
| US-S1-F02-002 | Sign in with Google to a pre-provisioned account | Student / Staff | 9 / 1 / 0 |
| US-S1-F02-003 | Session lifetime, refresh and logout | Student / Staff | 8 / 0 / 0 |
| US-S1-F02-004 | Controlled staff seed for development and demo | Developer | 1 / 0 / 0 |
| US-S1-F02-005 | Operation-level and resource-level authorization | Any signed-in user | 5 / 0 / 0 |
| US-S1-F02-006 | Account classification and role invariants | System Administrator | 3 / 0 / 0 |
| US-S1-F02-007 | Identity processes deferred to Sprint 2 | System Administrator | 0 / 0 / 4 |

| AC | Kind | Status | Basis | BR IDs |
| --- | --- | --- | --- | --- |
| AC-S1-F02-001-01 | positive | draft | BR | BR-AUTH-83, BR-AUTH-85, BR-AUTH-86 |
| AC-S1-F02-001-02 | negative | draft | BR | BR-AUTH-85, BR-AUTH-86 |
| AC-S1-F02-001-03 | concurrency | draft | BR | BR-AUTH-85 |
| AC-S1-F02-001-04 | security | blocked | BR | BR-AUTH-84 |
| AC-S1-F02-002-01 | positive | draft | BR | BR-AUTH-01, BR-AUTH-03, BR-AUTH-46, BR-AUTH-73 |
| AC-S1-F02-002-02 | negative | draft | BR | BR-AUTH-02, BR-AUTH-87, BR-AUTH-88, BR-AUTH-89 |
| AC-S1-F02-002-03 | negative | draft | BR | BR-AUTH-03, BR-AUTH-27 |
| AC-S1-F02-002-04 | security | draft | BR | BR-AUTH-06, BR-AUTH-76 |
| AC-S1-F02-002-05 | positive | blocked | DECISION | BR-AUTH-05 |
| AC-S1-F02-002-06 | negative | draft | BR | BR-AUTH-05, BR-AUTH-72 |
| AC-S1-F02-002-07 | negative | draft | DECISION | — |
| AC-S1-F02-002-08 | concurrency | draft | BR | BR-AUTH-26, BR-AUTH-27 |
| AC-S1-F02-002-09 | negative | draft | BR | BR-AUTH-80, BR-AUTH-81, BR-AUTH-82 |
| AC-S1-F02-002-10 | security | draft | BR | BR-AUTH-78, BR-AUTH-79 |
| AC-S1-F02-003-01 | boundary | draft | BR | BR-AUTH-16, BR-AUTH-18, BR-AUTH-19, BR-AUTH-20, BR-AUTH-75 |
| AC-S1-F02-003-02 | negative | draft | BR | BR-AUTH-17 |
| AC-S1-F02-003-03 | positive | draft | BR | BR-AUTH-21, BR-AUTH-22, BR-AUTH-24 |
| AC-S1-F02-003-04 | positive | draft | BR | BR-AUTH-12, BR-AUTH-13, BR-AUTH-14, BR-AUTH-15, BR-AUTH-23 |
| AC-S1-F02-003-05 | security | draft | DECISION | — |
| AC-S1-F02-003-06 | concurrency | draft | BR | BR-AUTH-14, BR-AUTH-26 |
| AC-S1-F02-003-07 | security | draft | DECISION | — |
| AC-S1-F02-003-08 | security | draft | DECISION | — |
| AC-S1-F02-004-01 | positive | draft | DECISION | — |
| AC-S1-F02-005-01 | security | draft | BR | BR-AUTH-04 |
| AC-S1-F02-005-02 | security | draft | BR | BR-AUTH-04 |
| AC-S1-F02-005-03 | security | draft | DECISION | — |
| AC-S1-F02-005-04 | security | draft | DECISION | — |
| AC-S1-F02-005-05 | positive | draft | BR | BR-AUTH-49, BR-AUTH-54 |
| AC-S1-F02-006-01 | negative | draft | BR | BR-AUTH-53, BR-AUTH-55, BR-AUTH-60, BR-AUTH-61 |
| AC-S1-F02-006-02 | negative | draft | BR | BR-AUTH-51 |
| AC-S1-F02-006-03 | negative | draft | BR | BR-AUTH-58, BR-AUTH-59 |
| AC-S1-F02-007-01 | deferred | deferred | BR | BR-AUTH-41, BR-AUTH-42, BR-AUTH-43, BR-AUTH-44, BR-AUTH-45, BR-AUTH-47 |
| AC-S1-F02-007-02 | deferred | deferred | BR | BR-AUTH-30, BR-AUTH-31, BR-AUTH-32, BR-AUTH-33, BR-AUTH-34 … (+5) |
| AC-S1-F02-007-03 | deferred | deferred | BR | BR-AUTH-95, BR-AUTH-97, BR-AUTH-98, BR-AUTH-99, BR-AUTH-100 … (+37) |
| AC-S1-F02-007-04 | deferred | deferred | BR | BR-AUTH-156, BR-AUTH-157, BR-AUTH-160, BR-AUTH-161 |

### S1-F03: Student accounts and profiles (WBS 1.07)

> **Superseded on 2026-11-21.** S1-F03 is now specified in [specs/003-student-accounts/spec.md](../../specs/003-student-accounts/spec.md), which owns its US and AC wording (7 stories, 43 ACs). The registry and `TRACEABILITY.md` hold the current statuses; the table below is the original baseline.

| Story | Title | Persona | ACs (draft / blocked / deferred) |
| --- | --- | --- | --- |
| US-S1-F03-001 | Provision a student account manually | System Administrator | 5 / 2 / 0 |
| US-S1-F03-002 | View and edit a student profile | Student / System Administrator | 2 / 2 / 0 |
| US-S1-F03-003 | Search students | Staff | 4 / 0 / 0 |
| US-S1-F03-004 | Archive (deactivate) and reactivate a student account | System Administrator | 6 / 0 / 0 |

| AC | Kind | Status | Basis | BR IDs |
| --- | --- | --- | --- | --- |
| AC-S1-F03-001-01 | positive | draft | BR | BR-AUTH-90, BR-AUTH-91, BR-AUTH-93, BR-AUTH-96, BR-AUTH-138, BR-AUTH-140 |
| AC-S1-F03-001-02 | negative | draft | BR | BR-AUTH-138, BR-AUTH-139, BR-AUTH-141 |
| AC-S1-F03-001-03 | negative | draft | BR | BR-AUTH-142 |
| AC-S1-F03-001-04 | negative | draft | BR | BR-AUTH-143, BR-AUTH-144, BR-AUTH-145, BR-AUTH-146 |
| AC-S1-F03-001-05 | security | draft | BR | BR-AUTH-90 |
| AC-S1-F03-001-06 | boundary | blocked | DECISION | — |
| AC-S1-F03-001-07 | security | blocked | BR | BR-AUTH-92, BR-AUTH-94 |
| AC-S1-F03-002-01 | security | draft | BR | BR-AUTH-04 |
| AC-S1-F03-002-02 | negative | blocked | DECISION | — |
| AC-S1-F03-002-03 | positive | blocked | DECISION | — |
| AC-S1-F03-002-04 | negative | draft | BR | BR-AUTH-154, BR-AUTH-155, BR-AUTH-158, BR-AUTH-159 |
| AC-S1-F03-003-01 | positive | draft | DECISION | BR-AUTH-71 |
| AC-S1-F03-003-02 | security | draft | DECISION | — |
| AC-S1-F03-003-03 | security | draft | DECISION | — |
| AC-S1-F03-003-04 | positive | draft | DECISION | — |
| AC-S1-F03-004-01 | positive | draft | BR | BR-AUTH-25, BR-AUTH-26, BR-AUTH-27, BR-AUTH-28, BR-AUTH-29 … (+2) |
| AC-S1-F03-004-02 | negative | draft | BR | BR-AUTH-25 |
| AC-S1-F03-004-03 | positive | draft | BR | BR-AUTH-36, BR-AUTH-37, BR-AUTH-38, BR-AUTH-39, BR-AUTH-40 |
| AC-S1-F03-004-04 | security | draft | BR | BR-AUTH-25, BR-AUTH-36 |
| AC-S1-F03-004-05 | concurrency | draft | BR | BR-AUTH-63, BR-AUTH-64, BR-AUTH-67 |
| AC-S1-F03-004-06 | negative | draft | BR | BR-AUTH-68 |

### S1-F04: Buildings, room types and rooms (WBS 1.08, 1.04)

| Story | Title | Persona | ACs (draft / blocked / deferred) |
| --- | --- | --- | --- |
| US-S1-F04-001 | Manage buildings | Housing Manager | 6 / 0 / 0 |
| US-S1-F04-002 | Create a room type | Housing Manager | 4 / 0 / 0 |
| US-S1-F04-003 | Edit room-type information | Housing Manager | 2 / 0 / 0 |
| US-S1-F04-004 | Revise room-type capacity | Housing Manager | 4 / 0 / 0 |
| US-S1-F04-005 | Deactivate or reactivate a room type | Housing Manager | 5 / 0 / 0 |
| US-S1-F04-006 | Create a room | Housing Manager | 5 / 1 / 0 |
| US-S1-F04-007 | Update room information | Housing Manager | 3 / 0 / 0 |
| US-S1-F04-008 | Change room status | Housing Manager | 6 / 1 / 0 |
| US-S1-F04-009 | Housing processes deferred to Sprint 2 | Housing Manager / Accommodation Staff | 0 / 0 / 3 |

| AC | Kind | Status | Basis | BR IDs |
| --- | --- | --- | --- | --- |
| AC-S1-F04-001-01 | positive | draft | DECISION | — |
| AC-S1-F04-001-02 | boundary | draft | DECISION | — |
| AC-S1-F04-001-03 | positive | draft | DECISION | — |
| AC-S1-F04-001-04 | positive | draft | DECISION | — |
| AC-S1-F04-001-05 | security | draft | DECISION | — |
| AC-S1-F04-001-06 | concurrency | draft | DECISION | — |
| AC-S1-F04-002-01 | positive | draft | BR | BR-RT-02, BR-RT-05, BR-RT-07, BR-RT-10, BR-RT-11 … (+3) |
| AC-S1-F04-002-02 | negative | draft | BR | BR-RT-25 |
| AC-S1-F04-002-03 | boundary | draft | BR | BR-RT-02, BR-RT-11, BR-RT-26 |
| AC-S1-F04-002-04 | security | draft | DECISION | — |
| AC-S1-F04-003-01 | positive | draft | BR | BR-RT-10, BR-RT-25, BR-RT-28, BR-RT-31 |
| AC-S1-F04-003-02 | negative | draft | BR | BR-RT-28 |
| AC-S1-F04-004-01 | positive | draft | BR | BR-RT-18, BR-RT-19, BR-RT-29, BR-RT-30 |
| AC-S1-F04-004-02 | negative | draft | BR | BR-RT-18 |
| AC-S1-F04-004-03 | boundary | draft | BR | BR-RT-18 |
| AC-S1-F04-004-04 | concurrency | draft | BR | BR-RT-18, BR-RT-19 |
| AC-S1-F04-005-01 | positive | draft | BR | BR-RT-21, BR-RT-22, BR-RT-34 |
| AC-S1-F04-005-02 | negative | draft | BR | BR-RT-23, BR-RT-10 |
| AC-S1-F04-005-03 | positive | draft | BR | BR-RT-21 |
| AC-S1-F04-005-04 | boundary | draft | BR | BR-RT-21 |
| AC-S1-F04-005-05 | negative | draft | BR | BR-RT-27 |
| AC-S1-F04-006-01 | positive | draft | BR | BR-RM-02, BR-RM-03, BR-RM-38, BR-RM-39, BR-RT-19 |
| AC-S1-F04-006-02 | negative | draft | BR | BR-RM-03 |
| AC-S1-F04-006-03 | negative | blocked | DECISION | BR-RM-03 |
| AC-S1-F04-006-04 | negative | draft | BR | BR-RM-39, BR-RM-47, BR-RT-09, BR-RT-11 |
| AC-S1-F04-006-05 | negative | draft | BR | BR-RM-52, BR-RT-34 |
| AC-S1-F04-006-06 | negative | draft | DECISION | BR-RM-02 |
| AC-S1-F04-007-01 | positive | draft | BR | BR-RM-03, BR-RM-38 |
| AC-S1-F04-007-02 | negative | draft | BR | BR-RM-35 |
| AC-S1-F04-007-03 | negative | draft | BR | BR-RM-39, BR-RM-42 |
| AC-S1-F04-008-01 | positive | draft | BR | BR-RM-08, BR-RM-09, BR-RM-38 |
| AC-S1-F04-008-02 | negative | draft | BR | BR-RM-06, BR-RM-49 |
| AC-S1-F04-008-03 | negative | draft | BR | BR-RM-50, BR-RM-51 |
| AC-S1-F04-008-04 | positive | blocked | BR | BR-RM-38 |
| AC-S1-F04-008-05 | boundary | draft | BR | BR-RM-38 |
| AC-S1-F04-008-06 | security | draft | BR | BR-RM-23 |
| AC-S1-F04-008-07 | negative | draft | BR | BR-RM-13, BR-RM-15 |
| AC-S1-F04-009-01 | deferred | deferred | BR | BR-RT-01, BR-RT-03, BR-RT-04, BR-RT-06, BR-RT-14 … (+7) |
| AC-S1-F04-009-02 | deferred | deferred | BR | BR-RM-42, BR-RM-43, BR-RM-44, BR-RM-45, BR-RM-46 … (+5) |
| AC-S1-F04-009-03 | deferred | deferred | BR | BR-RM-01, BR-RM-05, BR-RM-40, BR-RM-52 |

### S1-F05: Occupancy dashboard and read access (WBS 1.08, 1.03)

| Story | Title | Persona | ACs (draft / blocked / deferred) |
| --- | --- | --- | --- |
| US-S1-F05-001 | Occupancy dashboard | Housing Manager / Accommodation Staff | 3 / 0 / 0 |
| US-S1-F05-002 | Read access to buildings, rooms and room types | Staff | 3 / 0 / 1 |

| AC | Kind | Status | Basis | BR IDs |
| --- | --- | --- | --- | --- |
| AC-S1-F05-001-01 | positive | draft | DECISION | BR-RM-40, BR-RM-56 |
| AC-S1-F05-001-02 | boundary | draft | DECISION | BR-RM-40 |
| AC-S1-F05-001-03 | security | draft | DECISION | — |
| AC-S1-F05-002-01 | security | draft | DECISION | — |
| AC-S1-F05-002-02 | security | draft | DECISION | — |
| AC-S1-F05-002-03 | security | draft | DECISION | — |
| AC-S1-F05-002-04 | deferred | deferred | DECISION | — |

## 5 Blocked ACs

| AC | Blocked by | Unblocked when |
| --- | --- | --- |
| AC-S1-F02-001-04 | FND-35 | The BA amends or excepts BR-AUTH-42/84/92 against first-sign-in binding (Q-02, BQ-01) |
| AC-S1-F02-002-05 | FND-35 | The BA amends or excepts BR-AUTH-42/84/92 against first-sign-in binding (Q-02, BQ-01) |
| AC-S1-F03-001-06 | ERD1-A-4, FND-34 | The BA or team confirms the enumeration values (ERD v1 A-4); Team review of the ERD v1 assumptions (condition C2) |
| AC-S1-F03-001-07 | FND-35 | The BA amends or excepts BR-AUTH-42/84/92 against first-sign-in binding (Q-02, BQ-01) |
| AC-S1-F03-002-02 | SRC-MISSING-BR-AUTH-147-174 | The BA supplies the texts of BR-AUTH-147–149, 151–153 and 162–174 |
| AC-S1-F03-002-03 | SRC-MISSING-BR-AUTH-147-174 | The BA supplies the texts of BR-AUTH-147–149, 151–153 and 162–174 |
| AC-S1-F04-006-03 | ERD1-A-2, FND-34 | The BA or team confirms case-insensitive room numbers (ERD v1 A-2); Team review of the ERD v1 assumptions (condition C2) |
| AC-S1-F04-008-04 | OQ-1 | The BA answers OQ-1 (may a room in an Inactive building leave Inactive?) |

## 6 Deferred ACs (out of Sprint 1, still traced)

| AC | BR count | Reason |
| --- | --- | --- |
| AC-S1-F02-007-01 | 6 | Moved to Sprint 2 (WBS 2.03); Sprint 1 seeds staff accounts in development only (Q-05, BQ-10). |
| AC-S1-F02-007-02 | 10 | Role management (PR-AUTH-06) is Sprint 2 (WBS 2.03; 01-ba-decisions §7). |
| AC-S1-F02-007-03 | 42 | Bulk import is Sprint 2 (WBS 2.03); file schema GAP-AUTH-05 is open. |
| AC-S1-F02-007-04 | 4 | Detection happens at Sprint 2 check-in (BQ-15); the procedure is approved (BQ-16) but scheduled with check-in. |
| AC-S1-F04-009-01 | 12 | Moved to Sprint 2 with payment obligations (Q-11). |
| AC-S1-F04-009-02 | 10 | Moved to Sprint 2 with payment obligations (Q-11). |
| AC-S1-F04-009-03 | 4 | Allocation, check-in and checkout are Sprint 2 (Q-15, BQ-11). |
| AC-S1-F05-002-04 | 0 | Students have no assignments until allocation in Sprint 2 (Q-15). |

## 7 Under-specified stories (draft, but known gaps)

| Story | Gap | Reference |
| --- | --- | --- |
| US-S1-F02-002 sign-in | No feature-level sequence yet (deny branches, first-sign-in confirmation, session creation, `state`, nonce, PKCE) | FND-25 (audit condition C4) |
| US-S1-F02-003 sessions | Refresh single-flight and the `X-Background-Request` contract must be agreed with the frontend | ERD v1 §11.1; DEC Q-16 |
| US-S1-F03-002 profile | Field-edit rules depend on missing BR texts | §0 |
| US-S1-F05-001 and US-S1-F05-002 read access | Read-permission table is a delegated proposal (DEC §4.2), not explicitly confirmed by the BA | DEC Q-13 |
| US-S1-F04-008 room status | Room in an Inactive building leaving Inactive is undecided | OQ-1 |
| US-S1-F04-001 buildings | Attribute set, deactivation and delete rules come from BA chat answers whose originals are untracked | DEC Q-08, BQ-06, BQ-12 |

## 8 Non-BR evidence exceptions

These ACs use `basis: TECHNICAL` or `basis: DECISION` with an explicit source and no invented BR. A DECISION source is `docs/reviews/sprint1/01-ba-decisions.md` (BA answers), `docs/ba/access-control-matrix.md` (owner-approved) or `docs/design/erd-v1.md` (draft design).

| Basis | ACs |
| --- | --- |
| TECHNICAL | AC-S1-F01-001-01, AC-S1-F01-001-02, AC-S1-F01-001-03, AC-S1-F01-002-01, AC-S1-F01-002-02, AC-S1-F01-003-01, AC-S1-F01-003-02, AC-S1-F01-003-03, AC-S1-F01-003-04, AC-S1-F01-003-05 |
| DECISION | AC-S1-F01-004-01, AC-S1-F01-004-02, AC-S1-F01-005-03, AC-S1-F01-006-01, AC-S1-F02-002-05, AC-S1-F02-002-07, AC-S1-F02-003-05, AC-S1-F02-003-07, AC-S1-F02-003-08, AC-S1-F02-004-01, AC-S1-F02-005-03, AC-S1-F02-005-04, AC-S1-F03-001-06, AC-S1-F03-002-02, AC-S1-F03-002-03, AC-S1-F03-003-01, AC-S1-F03-003-02, AC-S1-F03-003-03, AC-S1-F03-003-04, AC-S1-F04-001-01, AC-S1-F04-001-02, AC-S1-F04-001-03, AC-S1-F04-001-04, AC-S1-F04-001-05, AC-S1-F04-001-06, AC-S1-F04-002-04, AC-S1-F04-006-03, AC-S1-F04-006-06, AC-S1-F05-001-01, AC-S1-F05-001-02, AC-S1-F05-001-03, AC-S1-F05-002-01, AC-S1-F05-002-02, AC-S1-F05-002-03, AC-S1-F05-002-04 |

## 9 Business-rule coverage

| Category | BR IDs |
| --- | --- |
| Confirmed, mapped to ACs | BR-RM-01, BR-RM-13, BR-RM-39, BR-RM-40, BR-RM-42, BR-RM-43, BR-RM-45, BR-RM-47, BR-RM-52, BR-RM-54, BR-RM-55, BR-RT-03, BR-RT-09, BR-RT-14, BR-RT-15, BR-RT-16, BR-RT-17, BR-RT-18, BR-RT-19, BR-RT-27, BR-RT-30, BR-RT-32 |
| Linked to at least one draft AC (Sprint 1) | BR-AUTH-01, BR-AUTH-02, BR-AUTH-03, BR-AUTH-04, BR-AUTH-05, BR-AUTH-06, BR-AUTH-12, BR-AUTH-13, BR-AUTH-14, BR-AUTH-15, BR-AUTH-16, BR-AUTH-17, BR-AUTH-18, BR-AUTH-19, BR-AUTH-20, BR-AUTH-21, BR-AUTH-22, BR-AUTH-23, BR-AUTH-24, BR-AUTH-25, BR-AUTH-26, BR-AUTH-27, BR-AUTH-28, BR-AUTH-29, BR-AUTH-36, BR-AUTH-37, BR-AUTH-38, BR-AUTH-39, BR-AUTH-40, BR-AUTH-46, BR-AUTH-47, BR-AUTH-49, BR-AUTH-51, BR-AUTH-53, BR-AUTH-54, BR-AUTH-55, BR-AUTH-58, BR-AUTH-59, BR-AUTH-60, BR-AUTH-61, BR-AUTH-63, BR-AUTH-64, BR-AUTH-67, BR-AUTH-68, BR-AUTH-69, BR-AUTH-70, BR-AUTH-71, BR-AUTH-72, BR-AUTH-73, BR-AUTH-75, BR-AUTH-76, BR-AUTH-78, BR-AUTH-79, BR-AUTH-80, BR-AUTH-81, BR-AUTH-82, BR-AUTH-83, BR-AUTH-85, BR-AUTH-86, BR-AUTH-87, BR-AUTH-88, BR-AUTH-89, BR-AUTH-90, BR-AUTH-91, BR-AUTH-93, BR-AUTH-96, BR-AUTH-138, BR-AUTH-139, BR-AUTH-140, BR-AUTH-141, BR-AUTH-142, BR-AUTH-143, BR-AUTH-144, BR-AUTH-145, BR-AUTH-146, BR-AUTH-154, BR-AUTH-155, BR-AUTH-158, BR-AUTH-159, BR-RM-02, BR-RM-03, BR-RM-06, BR-RM-08, BR-RM-09, BR-RM-13, BR-RM-15, BR-RM-23, BR-RM-35, BR-RM-38, BR-RM-39, BR-RM-40, BR-RM-42, BR-RM-47, BR-RM-49, BR-RM-50, BR-RM-51, BR-RM-52, BR-RM-56, BR-RT-02, BR-RT-05, BR-RT-07, BR-RT-09, BR-RT-10, BR-RT-11, BR-RT-18, BR-RT-19, BR-RT-21, BR-RT-22, BR-RT-23, BR-RT-25, BR-RT-26, BR-RT-27, BR-RT-28, BR-RT-29, BR-RT-30, BR-RT-31, BR-RT-34 |
| Deferred only (Sprint 2) | BR-AUTH-30, BR-AUTH-31, BR-AUTH-32, BR-AUTH-33, BR-AUTH-34, BR-AUTH-35, BR-AUTH-41, BR-AUTH-42, BR-AUTH-43, BR-AUTH-44, BR-AUTH-45, BR-AUTH-48, BR-AUTH-56, BR-AUTH-65, BR-AUTH-66, BR-AUTH-95, BR-AUTH-97, BR-AUTH-98, BR-AUTH-99, BR-AUTH-100, BR-AUTH-101, BR-AUTH-102, BR-AUTH-103, BR-AUTH-104, BR-AUTH-105, BR-AUTH-106, BR-AUTH-107, BR-AUTH-108, BR-AUTH-109, BR-AUTH-110, BR-AUTH-111, BR-AUTH-112, BR-AUTH-113, BR-AUTH-114, BR-AUTH-115, BR-AUTH-116, BR-AUTH-117, BR-AUTH-118, BR-AUTH-119, BR-AUTH-120, BR-AUTH-121, BR-AUTH-122, BR-AUTH-123, BR-AUTH-124, BR-AUTH-125, BR-AUTH-126, BR-AUTH-127, BR-AUTH-128, BR-AUTH-129, BR-AUTH-130, BR-AUTH-131, BR-AUTH-132, BR-AUTH-133, BR-AUTH-134, BR-AUTH-135, BR-AUTH-136, BR-AUTH-137, BR-AUTH-156, BR-AUTH-157, BR-AUTH-160, BR-AUTH-161, BR-RM-01, BR-RM-05, BR-RM-43, BR-RM-44, BR-RM-45, BR-RM-46, BR-RM-53, BR-RM-54, BR-RM-55, BR-RT-01, BR-RT-03, BR-RT-04, BR-RT-06, BR-RT-14, BR-RT-15, BR-RT-16, BR-RT-17, BR-RT-20, BR-RT-24, BR-RT-32, BR-RT-33 |
| Blocked only | BR-AUTH-84, BR-AUTH-92, BR-AUTH-94 |
| Explicit scope exclusions (`scope_exclusions`) | BR-AUTH-62, BR-AUTH-74, BR-AUTH-77 |
| Retired, not reusable | BR-AUTH-07, BR-AUTH-11, BR-AUTH-50, BR-AUTH-52, BR-AUTH-57, BR-AUTH-150, BR-RM-04, BR-RM-07, BR-RM-16, BR-RM-17, BR-RM-18, BR-RM-19, BR-RM-20, BR-RM-21, BR-RM-36, BR-RM-37, BR-RM-41, BR-RT-08, BR-RT-12, BR-RT-13 |

**No confirmed BR is orphaned:** `validate --strict` reports no orphan-BR errors.

Reasons for the scope exclusions:

- **BR-AUTH-62:** Exceptional classification conflicts are handled outside normal DMS workflows by definition; no in-application behavior to accept.
- **BR-AUTH-74:** Negative policy (DMS does not auto-deactivate when the SSO account is disabled); no feature to build. Revisit if SSO status sync is ever proposed.
- **BR-AUTH-77:** Negative policy (periodic SSO status sync not required); no feature to build.

## 10 Cross-feature dependencies

| Feature | Depends on | Why |
| --- | --- | --- |
| S1-F02, S1-F03, S1-F04, S1-F05 | S1-F01 | HTTP conventions, audit, soft-delete filter, business calendar and module rules |
| S1-F03, S1-F04, S1-F05 | S1-F02 | Sign-in, session and authorization; meanwhile features can be tested with test-time principals |
| S1-F04 room creation | S1-F04 buildings and room types | Room creation needs an Active building and an Active type |
| S1-F05 dashboard | S1-F04, plus `room_assignment` from ERD v1 | Reserved counts read the assignment table, which stays empty until Sprint 2 |
| S1-F03 search for Finance and Maintenance | S1-F02 authorization | Reduced projection per role (BQ-04) |

## 11 Design findings affecting ACs

| Finding (01-diagram-audit) | ACs |
| --- | --- |
| FND-25 | AC-S1-F02-002-01, AC-S1-F02-002-05 |
| FND-27 | AC-S1-F01-006-01, AC-S1-F04-002-01, AC-S1-F04-006-01 |
| FND-28 | AC-S1-F04-004-04 |
| FND-29 | AC-S1-F04-001-06, AC-S1-F04-008-04 |
| FND-30 | AC-S1-F04-008-02 |
| FND-31 | AC-S1-F02-001-03, AC-S1-F03-004-05 |
| FND-32 | AC-S1-F01-005-03 |
| FND-34 | AC-S1-F03-001-06, AC-S1-F04-006-03 |
| FND-35 | AC-S1-F02-001-04, AC-S1-F02-002-05, AC-S1-F03-001-07 |
| FND-37 | AC-S1-F02-002-08 |
| FND-38 | AC-S1-F02-003-05, AC-S1-F02-003-06 |
| FND-39 | AC-S1-F01-005-02, AC-S1-F04-005-02 |
| FND-40 | AC-S1-F04-001-02, AC-S1-F04-006-06 |
| FND-42 | AC-S1-F03-002-04, AC-S1-F04-003-02, AC-S1-F04-007-02 |

Open audit conditions C2–C6 and open questions OQ-1 to OQ-3 apply to the whole baseline. The design gate is **ACCEPT WITH CONDITIONS, not approved.**

## 12 Approval requests

| # | Request | To |
| --- | --- | --- |
| 1 | Review and sign off this candidate baseline (stories, ACs, BR status rules, scope exclusions), then record a verifiable `approval_ref` (PR or decision ID) per approved AC | BA / PO |
| 2 | Commit the BA answer files (`ask.md`, `ask2.md`, and the later chat answers) under `backend/docs/`, so DECISION evidence points at the original answers rather than the derived 01-ba-decisions.md. The Sprint CSV is already committed. | Owner / BA |
| 3 | TRC-LAYOUT is **decided** (option B, §1). Review the `trace.py` `--source-prefix` change, because `trace.py` is the gate tool. | Architect |
| 4 | Resolve the blockers in §5: BR-AUTH-42/84/92 wording (FND-35), the missing BR-AUTH-147–174 texts, ERD v1 assumptions A-2 and A-4, and OQ-1 | BA |
| 5 | After items 1–4, have a human review the exact source set and **then** run `trace.py lock --review-id <that PR or decision>`. **No source lock was created here**, because no reviewed baseline exists. | PO / BA / Architect |

## 13 Validation results (this commit)

All commands were run from the repository root on Windows with Python 3.13, with layout option B.

```text
$ python -m unittest discover -s tools/traceability/traceability/tests -p "test_*.py"
Ran 17 tests ... OK

$ python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/
TRACE VALIDATION PASSED (structural links only; semantic review still required)

$ python tools/traceability/traceability/trace.py validate --strict --source-prefix backend/docs/
TRACE VALIDATION FAILED  (148 errors: 147 'file missing: specs/<feature>/spec.md' + 1 'Missing source lock')

$ python tools/traceability/traceability/trace.py matrix --source-prefix backend/docs/ --out docs/traceability
Derived matrix written: …/docs/traceability/TRACEABILITY.md   (then `--check`: Matrix matches registry)
```

**Limitations:**

- Strict failures are expected at this stage: no `spec.md` exists yet, and a source lock needs a human-reviewed baseline.
- A passing structural check proves only that IDs, links and literal locators are consistent. It does **not** prove that the BA requirements are complete, or that any AC is correct.
- `UNVERIFIED_VISUAL` does not appear, because no image source is cited.

## 14 Handoff checklist

1. **01-constitution.** Ratify `.specify/memory/constitution.md`, which is still the template. Include: source-authority order; no invented BR or approval; trace rules (registry canonical, `TRACE:` markers, method-level `@Tag`); the ERD v1 §11 concurrency protocol; no hard deletes; `/api`; 400 for invalid input; UTC clock with a business calendar.
2. **Evidence.** Commit the BA answer files (§12 item 2) before the first `/speckit.specify`. The Sprint CSV is already committed, and TRC-LAYOUT is decided (option B). CI must always pass `--source-prefix backend/docs/`.
3. **`/speckit.specify` per feature (S1-F01 to S1-F05).**
   - Copy the US and AC IDs and Given/When/Then text from `registry.json` into `spec.md` without renumbering.
   - List the BR IDs and source paths, and keep BR wording in the BA files.
   - Leave blocked and deferred ACs visibly blocked or deferred.
   - Update `spec_path` and re-run `validate` and `matrix`.
4. **Approval.** Move an AC to `ready` only with a verifiable `approval_ref` from the BA or PO. Then run `trace.py lock --review-id` on the reviewed source set.
5. **10A tests.**
   - For each `ready` AC, write a failing JUnit test first: method-level `@Tag("AC-…")` plus `@Tag("BR-…")`, and a `TC-S1-Fnn-nnn-nn` entry in `test_links`.
   - Include the negative, security, concurrency and boundary cases listed (for example the ERD v1 §11 race tests).
   - Run a clean `./mvnw verify`, then `trace.py evidence --strict`. A skipped or not-run test never counts as passed.

