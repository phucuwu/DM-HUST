# Implementation Plan: S2-F12 account, profile and user administration, with shared rate limiting (backend)

**Branch** `docs/s2-f12-spec` (plan); code on a `feat/` branch per slice · **Date** 2026-12-06 · **Spec** [spec.md](spec.md) revision 2
**Status:** DRAFT. No human has reviewed this plan. It plans the whole feature and details the first slice: S1, the student eligibility contract C-01 that B and D wait for. Every design below is a proposal until the reviewer named in [section 10](#10-freeze-and-review-before-code) records approval.

**Artifacts:**

- [research.md](research.md)
- [data-model.md](data-model.md)
- [contracts/student-eligibility.md](contracts/student-eligibility.md) (C-01, the deliverable of S1)
- [contracts/dependency-contracts.md](contracts/dependency-contracts.md)
- [contracts/http-api.md](contracts/http-api.md) (outline)
- [quickstart.md](quickstart.md)

## Summary

S2-F12 completes user administration on top of Sprint 1:

- staff accounts and roles;
- reasons on administrator actions;
- emailed temporary passwords that expire;
- inbox-confirmed replacement and Forgot password;
- Google linking and sign-in;
- the staff directory;
- building access managed by Accommodation Staff;
- profile review moved to Accommodation Staff;
- evidence files;
- a shared platform rate limiter.

It also publishes the student facts that B, C and D consume.

**First slice (S1).** S1 publishes `student.contract.StudentEligibility`. It gives each consumer four facts: the account status, whether the profile is approved, the enrollment status, and whether the account is a Student at all. It also offers a locked variant, which serializes the read with deactivation and enrollment changes (AC-S2-F12-009-02, 009-03; both `ready`).

S1 changes no table and no endpoint. It adds one narrow identity contract, `AccountStatusQuery`, under lead review. B can then implement application submission, and D allocation, against the real bean instead of a test double.

## Technical Context

| Item | Value |
| --- | --- |
| **Language/Version** | Java 21 |
| **Primary Dependencies** | Spring Boot 4 (web, security, data-jdbc and JPA as used per module), Liquibase, springdoc 3.2.1, Nimbus JOSE (already present through the OAuth2 resource-server starter). S4 would add `spring-boot-starter-mail` plus a test mail server, each needing a CVE review |
| **Storage** | PostgreSQL 17. S1 uses existing tables only |
| **Testing** | JUnit 5, Testcontainers PostgreSQL (`PostgresIT`), latched concurrency tests (the housing `Race` helper), ArchUnit |
| **Target Platform** | Linux container on Railway (`deploy/railway`) |
| **Project Type** | Modular monolith web service (`backend/`); the frontend is out of scope |
| **Performance Goals** | `readLocked` holds two share row locks for the length of the caller's transaction, which stays short. `readAll` answers 1000 ids with two statements, and `readAllLocked` locks them with two statements, one per tier |
| **Constraints** | Modules talk only through `contract` packages; platform never depends on modules; append-only changesets; injected `Clock`; no secrets in logs or audit; no production fakes |
| **Scale/Scope** | One university dormitory; 52 ACs in 12 user stories; 10 slices |

## Constitution Check

Pre-design and post-design results are the same unless marked.

| Principle or gate | Result |
| --- | --- |
| I Source provenance | PASS: every AC cites literal locators (generator check: 0 problems); gaps are OPEN items with owners |
| II Diagram skepticism | PASS for S1: no diagram or schema change. Later slices need G2/G6, with the review planned for 2026-12-06 ([DEC12] AR-1) |
| III Security | PASS by design. Contract C-01 discloses four facts only, and unknown and Staff accounts look the same. Recovery responses never reveal accounts (P-02). Secrets are stored as digests and never logged. Cookie JWT, refresh, CSRF and CORS are unchanged |
| IV Modular monolith | PASS: the new edges are `application`/`accommodation` → `student.contract` and `student`/`housing` → `identity.contract`; no cycle (dependency contracts section 1). No `modules.auth`; no `api` package used as an inter-module contract. JPA stays in `infrastructure.persistence.entity`; handlers follow `Manage*`/`Read*` |
| V Data integrity | PASS for S1: no schema. The share locks follow `user_account` → `student`, the order every existing writer uses. Constitution §V still shows the short order; draft 2.3.0 ([DEC12] L-7) writes the full order and awaits the owner |
| VI HTTP | S1: no HTTP. Later slices revise AGREED contracts only as decided ([DEC12] F-1), with the frontend lead |
| VII Quality | Tests listed in section 9, with real PostgreSQL concurrency. Code also needs `tasks.md` and the analyze report (G5) |
| VIII Scope | PASS: backend only |
| IX Traceability | Registry application waits for two things: the checker change that accepts S2 IDs (OPEN-10, delivered on branch `chore/trace-s2-ids`, not merged), and the source lock (PO, 07 K-1). `// TRACE:` markers and `@Tag("AC-S2-F12-…")` are planned per test method |
| X Frontend | Not in scope; HTTP handoff only |
| G1 Sources | PASS on `main`; record [DEC12] awaits a human lock |
| G2 Design gate | PASS: OPEN for S1, S3 and the design direction of S4 to S10 (`08-approval-record-s2-f12.md`; `backend/docs/reviews/sprint2/04-design-gate.md`) |
| G3 Registry | NOT TESTED: delta not applied. The dry run passes non-strict validation; strict reports only the unlocked [DEC12] |
| G4 Spec accepted | PASS for S1: 009-02 and 009-03 are `ready` ([DEC12] PO-1) |
| G5 Plan, checklist, tasks, analyze | IN PROGRESS: this plan; no `tasks.md` or analyze report |
| G6 Schema re-check | Not needed for S1; per group for S3 to S10 |
| G7 to G9 | NOT TESTED: no code |

No violation needs justification.

## 2 Scope: planned versus isolated

| Group | ACs | Plan depth |
| --- | --- | --- |
| **S1, detailed** | 009-02, 009-03 | Full: contract, locks, tests ([contracts/student-eligibility.md](contracts/student-eligibility.md)) |
| **Ready, later slices** | 36 other `ready` ACs | Design decisions in research R-07 to R-18; data in [data-model.md](data-model.md) section 1; HTTP outline |
| **Blocked** | 001-01, 001-04, 002-01, 002-04, 002-05, 003-02, 005-03, 006-01, 006-02, 006-03, 009-01, 012-01, 012-02 | Designed with their slice. Code waits for OPEN-14 (draft BRs), and for 009-01 and 012-01 also OPEN-01 |
| **Draft** | 008-07 | Designed (research R-13); waits for PO acceptance |

## 4 Project Structure

### Documentation (this feature)

```text
specs/012-s2-account-administration/
├── spec.md               # revision 2
├── plan.md               # this file
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── student-eligibility.md   # C-01 (S1)
│   ├── dependency-contracts.md
│   └── http-api.md              # outline
├── checklists/requirements.md
└── registry-delta.json   # proposal, not applied
```

### Source Code (repository root)

Slice S1 adds or changes only these files under `backend/src/main/java/vn/edu/hust/dmhust/`:

```text
modules/student/contract/StudentEligibility.java                 # C-01 interface, Facts, Subject, Enrollment
modules/student/application/eligibility/ReadStudentEligibilityHandler.java
modules/student/application/port/read/StudentProfileReadRepository.java   # + findAll, findForShare, findAllForShare
modules/student/infrastructure/persistence/adapter/StudentProfileReadRepositoryAdapter.java
modules/identity/contract/AccountStatusQuery.java               # account status, lockForShare and lockAllForShare
modules/identity/application/account/ReadAccountStatusHandler.java   # find/findAll reuse AccountReadRepository.findById/findAllById
modules/identity/application/port/read/AccountStatusRow.java    # record (id, classification, active)
modules/identity/application/port/read/AccountReadRepository.java   # + statusForShare, statusesForShare
modules/identity/infrastructure/persistence/adapter/AccountReadRepositoryAdapter.java
```

The snapshot reads reuse `AccountReadRepository.findById` and `findAllById`. The share-lock reads are on the read ports, not the write repositories: `ResourceNamingRulesTest` forbids a `Read*Handler` to depend on a write repository, and a share lock changes no state. No write repository changes in S1.

S1 tests under `backend/src/test/java/vn/edu/hust/dmhust/`:

```text
modules/student/application/eligibility/StudentEligibilityFactsIT.java
modules/student/application/eligibility/StudentEligibilityLockIT.java
modules/student/application/eligibility/StudentEligibilityEnrollmentRaceIT.java
modules/student/application/eligibility/ReadStudentEligibilityHandlerTest.java   # facts mapping (unit)
support/Race.java   # moved from modules/housing/support, with lead review (or copied)
```

Later slices touch `modules/identity/**`, `modules/student/**`, `modules/housing/**` (building assignments), `platform/ratelimit/**`, `platform/audit/**` and new changesets in `db/changelog/{identity,student,housing,platform}/`. The data model gives the detail.

## 5 Ownership, transactions and locks

| Area | Owner | Review |
| --- | --- | --- |
| `student.contract.StudentEligibility` and its implementation | A | B and D as consumers; lead |
| `identity.contract.AccountStatusQuery` | A (identity is A's module in Sprint 2) | Lead |
| `housing` building assignments (S7) | A, writing in housing ([DEC12] L-4) | Lead, architect |
| `platform.ratelimit`, `platform.audit` reason (S3, S4) | A | Lead |
| `identity.contract.Operation` additions | Lead + A ([DEC12] L-1) | PO |
| Constitution §V draft 2.3.0 | Drafted by A at [DEC12] L-7 | Repository owner |

**Transactions in S1:**

- **`read` and `readAll`** are `@Transactional(readOnly = true)` with the default propagation. They join the caller's transaction, or open a read-only one.
- **`readLocked`** is `@Transactional(propagation = MANDATORY)`. It calls `AccountStatusQuery.lockForShare`, which is `MANDATORY` too (`SELECT … FROM user_account WHERE id = ? FOR SHARE`). It then calls the new `StudentProfileReadRepository.findForShare` (`SELECT … FROM student WHERE account_id = ? FOR SHARE`, the statement of the existing write-side `lockShared`). Both locks last until the caller's transaction ends.
- **`readAllLocked`** (contract r1.1) is `MANDATORY` too. It locks by tier: `AccountStatusQuery.lockAllForShare` (`… FROM user_account WHERE id IN (…) ORDER BY id FOR SHARE`), then the new `StudentProfileReadRepository.findAllForShare` (`… FROM student WHERE account_id IN (…) ORDER BY account_id FOR SHARE`). Constitution §V takes one tier at a time in ascending key order, so a consumer never loops over `readLocked`.
- **No audit.** These are reads; the consumer's command audits its own decision.

**Lock order and failures** are in [contracts/student-eligibility.md](contracts/student-eligibility.md) sections 3.2 and 3.4, and the per-command table of later slices is in [data-model.md](data-model.md) section 3.

## 6 How existing paths participate

| Existing path | In S1 | Proof |
| --- | --- | --- |
| `ManageAccountHandler.deactivateOnce` (`role` → `user_account FOR UPDATE`) | Unchanged; conflicts with the share lock by design | `StudentEligibilityLockIT` |
| `ManageStudentHandler` correction (`correctEmail` → `profiles.lock`) and `ManageCorrectionRequestHandler` approval | Unchanged; same order as the locked read | `StudentEligibilityEnrollmentRaceIT` |
| `StudentProfileWriteRepository.lockShared` | Unchanged. `readLocked` runs the same statement through the read port's `findForShare` | Same tests |
| `StudentAccessGateImpl` (identity's pre-approval gate) | Unchanged; it keeps its own read | Existing tests stay green |
| `StudentModuleBoundaryTest`, `IdentityStudentBoundaryTest`, `ResourceNamingRulesTest` | Must stay green with the new classes | ArchUnit tests |

## 7 API

S1 adds no HTTP endpoint. The outline of later HTTP changes, including the reason bodies decided by [DEC12] F-1, is in [contracts/http-api.md](contracts/http-api.md).

## 8 Delivery slices

**Merge rule:** a slice merges only when every AC it claims is complete and tested, and every dependency it needs is real. There are no stub endpoints, no production fakes and no partial commands.

| Slice | Contents | ACs | Entry criteria (all needed) | Unblocks |
| --- | --- | --- | --- | --- |
| **S1** Student eligibility contract | C-01 plus `AccountStatusQuery` | 009-02, 009-03 | B and D review C-01 r1 (X-1); lead reviews `AccountStatusQuery`; the owner ratifies the lock order (constitution 2.3.0); G5 | B's submission and review; D's allocation eligibility |
| S2 Student labels and current-room javadoc | C-04 `StudentLabels`; C-10 javadoc | 009-04 | C and D review C-04 (X-4); G5 | D's staff views; C's billing subjects |
| S3 Platform rate limiter | `platform.ratelimit`, `rate_limit_event` | 011-01 to 011-06 | G6 for S3; lead review of C-06 | S5 |
| S4 Email, temporary-password expiry, reasons on Sprint 1 actions | `CredentialMail`; expiry column; audit reason; HTTP revisions | 001-03, 003-01, 012-02 (blocked) and the expiry part of 001-04 (blocked) | OPEN-02 (SMTP); G6; frontend handoff (F-1); OPEN-14 for the blocked ACs | S5, S6 |
| S5 Recovery flows | `account_action_link`; public endpoints | 003-03, 003-04, 004-01 to 004-06, 005-01, 005-02, 005-04, 005-05; 005-03 (blocked) | S3, S4; G6 | — |
| S6 Staff accounts, roles, directory | creation, role change, directory, `ROLE_CHANGED` | 001-02, 002-02, 002-03, 007-01, 007-02; blocked: 001-01, 002-01, 002-04, 002-05 | OPEN-01 (catalog); S4; G6; OPEN-14 | S7 |
| S7 Building access and scope | housing tables; C-03 | 008-01 to 008-06; 008-07 (draft) | OPEN-01; G6; consumer review X-3 | D's staff endpoints (OPEN-02 on D's side) |
| S8 Profile review actor | grant moved | 009-01 (blocked) | OPEN-01; OPEN-14 (BR-AUTH-195); frontend navigation | — |
| S9 Evidence files | `profile_evidence_file`; C-02 | 010-01 to 010-03 | G6; consumer review X-2 | B's evidence ACs |
| S10 Google | `google_identity`; OAuth flow | 006-04; blocked: 006-01 to 006-03 | Google clients set up (L-5); G6; OPEN-14 | — |

012-01 (grants) is checked in every slice once OPEN-01 is delivered.

## 9 Test plan

Every test method carries `@Tag("AC-S2-F12-…")` and its BR tags; use-case methods carry `// TRACE:` markers.

| Kind | What it proves | Tests (S1 in bold) |
| --- | --- | --- |
| Unit | Facts mapping: subject, approval and enrollment; `eligibleForAccommodation()` | **`ReadStudentEligibilityHandlerTest`** |
| Integration | Each state combination; `readAll` cardinality; no extra profile field | **`StudentEligibilityFactsIT`** |
| **Concurrency** | `readLocked` versus deactivation in both orders, and simultaneous starts (20 repetitions, no 40P01); `readLocked` versus an enrollment correction; `readAllLocked` holds every account row before it waits on a student row | **`StudentEligibilityLockIT`**, **`StudentEligibilityEnrollmentRaceIT`** |
| Negative | `readLocked` and `readAllLocked` outside a transaction; `readAll` and `readAllLocked` over 1000 ids | **`StudentEligibilityFactsIT`**, **`StudentEligibilityLockIT`** |
| Architecture | No cycle; boundary and naming rules | existing ArchUnit tests |
| Contract (consumers) | B's and D's tests against the real bean once S1 merges; until then against their test-scope doubles, reported NOT RUN for real evidence | B's and D's suites |
| Later slices | Limits, races, rollbacks, privacy, migrations | [quickstart.md](quickstart.md) "Later slices" |

## 10 Freeze and review before code

No code starts for a slice until its rows below are approved by a human and recorded. Approvals are in `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` ("07"). For S1, every row is now met (G2 OPEN in `08-approval-record-s2-f12.md`) except G5, which still needs the analyze report.

| Item | Reviewers | Needed for | Status |
| --- | --- | --- | --- |
| C-01 r1 shape ([contract](contracts/student-eligibility.md)) | B and D (consumers) | S1 | Agreed with clarifications (07 X-1) |
| `AccountStatusQuery` in `identity.contract` | Lead | S1, S7 | Approved (07 L-1) |
| Lock order, constitution 2.3.0 | Repository owner | S1, all | Approved (07 O-1) |
| Moving `Race` to shared test support | Lead | S1 | Approved (07 L-4) |
| `tasks.md` and analyze report (G5) | — | S1 | Done for S1: [tasks.md](tasks.md), [analysis-report.md](analysis-report.md) (2026-12-06; its CRITICAL, HIGH and MEDIUM findings fixed) |
| G2 on this plan; G6 per schema group | Architect | All slices (G2); S3 onwards (G6) | G2 OPEN; G6 not applicable to S1 and OPEN for `rate_limit_event` (08 AR-2 to AR-8; `04-design-gate.md`) |
| C-04, C-03, C-02 shapes | C and D; D, C, B; B | S2, S7, S9 | Agreed (07 X-2 to X-4) |
| SMTP for DMS | Lead, operations | S4, S5 | Reuse Supabase's SMTP provider (07 L-3); provider, sender and secret holder open |
| Catalog change | A (delegated, 07 L-2) | S6 to S8 | Delivered on branch `chore/s2-lead-deliveries`, not merged. Moving `STUDENT_PROFILE_REVIEW` waits for slice S8 |
| Draft BR confirmation | BR owner | Blocked ACs | Confirmed (07 BR-1) |

## 11 Gaps found while planning

| ID | Gap | Owner |
| --- | --- | --- |
| G-1 | `readAll` caps at 1000 ids. If D's enrollment review list needs more per page, D pages its own query | D |
| G-2 | C may need a coverage field in C-04 (`BillingSubjectFactsPort` v1) | C |

## Complexity Tracking

| Item | Why needed | Simpler alternative rejected because |
| --- | --- | --- |
| A second identity contract (`AccountStatusQuery`) | The student module cannot read `user_account`, and the locked read needs its row lock | Putting C-01 in identity creates an identity → student cycle (research R-02) |
| Locked and unlocked variants | DR-39 needs a lock for decisions; lists must not block administrators | One locked method would block deactivation during long list reads |

[DEC12]: ../../backend/docs/reviews/sprint2/06-approval-record-s2-f12.md
