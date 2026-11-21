# Sprint 1 pre-flight: proposed scope

**Type:** Read-only audit output and **proposal**. Nothing here is approved until the owner accepts it. Prepared 2026-11-19.

> **Update 2026-11-20.** The BA answered Q-01–Q-17. The updated Sprint 1 scope, decision statuses and remaining follow-up questions are in [01-ba-decisions.md](01-ba-decisions.md) §5, which supersedes §1 and §4 below where they differ. IDs refer to the [inventory](00-source-inventory.md), [traceability](00-requirements-traceability.md) and [conflicts](00-source-conflicts.md) reports. Source abbreviations (ROOM, ARCH, ARCHOV, APISPEC, DEV, MATRIX, CSV) follow [traceability §0](00-requirements-traceability.md).

## 1 Sprint 1 backend boundary

**Inside Sprint 1, subject to the gates in §4**

- Platform foundation, which the repository does not yet contain at all (§2).
- Room-type management: PR-RT-02, PR-RT-03, PR-RT-04 and PR-RT-05.
- Room management: PR-RM-01 and PR-RM-02, plus PR-RM-03 except transitions to Available until Q-12 is answered.
- Audit of every room and room-type mutation (BR-RM-38, BR-RT-10). No delete operations (BR-RM-13, BR-RT-27).
- Google OIDC sign-in, the DMS session and logout: PR-AUTH-01 and PR-AUTH-02. Also the initial System Administrator procedure, PR-AUTH-07.
- Manual Student account provisioning: PR-AUTH-08 Method A.
- Operation-level authorization following [access-control-matrix.md](../../ba/access-control-matrix.md), plus student ownership checks.

**Outside Sprint 1**

| Item | Reason |
| --- | --- |
| Local passwords, change-password, password hashing | DEC-01 (SSO only); Q-01 records the backlog amendment |
| Student bulk import (PR-AUTH-08 Method B) | CSV WBS 2.03; GAP-AUTH-05 |
| Hard deletion of accounts, students, rooms or room types | DEC-13 |
| Applications, billing, payments, maintenance workflow, notifications and reports | Sprint 2 and later in the CSV |
| Frontend (WBS 1.02) and BA deliverables (WBS 1.01) | Not backend work |
| Rent scheduling (PR-RT-01) and room-type reassignment (PR-RM-05) | **Recommended** deferral to Sprint 2, alongside payment obligations (Q-11). Their protection rules need generated obligations and a billing timezone, and neither exists in Sprint 1. |

**OPEN, so neither in nor out until the owner answers**

| Item | Question |
| --- | --- |
| Building and floor management | Q-08 |
| BED entity and the "one active bed" constraint | Q-06 |
| Allocation, check-in and checkout | Q-15 |
| Occupancy dashboard | Q-07 |
| Student edit, search and archive | Q-09, Q-10 |
| Staff provisioning and role management (PR-AUTH-03 to 06) | Q-05 |

**Effect on WBS 1.08 (8 SP).** The specified and unblocked part is room-type and room configuration. "Beds" and "occupancy" cannot be delivered as written without Q-06, Q-07 and Q-15. A Sprint 1 demonstration of "capacity never exceeded" needs a way to create assignments, which no approved process provides.

## 2 Independent foundation tasks

These depend on no open business decision and no diagram verdict. Each mirrors a convention that the docs describe but the repository lacks (inventory §1.1).

| ID | Task | Source | Notes |
| --- | --- | --- | --- |
| F-01 | Backend build skeleton: Maven wrapper, Java 21, Spring Boot 3.5, root package `vn.edu.hust.dmhust`, `platform` package, and the four-package module convention (`api`, `application`, `domain`, `infrastructure`) | `backend/docs/architecture.md` §Approved structure; ARCHOV §3 | Create modules only when a use case needs them. Do not recreate the claimed Auth stubs: they are undocumented in the repository and add nothing. |
| F-02 | Persistence foundation: PostgreSQL through Compose bound to localhost; an empty Liquibase master changelog; Hibernate `validate`; no credential defaults | ARCH §Persistence, §Operational scope | No business tables until §4 gate G-0 clears |
| F-03 | Test and quality harness: Surefire `*Test`, Failsafe `*IT`, Testcontainers PostgreSQL (no H2), ArchUnit module and platform isolation rules, Spotless with Google Java Format | `conventions/development.md` §Tests and checks; ARCH | Both runners fail when they find no tests, so add a real bootstrap test |
| F-04 | CI: a `verify` job on every pull request and on pushes to the integration branch | CSV 1.05 AC; DEV §Git and review | Branch protection is an owner setting |
| F-05 | Bootstrap security: deny business routes by default; allow health and readiness probes; allow documentation GETs only under the `local` and `shared-dev` profiles; CSRF stays enabled; no permissive CORS | ARCH §HTTP and security | Replace with the real scheme in G-2 |
| F-06 | HTTP platform: the `/api` prefix convention; shared success and error envelope; exception handlers mapping 400, 401, 403, 404, 409 and 500; pagination parsing (0-based, default 20, maximum 100, bad values give 400, a stable tie-breaker) | APISPEC §2–7; DEV §Coding and API rules | Keep the envelope DTO in one place; its field semantics stay provisional until Q-16 |
| F-07 | Injectable UTC `Clock`; configuration from environment variables; `.env.example` only; fail at startup when a required secret is missing | DEV; APISPEC §11 (TD-025) | — |
| F-08 | *Optional, needs owner action:* Dockerfile and `render.yaml` for the shared-dev host (Render Free and Neon Free) | `deployment.technical.md` | Hosting accounts and secrets are owner setup; no paid resources |

### 2.1 Domain-only work that may start before the gates

These are pure domain types and unit tests, with no persistence and no HTTP. They follow `development.md` §Feature workflow and need a Spec Kit spec first.

- The room status transition table (ROOM §1.3), excluding the maintenance-dependent conditions.
- Room-type rules: name uniqueness semantics, positive-integer capacity and rent (BR-RT-02, 11, 25, 26), capacity-revision eligibility (BR-RT-18), and deactivation eligibility (BR-RT-23).
- The eligibility predicate for new assignments: room Available **and** type Active (BR-RM-52).
- A capacity-overlap calculation over Allocated plus CheckedIn periods (BR-RM-01, 40, 56). It can be built as a pure function now; it is not exercised until allocation exists.

## 3 Proposed sequence

1. **Owner answers** the blocking questions: Q-01, Q-02, Q-03, Q-04, Q-05, Q-08 and Q-14, then Q-06, Q-07, Q-11, Q-12, Q-13 and Q-15.
2. **Adversarial diagram review** (next prompt). Before it starts, render the ARCHOV §2 Mermaid (inventory §4.4). The `.drawio` ERDs were deleted, so the review covers the restored PNG ERDs D-03–D-05. Its outcome decides how the ERD v1 baseline is produced (DEC-27).
3. **Ratify the Spec Kit constitution.** `.specify/memory/constitution.md` is still an unfilled template, so `/speckit-plan` gates have nothing to check against (§5).
4. **Spec Kit features**, in this order:

| Feature | Covers | Ready when |
| --- | --- | --- |
| `001-platform-foundation` | F-01 to F-07 | Now |
| `002-room-type-management` | PR-RT-02, 03, 04, 05 | G-0 |
| `003-room-management` | PR-RM-01, 02, 03 | G-0 and G-3; G-4 for the transitions to Available |
| `004-identity-and-session` | PR-AUTH-01, 02, 07 | G-1 and G-2 |
| `005-student-provisioning` | PR-AUTH-08 Method A; edit, search and archive only after Q-09 and Q-10 | G-1 |

5. **Sprint 1 endpoints stay closed until sign-in works.** Build features 002, 003 and 005 behind operation permissions, and test them with test-time authenticated principals. They stay denied by the bootstrap policy (F-05) in deployed environments until 004 lands. This keeps room and student work independent of DEC-07 without inventing an auth shortcut.

## 4 Gated features

| Gate | Blocks | Condition to clear | Decisions and questions |
| --- | --- | --- | --- |
| **G-0: ERD v1 baseline** | Every business migration: T-04a–T-04g; features 002, 003 and 005 at the persistence layer | Diagram review done; the owner decides how ERD v1 is derived from the restored PNG ERDs (the `.drawio` candidates were deleted); schema reconciled with Room v0.4 and Auth v0.3 | DEC-27, Q-14 |
| **G-1: Identity linking** | PR-AUTH-01, 03, 07 and 08 (the identity field) | Allowed Google domain or domains; how a "verified" identity is captured before the first sign-in; rule for binding `iss` and `sub` | DEC-02, DEC-03, Q-02 |
| **G-2: Session and token mechanism** | PR-AUTH-01 and 02; enabling any protected route | Session state model satisfying BR-AUTH-16–24, 26 and 31; token transport; whether refresh tokens exist; CSRF and CORS; definition of "meaningful activity"; initial-admin mechanism | DEC-07, DEC-31, Q-03, Q-04, Q-16 |
| **G-3: Building and floor** | PR-RM-01 (its precondition) | A minimal process, or approval to seed buildings and floors as reference data | DEC-10, Q-08 |
| **G-4: Maintenance completion source** | PR-RM-03 transitions to Available | Owner rule for Sprint 1 without a maintenance module | DEC-24, Q-12 |
| **G-5: Allocation and occupancy** | Allocation, check-in, checkout; the capacity-invariant demo; dashboard; "own room" | An accommodation process specification; the BED decision; dashboard metric definitions; the check-in rule for non-Available rooms | DEC-18, DEC-19, DEC-20, DEC-25, DEC-36; Q-06, Q-07, Q-15 |
| **G-6: Billing-dependent scheduling** | PR-RT-01, PR-RM-05 | A payment-obligation model (CSV 2.06) and the billing timezone | DEC-21, DEC-23; Q-11, Q-17 |
| **G-7: Student profile workflow** | Student edit, search and archive | The Student Profile Management rules (or an approved Sprint 1 subset), the texts of BR-AUTH-147–174, and the meaning of "archive" | DEC-14, DEC-15; Q-09, Q-10 |
| **G-8: Read permissions** | Room and room-type list, detail and price-history reads; dashboard visibility | A per-role read grant table | DEC-34, Q-13 |
| **G-9: Staff accounts** | Demonstrating Housing Manager and Accommodation Staff features | Move PR-AUTH-03 and 06 into Sprint 1, or approve a controlled seeding procedure | DEC-32, Q-05 |

## 5 Spec Kit readiness

- `.specify/memory/constitution.md` is identical to the template, so **Spec Kit feature planning should not start until it is ratified.**
- Candidate principles for that ratification, each traceable to a source and **not yet adopted**:
  1. Source authority order as in the [conflicts report §0](00-source-conflicts.md). Specs cite PR and BR IDs.
  2. No permanent deletion of accounts, rooms or room types (BR-AUTH-68, BR-RM-13, BR-RT-27).
  3. Operation-level and resource-level authorization. System Administrator is not an implicit superuser (MATRIX; DEV).
  4. Capacity-critical writes take the agreed room-row lock and check every overlapping reservation (ARCH §Persistence and concurrency).
  5. Append-only Liquibase. Hibernate `validate`. PostgreSQL tests with Testcontainers, never H2 (ARCH; DEV).
  6. HTTP conventions: `/api`, the envelope, 400 for invalid input, 0-based pagination of 20 to 100, never return JPA entities (APISPEC; DEV).
  7. Inject a UTC `Clock`; the billing timezone must be explicit (DEV).
  8. Secrets come only from the environment, and startup fails without them (APISPEC §11).
  9. Write behaviour tests first. Report skipped checks as skipped (DEV §Feature workflow, §Tests and checks).

## 6 Verification summary

- **Diagram files discovered: 8.** Five are original and manifest-listed (D-01–D-05; three of these exist only in `HEAD` because they are deleted in the working tree). Three are untracked `.drawio` files (D-06–D-08).
- **Structurally parsed: 3** (D-06–D-08). **Visually inspected: 5** (D-01–D-05). **Both: 0.**
- **Embedded diagrams:**
  - Four Mermaid blocks (D-09–D-12), all parsed as text.
  - Three have matching renders, which were viewed.
  - D-10 has no correct render.
  - One teaching image inside an XLSX (D-13) was viewed.
- **UNVERIFIED items:**
  - The owner's sign-off beyond its record in the repository.
  - The CSV authoring date.
  - The contents of the decision registers (DMS 1–8, RT-01–27, TD-001–025).
  - The texts of BR-AUTH-147–149, 151–153 and 162–174.
  - Whether HUST users sign in with a specific Google Workspace domain.
  - Whether the documented skeleton exists outside this repository.
  - The visual layout of D-06–D-08 (never rendered; since deleted by the user).
- **Update:** after preparation, D-03–D-05 were restored from `origin/main` (checksums match the manifest), and D-06–D-08 and the Sprint CSV were removed from disk by the user. The CSV was later restored at `backend/docs/` and committed.

## 7 Readiness statement

**PRE-FLIGHT COMPLETE.** This covers the inventory and reconciliation scope, under these limits:

- Every source in the repository was located and opened, and its authority classified.
- Conflicts are recorded, with evidence for each decision.
- Three `.drawio` ERDs were parsed but never visually inspected. The user has since deleted them, and the three PNG ERDs were restored, so every remaining ERD can be viewed.
- **Implementation readiness is not established.**
  - Only foundation tasks F-01–F-07 and the domain-only work in §2.1 are unblocked.
  - Every business migration waits on G-0.
  - Sign-in waits on G-1 and G-2.
