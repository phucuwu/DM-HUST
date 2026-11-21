# Implementation Plan: S1-F03 Student profile viewing, corrections, search, archive and profile processes

**Branch**: `docs/s1-f03-profile-processes` | **Date**: 2026-11-21 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/003-student-accounts/spec.md`: 51 ACs `ready`, 1 `deferred`, 10 `superseded`.

**Status: plan only.** Implementation waits for:

- the approvals in §Approvals;
- S1-F02's code, which S1-F03 builds on.

## Summary

S1-F03 adds the student-profile operations that sit on top of S1-F02's accounts and profiles:

- reads by role, with a field-level matrix, permission checked before lookup, and a single 404;
- administrator corrections;
- search;
- archive and reactivation;
- student correction requests;
- the student's own change history;
- the student home, with an honest room state and a notice of administrator changes.

**Technical approach** ([research.md](research.md)):

- **Module placement.** Profile logic lives in `modules.student`. Account changes (email correction, reactivation, and S1-F02's deactivation) are reached through `identity.api` (R1, R4, R5).
- **Field visibility.** A pure `ProfileVisibility` policy drives every response (R3).
- **Search.** It reads account email and status through a read-only `account_directory` view published by identity (R2, needs approval).
- **History and notice.** History reads the existing audit trail, with `actorRole` stored at write time (R7). The notice uses one new column (R8).
- **Correction requests.** A new table with a partial unique index; a decision applies the correction in the same transaction (R9).

## Technical Context

**Language/Version**: Java 21 (Constitution IV)

**Primary Dependencies**:

- Spring Boot 3.5 (Web, Security, Data JPA, Validation), Liquibase, springdoc. All are already in the S1-F01 build.
- No new dependency.

**Storage**:

- PostgreSQL, using the existing `student`, `user_account` and `audit_event` tables.
- ERD v1 revision 4 (proposal) adds:
  - `profile_correction_request`;
  - `student.history_last_viewed_at`;
  - the `account_directory` view.
- See [data-model.md](data-model.md).

**Testing**: JUnit 5; MockMvc with Spring Security test support; Testcontainers PostgreSQL; latch-based concurrency tests (50 runs); ArchUnit (R12).

**Target Platform**: Linux container or developer machine; localhost in Sprint 1 (BQ-14).

**Project Type**: Web service, the `student` module of the backend modular monolith.

**Performance Goals**:

- profile read and correction: under 200 ms p95;
- search: under 500 ms p95 on 20,000 students without trigram indexes.

These are planning targets on developer hardware, not BA requirements.

**Constraints**:

- role check before any lookup;
- hidden fields absent, not null;
- no deletes;
- READ COMMITTED with the extended lock order (data-model.md);
- no profile SQL outside the whitelisted relations (R2).

**Scale/Scope**: 10 stories (51 ready ACs); 11 routes (7 agreed under SD-07, 4 new); 1 new table, 1 new column, 1 view.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

Constitution **2.0.1** (approved; formal PR merge pending).

| Gate | Result | Evidence or blocker |
| --- | --- | --- |
| G1 Source inventory | **PASS** | Auth v0.4 (review ref 211126, `06-approval-record.md` Q4a); decisions through §2.11 |
| G2 Design gate | **PASS for planning; BLOCKED for the new structures** | `04-design-gate.md` S1-F03 OPEN WITH CONDITIONS: ERD revision for the new data must pass G6 |
| G3 Registry validates | **PASS** | `trace.py --source-prefix backend/docs/ validate` on `83b27ed` |
| G4 ACs `ready` | **PASS** for the 51 in-scope ACs | `07-approval-record.md` D-1f, `09-approval-record.md` D-6 |
| G5 Plan, checklist, tasks, analyze | **PARTIAL** | This plan and the checklist; `tasks.md` and `/speckit.analyze` next |
| G6 Schema re-check | **BLOCKED** | ERD v1 revision 4 drafted and checked here (below); human approval needed |
| G7–G9 | **NOT TESTED** | No code; S1-F02 not implemented |

**G6 re-check of revision 4 (AI, for human confirmation):**

- `profile_correction_request` matches DEC §4.11 P-1: one open request per student; all-or-nothing decisions (D-6b); only System Administrators decide (D-6c).
- The `history_last_viewed_at` column implements P-3 (D-6e).
- The audit shape implements P-2: role only, no staff identity (D-6d covers access in every state).
- The `account_directory` view exposes no credential data.
- No change to `student` keys or uniqueness; no hard delete.
- No mismatch found with Auth v0.4 §10.5 or ERD1 §7 and §11.

| Principle | Check | Result |
| --- | --- | --- |
| I Provenance | Every choice is labelled; no BR is invented; new behavior is cited to DEC §4.11 and the approval records | PASS |
| II Diagram skepticism | Spec ERD challenge done; ERD1 revision 4 kept as a proposal | PASS |
| III Security | Permission before lookup, existence hiding, field minimization, no staff identity in history, CSRF on unsafe routes, audit without secrets | PASS |
| IV Modular monolith | `student` → `identity.api` and `platform` only; SPIs `CurrentRoomProvider` and `StudentAccessGate`. **Exception:** SQL read of the identity-published `account_directory` view (R2). | **JUSTIFIED DEVIATION** (Complexity Tracking) |
| V Data integrity | Constraints in the database (partial unique indexes, CHECKs); lock order; 50-run race tests | PASS (design) |
| VI HTTP | `/api`, shared envelope, codes as agreed; 4 new routes and 2 new codes need SD-07-style approval | PASS once approved |
| VII Quality | Test layers planned; Testcontainers; no skipped tests | PASS (plan) |
| VIII Scope | Notifications deferred (AC-S1-F03-010-04); no room details (S1-F05); no import | PASS |
| IX Traceability | Contract operations carry `x-ac`; method-level tags planned; `TRACE:` markers in use cases | PASS |

**Gate decision:** planning complete. Implementation of the routes agreed under SD-07 that need no new structure (reads, search, corrections, archive and reactivation, the home without the notice) may start once S1-F02's code exists and R2 is approved. Correction requests, history and the notice wait for §Approvals 1–3.

**Post-design re-check:** no new violation. The contract exposes no `actor_account_id`, no reviewer identity and no credential, and hidden fields are absent from the schemas.

## Approvals requested

| # | Item | Who |
| --- | --- | --- |
| 1 | ERD v1 revision 4: `profile_correction_request`, `student.history_last_viewed_at`, the profile audit-event shape (G6) | PO |
| 2 | The `account_directory` view as a documented exception to "only through the Java `api`" (R2) | PO / architect |
| 3 | The 4 new routes, the `adminChangeNotice` field and 2 new error codes (R11) | PO and frontend lead |
| 4 | Field names in `contracts/student-api.yaml` for the SD-07 routes | Frontend lead |
| 5 | S1-F02 dependencies, as described below | PO (it changes S1-F02's tasks) |

**S1-F02 dependencies (item 5):**

- Profile audit events must use the R7 shape (target `STUDENT_PROFILE`, field-level values, `actorRole`).
- `ListPendingProfiles` must hide Inactive accounts (D-1d).
- `identity.api` gains `AccountLifecycle#reactivate` and `AccountAdministration#correctEmail`.

## Project Structure

### Documentation (this feature)

```text
specs/003-student-accounts/
├── spec.md
├── plan.md                  # this file
├── research.md              # R1–R12
├── data-model.md            # revision-4 structures, audit shape, state machines, lock order
├── quickstart.md            # validation guide (not runnable yet)
├── contracts/
│   └── student-api.yaml     # OpenAPI 3.1: SD-07 routes AGREED, new routes PROPOSAL
├── checklists/requirements.md
└── tasks.md                 # /speckit.tasks
```

### Source Code (repository root)

```text
backend/src/main/java/vn/edu/hust/dmhust/
├── platform/audit/AuditQuery.java                   # new read API by target and event types (R7)
├── modules/identity/
│   ├── api/AccountLifecycle.java                    # + reactivate (S1-F02 provides deactivate)
│   ├── api/AccountAdministration.java               # correctEmail
│   └── application/{ReactivateAccount,CorrectEmail}.java
└── modules/student/
    ├── api/CurrentRoomProvider.java                 # SPI for the room state (R10)
    ├── domain/{ProfileVisibility,StudentSearchCriteria,CorrectionRequestRules,AccentFolding}.java
    ├── application/{ReadStudentProfile,SearchStudents,CorrectProfile,
    │                SubmitCorrectionRequest,DecideCorrectionRequest,ListCorrectionRequests,
    │                ReadOwnHistory,StudentHome}.java
    └── infrastructure/
        ├── persistence/{CorrectionRequestEntity,CorrectionRequestRepository,StudentSearchRepository}.java
        └── web/{StudentHomeController,StudentDirectoryController,AdminStudentController,
                 AdminAccountController,CorrectionRequestController}.java
backend/src/main/resources/db/changelog/
├── identity/004-account-directory-view.xml          # after approval 2
└── student/{002-history-last-viewed,003-profile-correction-request}.xml   # after approval 1
backend/src/test/java/vn/edu/hust/dmhust/modules/student/...   # R12 layers
```

**Structure Decision.** The student module from S1-F02 is extended, and identity gains two small published operations. Controller names follow the route groups in the contract. Changeset numbers continue the S1-F02 sequences and are adjusted to whatever S1-F02 finally ships.

## Complexity Tracking

| Violation | Why needed | Simpler alternative rejected because |
| --- | --- | --- |
| The student module reads the identity-published `account_directory` view in SQL (Constitution IV: "only through that module's public Java `api`") | Search must filter and paginate by email and account status together with profile fields (AC-S1-F03-003-01, 003-07) | Java calls per page give wrong pagination; copying email and status onto `student` creates two sources of truth; moving search into identity puts profile logic in the wrong module |
| `GET /api/me/student-profile/history` records the last-viewed time | Clears the notice exactly when the history is opened (AC-S1-F03-010-02) | A separate POST adds a frontend call and can be forgotten, leaving the notice up |
