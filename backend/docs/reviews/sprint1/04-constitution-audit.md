# Constitution 1.0.0: provenance audit

**Type:** Read-only audit of `.specify/memory/constitution.md` against source evidence, prepared 2026-11-21 by the AI agent that drafted the constitution. It is a self-audit, so a human reviewer should spot-check it. **Not owner approval.**

**Method.** Each paragraph's claims were checked against the cited file and locator. The repository tree was inspected with `git ls-files`. Rule texts were matched literally in the Auth v0.3 and Room v0.4 specifications.

Abbreviations follow [01-diagram-audit.md](01-diagram-audit.md): AUTH, ROOM, APISPEC, ARCHOV, ARCH, DEC, ERD1, MATRIX, BAREADME.

## 1 Results by paragraph

The **Label** column uses the constitution's provenance labels:

- **BA**: an approved BA source.
- **OWNER**: an owner decision.
- **DEC**: a BA decision record.
- **DELEGATED**: a proposal under delegation.
- **ENG**: engineering policy, not BA-approved.

| Constitution paragraph | Label | Evidence checked | Result |
| --- | --- | --- | --- |
| I: trace to path, BR, WBS or decision | ENG | TRACEABILITY_CONTRACT §1, §3 | Supported as policy |
| I: sources stay drafts unless confirmed | OWNER | BAREADME, last line: "The source specifications remain drafts." | Verified |
| I: missing BR-AUTH-147–174 stay blocked | ENG | AUTH §10.4 cites them; no definitions found; baseline §5 | Verified gap |
| II: legacy PNG ERDs are not a schema source | DEC | DEC Q-14, §4.6 ("The restored PNGs remain only as history"); audit FND-01–03, 06, 15; C3 | Verified |
| II: steps 1–5, P0/P1 block, C6 human closure | ENG | Audit §10 conditions; TRACEABILITY_CONTRACT line 43 ("A high-risk diagram finding blocks the related feature") | Supported as policy |
| III: Google OIDC, DMS-issued JWT | OWNER | BAREADME, confirmed decisions 2026-11-11; APISPEC TD-021 | Verified |
| III: only pre-provisioned Active accounts with a role; no SSO account creation | BA, OWNER | BR-AUTH-56, BR-AUTH-88; BAREADME | Verified |
| III: resolve by (`iss`, `sub`), not email alone | BA | BR-AUTH-05 ("unique, stable … SSO identity"), BR-AUTH-72 | Verified for bound accounts |
| III: first binding by verified email (AR-1) | DEC | Q-02, BQ-01, BQ-16; DEC §4.1, §5 AR-1 | Verified; see §3, item A3 |
| III: staff roles never from provider claims | ENG | ARCH §HTTP and security ("Never infer staff roles from arbitrary provider claims") | ARCH is a repo convention, not a BA source |
| III: no local password endpoints | DEC | Q-01 | Verified |
| III: classification immutable; role mixing forbidden | BA | BR-AUTH-51, 53, 55, 58, 59, 61 | Verified literally |
| III: System Administrator inherits nothing | OWNER, BA | MATRIX intro; BR-AUTH-49 | Verified |
| III: operation plus record-scope checks | BA | APISPEC TD-023 | Verified |
| III: delegated read grants, deny if sensitive | DEC | Q-13 ("Cái gì cảm giác nhạy cảm thì không cho"); DEC §4.2 | Verified; the table itself is DELEGATED |
| III: 30-minute timer, per session, concurrency | BA | BR-AUTH-16, 17, 21, 22, 24 | Verified literally |
| III: background requests don't reset the timer | DEC | BQ-02 "Đồng ý" | Verified |
| III: logout scope | BA | BR-AUTH-12, 13, 23 | Verified |
| III: invalidate all sessions on deactivation or role change | BA, ENG | BR-AUTH-26, 31; same-transaction rule from DEC §4.1 / FND-38 | BR verified; transaction rule is ENG |
| III: token model | DEC, DELEGATED | Q-03 verbatim answer; DEC §3, §4.1 | Verified; lifetimes and cookie attributes are proposals |
| III: last active administrator | BA, ENG | BR-AUTH-64, 65; lock protocol from ERD1 §11, FND-31 | BR verified; protocol is ENG |
| III: bootstrap once, from environment; seeds dev-only | DEC, BA | Q-04, Q-05, BQ-10; BR-AUTH-85, 86; AR-3 | Verified |
| IV: Java 21, Spring Boot 3.5, Maven Wrapper | ENG | ARCH §Operational scope; APISPEC TD-001 says only "Java and Spring Boot" | **Versions are engineering choices, not BA** |
| IV: modular monolith, one schema | BA | ARCHOV §1 line 23, §2 ("One PostgreSQL schema") | Verified |
| IV: four packages; web in `infrastructure.web` | BA | ARCHOV §3; APISPEC TD-005, TD-007 | Verified |
| IV: root package `vn.edu.hust.dmhust` | ENG | ARCH §Approved structure | Repo convention |
| IV: `platform` imports no module | DEC | PLAT-1 verbatim answer; also ARCH | Verified |
| IV: `domain` free of Spring and JPA; ArchUnit | ENG | ARCH | Repo convention |
| IV: `room_assignment` exception | DEC, DELEGATED | DEC §4.6; FND-33 (P2) | Verified; human review pending |
| V: Liquibase only; Hibernate validates | BA, ENG | ARCHOV §6 item 9, §8; ARCH §Persistence | "Liquibase owns schema" verified; "validate" mode is ARCH (ENG) |
| V: rooms unique per building; building and floor immutable | BA | BR-RM-03, BR-RM-35 | Verified literally |
| V: no room capacity or rent; versions immutable | BA, OWNER | BR-RM-39; BR-RT-05, 18, 30; BAREADME | Verified |
| V: initial records versus schedules | ENG | FND-27, FND-36 | Design rule from the audit |
| V: no hard delete; soft delete only for BUILDING | BA, DEC | BR-RM-13, BR-RT-27, BR-AUTH-68; BQ-12, BQ-17, PLAT-1 | Verified; AR-4 recorded in DEC |
| V: preserve generated obligations | BA | BR-RT-15, 16; BR-RM-55 ("even when unbilled gaps exist") | Verified; FUTURE in Sprint 1 (Q-11) |
| V: Allocated + CheckedIn reserve capacity; CheckedIn is occupancy | BA | BR-RM-01, BR-RM-40; ROOM "Assignment and occupancy definitions" | Verified literally |
| V: lock order and concurrency tests | ENG | ERD1 §11; ARCH §Persistence | ENG |
| V: UTC `Clock`; business timezone | DEC, ENG | Q-17; development.md | Verified |
| VI: `/api`, envelope, exemptions | BA | APISPEC TD-015, TD-016 | Verified |
| VI: envelope and endpoints illustrative | DEC | Q-16; APISPEC §12 ("not yet approved") | Verified |
| VI: three-level validation, 400 | BA | APISPEC TD-018, §5.1 | Verified |
| VI: pagination 0-based, 20 / 100 | BA | APISPEC TD-019 | Verified; the stable tie-breaker comes from development.md (ENG) |
| VI: status mapping, no leakage | BA, ENG | APISPEC §5.1 | Mapping verified; existence hiding is ENG |
| VI: OpenAPI | BA, ENG | APISPEC TD-020 | Verified |
| VII: whole section | ENG | development.md; TRACEABILITY_CONTRACT | Policy |
| VII: repository-state claim | ENG | `git ls-files`: `backend/` holds only `README.md` and `docs/` | **Verified; see CF-C1** |
| VIII: Sprint 2 exclusions | DEC | DEC §7 scope table | Verified |
| VIII: dispute handling; PASS / BLOCKED / NOT TESTED | ENG | development.md ("a skip is not a pass") | Policy |
| IX: whole section | ENG | TRACEABILITY_CONTRACT §1–5; `trace.py` subcommands `validate`, `evidence`, `impact`, `matrix`, `lock`, `check-lock` | Commands verified to exist |
| Source authority: precedence | ENG | BAREADME; DEC "Authority" paragraph | AI-drafted ordering; needs owner confirmation |

## 2 Conflicts found while auditing

| ID | Conflict | Evidence | Handling |
| --- | --- | --- | --- |
| CF-C1 | The repository docs describe backend code that does not exist. | ARCH, `auth/README.md` and `deployment.technical.md` describe Maven, Spotless, ArchUnit, bootstrap security, Auth stub classes, a Dockerfile, `render.yaml` and CI. `git ls-files` shows none of them. `backend/README.md` reads "Temporary placeholder". | Principle VII requires verifying repository-state claims. S1-F01 must build the skeleton from scratch. The documents are not edited. |
| CF-C2 | The owner's input placed sources and the gate under `docs/`. | BA sources are under `backend/docs/`. The registry is at the repository-root `docs/traceability/` (option B). | Paths adapted. All `trace.py` commands carry `--source-prefix backend/docs/`. |
| CF-C3 | Two referenced inputs are missing. | `02-independent-counter-review.md` and `03-design-decisions.md` do not exist. | Mapped to 01-diagram-audit §5/§11 and 01-ba-decisions.md. They were not created. |
| CF-C4 | The owner's input says "Link … issuer plus stable subject, not email alone". | BA decisions Q-02, BQ-01 and BQ-16 bind the first sign-in by email. | The constitution keeps (`iss`, `sub`) as the identity key and states the email first-binding as exception AR-1. |
| CF-C5 | The owner's input treats token delivery, refresh, revocation and CORS/CSRF as open approval gates. | Q-03 decided JWT, rotating refresh, HttpOnly cookies and CSRF. BAREADME (2026-11-11) had deferred them. | The decision-level choice is recorded as DEC; the detailed parameters stay DELEGATED until AC approval. |
| CF-C6 | The owner's input forbids bootstrap backdoors. | Q-04 (environment-variable administrator) and AR-3 (dev-only seeds) are approved mechanisms. | Kept as the only sanctioned paths; everything else is forbidden. |
| CF-C7 | The owner's input says "avoid premature tables". | DEC §4.6 puts `room_assignment` in Sprint 1. | Named as the single exception, read-only in Sprint 1. |

## 3 AI-drafted adaptations needing owner confirmation

**Update 2026-11-21:** A1, A2, A5, A6 and A7 confirmed by the owner (`05-approval-record.md` item 2). A3 and A4 were superseded by later decisions (BQ-25, SD-03 to SD-05).

| # | Adaptation |
| --- | --- |
| A1 | Traceability is renumbered from the second "VIII" to IX. |
| A2 | Paths are adapted to layout option B (CF-C2). |
| A3 | The email first-binding exception is written into Principle III (CF-C4). |
| A4 | Token-model parameters are classified DELEGATED rather than open gates (CF-C5). |
| A5 | The source precedence order in §Source Authority. |
| A6 | Gate sequence G1–G9 and the verdict scale in 04-design-gate.md. |
| A7 | The `room_assignment` exception in Principle IV (CF-C7). |

## 4 Sync impact (moved from the constitution file before commit)

| Item | Value |
| --- | --- |
| Version | Unfilled template to **1.0.0** (MAJOR: first adoption; nine principles and three sections added) |
| Principles | I Source provenance; II Design-diagram skepticism; III Security; IV Modular monolith; V Data integrity; VI HTTP and contracts; VII Quality; VIII Scope control; IX Traceability |
| Templates | `.specify/templates/*` were not modified. `/speckit.plan` fills its generic "Constitution Check" from the constitution's gates G1–G9. |
| Deferred | TODO(OWNER_REVIEW): adaptations A1–A7 (§3). Ratification records the owner's instruction of 2026-11-21, not that review. |

## 5 Amendment 2.0.0 (drafted 2026-11-21, pending owner approval by PR)

| Item | Value |
| --- | --- |
| Version | 1.0.0 to **2.0.0**. MAJOR, because Principle III's identity rules are redefined. |
| Trigger | Owner decision BQ-25 (`ask4.md`, round 6) and BA decisions BQ-23–BQ-30. Governance: "If it contradicts a later recorded owner or BA decision, the decision wins and this file MUST be amended." |
| Changed rules | Principle III **Identity**: Google-only sign-in replaced by email and password plus later Google linking; self-registration of Student accounts; profile-approval gate; password storage and lockout; no binding by email (exception AR-1 removed); "no local password" rule removed. **Bootstrap and seeds**: initial password and temporary-password rules added. **Sessions**: "Google session" wording. **Source Authority**: AR-1 and AR-5 retired. |
| Provenance | `[OWNER]` BQ-25; `[DEC]` BQ-23, 26–30; `[BA]` BR-AUTH-03, 56, 72, 85, 86, 88, 154, 155 (still valid) |
| Disputed until the BA revises Auth v0.3 | BR-AUTH-01, 05, 42, 46, 73, 78, 79, 80, 84, 90, 91, 92, 94, 138 |
| Open | None. BQ-33 answered in round 7 (`DMS_BOOTSTRAP_ADMIN_PASSWORD`). |
| Approval | An AI drafted this amendment. The owner accepted it on 2026-11-21 (`ask6.md`, DEC §2.6) and will approve the PR formally when the code is complete. |
| Later edit | Sessions bullet updated to the owner-approved SD-03 to SD-05 (DEC §2.6). |

## 6 Amendment 2.0.1 (drafted 2026-11-21, from the S1-F02 `/speckit.analyze` findings D1 and D2)

| Item | Value |
| --- | --- |
| Version | 2.0.0 to **2.0.1**. PATCH: two rules are reworded so they match decisions already recorded; no new behavior is introduced. |
| D1 | Principle III said staff accounts come "only" from an administrator or the seed, contradicting the bootstrap rule in the same principle (PR-AUTH-07, Q-04). The bootstrap path is now listed. |
| D2 | Principle VI forbade revealing record existence, contradicting accepted risk AR-7 (BQ-35: registration reports a used email) and the unavoidable uniqueness conflict on a submitted Student ID. Both are now named as the only exceptions; sign-in still hides existence (BQ-27d). 429 and the SD-06 codes are named as approved additions to APISPEC §5. |
| Provenance | `[DEC]` BQ-26, BQ-23, Q-04, BQ-35, BQ-27d; `[BA]` BR-AUTH-83; `[OWNER]` SD-06; the Student-ID exception is `[ENG]` |
| Approval | AI-drafted. **Approved by the owner on 2026-11-21** together with 2.0.0 (`05-approval-record.md` item 1); the formal PR merge follows. |
