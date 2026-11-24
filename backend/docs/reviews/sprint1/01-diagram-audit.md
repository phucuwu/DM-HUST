# Sprint 1: adversarial diagram audit

**Type:** Read-only design review, prepared 2026-11-21 by an AI reviewer. The gate recommendation in §10 is **not** owner approval.

**Method:**

- *Pass A (prosecutor)* searched for contradictions, impossible states, unsafe auth, data loss, races and hidden Sprint 2 coupling.
- *Pass B (defender)* tried to disprove each candidate. Retractions are in §7.

**Evidence rules:**

- Diagrams are treated as hypotheses.
- BA sources are evidence, but most are drafts.
- BA decisions (DEC) are answers relayed by the user. Owner-level sign-off is recorded only for the decisions in `backend/docs/ba/README.md` and `access-control-matrix.md`.
- No original diagram was edited.

Companion reports: [01-design-invariants.md](01-design-invariants.md) (`INV-xx`) and [01-diagram-to-schema-risks.md](01-diagram-to-schema-risks.md).

| Abbreviation | Path |
| --- | --- |
| AUTH | `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.3.md` |
| ROOM | `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` |
| CHARTER | `backend/docs/ba/HUST_Dormitory_Management_Project_Charter_v0.4.md` |
| MATRIX | `backend/docs/ba/access-control-matrix.md` (owner-approved) |
| BAREADME | `backend/docs/ba/README.md` §Confirmed decisions (owner, 2026-11-11) |
| APISPEC | `backend/docs/conventions/api-specification.md` |
| ARCHOV | `backend/docs/ba/software-architecture-overview.md` |
| ARCH | `backend/docs/architecture.md` |
| DEPLOY | `backend/docs/deployment.technical.md` |
| DEC | `backend/docs/reviews/sprint1/01-ba-decisions.md` |
| ERD1 | `backend/docs/design/erd-v1.md` |

## 1 Executive assessment

- **The three original PNG ERDs (D-03, D-04, D-05) are not a usable schema basis.**
  - D-04 stores capacity and rent on ROOM, has no room types, and has an assignment table with no status (FND-01, 02, 03).
  - D-05 models room-to-type as a single n:1 relationship with no history and no capacity version (FND-15).
  - D-03 lacks uniqueness for the Google subject and for role assignments (FND-06, 08).
  - These are contradictions with the owner-endorsed Room v0.4 and Auth v0.3 rules, not stylistic differences.
- **The context and architecture images (D-01, D-02)** name "HUST SSO" instead of the confirmed Google OIDC, and give Accommodation Staff the room-configuration duties that the approved matrix assigns to Housing Manager (FND-18, 19).
- **The sign-in sequences (D-11, D-12)** are consistent with the original API conventions. They pre-date the BA decisions, though, and omit deny branches, the first-sign-in confirmation and the session model (FND-25).
- **The proposed ERD v1 (D-14)** resolves the legacy contradictions statically. An independent falsification pass (§5) showed that it fails on **cross-row invariants under concurrency**:
  - capacity revision racing room creation, and building delete or deactivate racing room creation (FND-28, 29, both P1);
  - a sign-in session created after a concurrent deactivation (FND-37, P1);
  - optimistic `version` on session and token tables, which can undo a revocation (FND-38, P1);
  - specification gaps: the future-reservation query, the initial association date, numeric floor comparison, and rejected-operation audit (FND-27, 30, 39, 40).
  - All of these are fixable in the specification text before any migration exists.
- **The `.drawio` ERDs (D-06–D-08) were deleted by the user** before this review. Their hypotheses are judged only from the structural parse recorded on 2026-11-19, and are marked accordingly.

## 2 Coverage inventory

Abbreviations in this table: Struct = structural inspection; Visual = visual inspection.

| ID | Artifact | Kind and notation | Tabs | Struct | Visual | Status |
| --- | --- | --- | --- | --- | --- | --- |
| D-01 | `backend/docs/ba/Diagram/system context diagram.png` | Context, informal actor-and-system | 1 | N/A (raster, no source) | YES, full resolution | Reviewed |
| D-02 | `backend/docs/ba/Diagram/system architecture diagram.png` | Component and architecture, three tiers | 1 | N/A | YES, 2000×1494 | Reviewed |
| D-03 | `backend/docs/ba/ERD/ERD_account_management.png` (restored from `origin/main`; sha256 matches manifest) | ERD, crow's foot | 1 | N/A | YES, full view plus zoomed crops of USER_ACCOUNT, the actor and subject edges, USER_ROLE, STUDENT_IMPORT_ERROR | Reviewed |
| D-04 | `backend/docs/ba/ERD/ERD_room_management.png` (restored) | ERD, crow's foot | 1 | N/A | YES, full view plus a FLOOR/ROOM crop | Reviewed |
| D-05 | `backend/docs/ba/ERD/erd_dormitory_hust.png` (restored) | ERD, Chen | 1 | N/A | YES, full view plus a `reassign_type` crop | Reviewed |
| D-06 | `backend/docs/ba/ERD/account-management.drawio`, **deleted by the user** | ERD, Chen | 1 ("Account management") | Historical only: the 2026-11-19 parse, 198 cells | **VISUAL NOT VERIFIED** (never rendered) | Not re-verifiable |
| D-07 | `…/dormitory-overview.drawio`, **deleted** | ERD overview, Chen | 1 | Historical only, 176 cells | **VISUAL NOT VERIFIED** | Not re-verifiable |
| D-08 | `…/room-management.drawio`, **deleted** | ERD, Chen | 1 | Historical only, 171 cells | **VISUAL NOT VERIFIED** | Not re-verifiable |
| D-09 | ARCHOV §1, Mermaid `flowchart LR` plus embedded `image1` | Context and integration | — | YES (text) | YES, re-rendered this session with Mermaid 11.4.1 | Reviewed |
| D-10 | ARCHOV §2, Mermaid `flowchart TB`; its embedded `image2` is a copy of `image1` | Logical modules | — | YES | YES, **first faithful render**, made this session | Reviewed |
| D-11 | ARCHOV §4, Mermaid `sequenceDiagram` plus `image3` | Sequence, sign-in | — | YES | YES, re-rendered | Reviewed |
| D-12 | APISPEC §8.1, Mermaid `sequenceDiagram` plus `image1` | Sequence, sign-in | — | YES | YES, re-rendered | Reviewed |
| D-13 | `backend/docs/ba/Resources.xlsx`, embedded `xl/media/image1.png` | Generic OAuth 2.0 teaching diagram | — | N/A | YES | Reviewed, no authority |
| D-14 | `backend/docs/design/erd-v1.md`, 4 Mermaid `erDiagram` blocks | ERD, crow's foot, proposed | 4 blocks | YES | YES, rendered this session; all 4 parse | Reviewed. **Self-authored**, so §5 adds an independent check. |

No activity, class, use-case, state or deployment diagram exists anywhere in the repository; deployment is described only in prose (DEPLOY). There are no unreadable files. Coverage is **incomplete** only for D-06–D-08 (deleted).

## 3 Per-diagram assessment

| ID | Strengths, with evidence | Weaknesses | Findings |
| --- | --- | --- | --- |
| D-01 | Shows SSO as an external system and the main actors; no password flow is drawn. | IdP named "HUST SSO". No Housing Manager. Accommodation Staff "Manages buildings, rooms and beds". Student "updates personal profile" overstates AUTH §10.4. | FND-18, 19, 20 |
| D-02 | Modular monolith, one PostgreSQL database, Spring Security, consistent with ARCH §Approved structure. | "HUST SSO External Identity Provider". Payment-receipt images in a backend upload directory conflict with DEPLOY's temporary filesystem. A module list differs from ARCHOV §2. React + TypeScript appears in no other source. | FND-18, 21, 22 |
| D-03 | `university_email` UK; `auth_version` and TOKEN_SESSION support global revocation; REFRESH_TOKEN `token_hash` UK; import batch counts; AUDIT_EVENT actor is **optional** (\|o, verified in a crop). | `sso_subject` not unique. USER_ROLE allows duplicates and has no classification guard. STUDENT has no classification guard and uses `enrollment_year`. No bootstrap marker. Audit cannot reference rooms or types. `sso_tenant_id`. | FND-06–14 |
| D-04 | BUILDING → FLOOR → ROOM ownership is clear; ROOM_STATUS_HISTORY records actor and reason. | `capacity` and `rent_price` stored on ROOM; no room type; ROOM_ASSIGNMENT has no status or planned period; no room-number uniqueness; FLOOR not scoped by building. | FND-01–05 |
| D-05 | Has ROOM_TYPE, CAPACITY_VERSION and RENT_SCHEDULE, and keeps capacity and rent off ROOM, consistent with BR-RM-39. | `reassign_type` n:1 cannot keep history or the capacity version; M:N `assignment` cannot repeat a pair; participation is not drawn; keys are bold although the legend says underlined. | FND-15, 16, 17 |
| D-06–D-08 (historical) | Chen legend with derived, weak and identifying notation; derived room attributes; TYPE_ASSOCIATION with a capacity version; ROOM_ASSIGNMENT lifecycle; `error_details_purged_at`; SYSTEM_BOOTSTRAP. | A notes cell in D-08 applied "first day of the next eligible month" to every `effective_from`. Its REFRESH_TOKEN was tentative. | FND-36, FND-24; retractions R-03, R-04 |
| D-09 | Google Identity Platform; DMS JWT for protected APIs; login started through a backend flow. | — | — |
| D-10 | Module and platform split; audit sits in platform, as ERD1 does. | No faithful render in the source document. | FND-23 |
| D-11, D-12 | Code exchange on the backend; issuer, audience, signature and expiry validation; resolve the **local** account; DMS JWT, not a Google token, for APIs (APISPEC TD-021). | No deny branches; no first-sign-in email binding or confirmation (DEC BQ-01, BQ-16); no session record, refresh, state, PKCE or CSRF; delivery "open", now decided. | FND-25 |
| D-13 | — | Generic Bearer access-token pattern | FND-26 (false positive) |
| D-14 (ERD1) | Derived capacity and rent; versioned type association with a composite FK; identity history; classification composite FKs; partial unique indexes; actor-optional audit; soft delete limited to BUILDING. | Lock protocol unstated; the future-reservation query and the initial association date are unstated; audit actor CHECK missing; ROOM_ASSIGNMENT designed ahead of its specification; deviations A-1 and A-3. | FND-27–35, §5 |

## 4 Cross-diagram consistency

### 4.1 Consistency matrix

Legend: ✓ consistent with the governing source; ✗ contradicts it; ~ partial; — not shown.

| Concept (governing source) | D-01 | D-02 | D-03 | D-04 | D-05 | D-06–08 (hist.) | D-09–D-12 | D-14 ERD1 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| IdP is Google OIDC (BAREADME; APISPEC TD-021) | ✗ HUST SSO | ✗ HUST SSO | ~ generic `sso_*` plus `sso_tenant_id` | — | ~ `sso_identity` | ✓ `sso_provider`, `sso_subject` | ✓ Google | ✓ `iss`, `sub` |
| Housing Manager and Accommodation Staff separate (MATRIX) | ✗ | — | ~ roles are data | — | ~ | ~ | — | ✓ role reference rows |
| Room capacity and rent derived from type (BR-RM-39) | — | — | — | ✗ stored | ✓ | ✓ derived notation | — | ✓ |
| Type association history with capacity version (ROOM §Definitions; BR-RM-56) | — | — | — | ✗ none | ✗ n:1, no version | ✓ | — | ✓ |
| Assignment lifecycle Allocated, CheckedIn, CheckedOut, Cancelled (BR-RM-40) | — | — | — | ✗ no status | ~ status attribute, M:N | ✓ | — | ✓ |
| Room number unique per building (BR-RM-03) | — | — | — | ✗ none | — | ✓ note | — | ✓ |
| Unique Google identity, also for Inactive accounts (BR-AUTH-05, 72) | — | — | ✗ no UK | — | — | ✓ note | — | ✓ |
| Audit for room and type operations (BR-RM-38; BR-RT-10) | — | — | ✗ account-scoped | ~ status only | — | ✓ target type and id | — | ✓ |
| Bootstrap marker (BR-AUTH-85, 86) | — | — | ~ none | — | — | ✓ | — | ✓ |
| Session inactivity and revocation (BR-AUTH-16–31) | — | — | ✓ (expires_at, auth_version) | — | — | ✓ `last_activity_at` | ~ not shown | ✓ |
| Building attributes (DEC Q-08, BQ-06) | — | — | — | ✗ outdated | ~ `total_floors` | ~ | — | ✓ |

### 4.2 Scenario walkthroughs (§7 of the request)

| # | Scenario | Result against the diagrams | Findings |
| --- | --- | --- | --- |
| a | First administrator bootstrap and a rejected repeat | D-03 has no completion marker; the actor is optional, so a repeat can be audited. ERD1: `system_bootstrap` plus `actor_type = BOOTSTRAP`. **Pass in ERD1.** BR-AUTH-84 "verified SSO identity" is satisfied only at first sign-in under BQ-01. | FND-10, FND-35 |
| b | Two administrators deactivated concurrently | No diagram can show it. ERD1 states a lock only for role changes. **Under-specified.** | FND-31 |
| c | Role change while a JWT is still valid | D-03 `auth_version`; ERD1 per-request `sid` check revokes immediately. D-11 and D-12 do not show it. **Pass in ERD1 only once FND-37 and FND-38 are fixed:** a session created during a concurrent deactivation, or a revocation undone by a stale optimistic flush, defeats it. | FND-25, 37, 38 |
| d | SSO succeeds but no local account exists | D-11 and D-12 have no deny branch. ERD1 and DEC §4.1 deny and never create. **Diagrams incomplete.** | FND-25 |
| e | Duplicate SSO identity, or email differing by case, in an Inactive account | D-03: subject not unique, email case undefined, so it **fails**. ERD1: partial and functional unique indexes, so it **passes**. | FND-06, 07 |
| f | CSV import: partial success, a duplicate whose earlier occurrence was invalid, error purge | D-03 supports counts and per-row errors; expiry can be derived from the date. ERD1: deferred to Sprint 2. | FND-11 |
| g | Two concurrent allocations to the last bed | Not expressible in a diagram; the lock protocol is in ARCH. Sprint 2 writes. D-04 cannot even tell reservation states apart. | FND-03, INV-33 |
| h | A future Allocated reservation alongside current CheckedIn occupancy | D-04 **fails** (no status or planned period). D-05, D-08 and ERD1 can represent both. ERD1 does not define the "current or future" query that PR-RM-03 needs. | FND-03, FND-30 |
| i | A scheduled rent or type change while a later bill was generated after a gap | No Sprint 1 diagram has obligations. **Blocked**: billing specification. | INV-35 |
| j | Type deactivated while future reservations exist | ERD1 keeps reservations and associations, and pending incoming reassignments are detectable. **Pass**, apart from the race. | FND-28 |
| k | New room type with its initial rent effective on creation day | ERD1 rent comment: "…or creation date". **Pass.** D-08's note (historical) **failed**. The initial room-type association date is unstated in ERD1. | FND-36, FND-27 |
| l | Room update tries to change building or floor, or to set capacity or rent | D-04 **fails** (has the columns). ERD1 **passes** (no columns, no update path). | FND-01 |

## 5 Independent check of ERD v1 (D-14)

ERD1 and the session design in DEC §4.1 were written by the same AI that runs this audit. A separate subagent (same model family, fresh context, read-only) was given only the source files and asked to falsify ERD1. It was not shown this audit's conclusions. Its report was then re-checked here against the sources; nothing was accepted unverified.

| Independent claim | Verification here | Result |
| --- | --- | --- |
| Capacity revision ∥ room creation: a room on a superseded version | Confirmed. The interleaving is not serialisable, against BR-RT-18 and 19. | FND-28, raised to **P1** |
| Building soft delete, deactivate or `floor_count` reduction ∥ room creation | Confirmed. Each interleaved result is unreachable in serial order. | FND-29, raised to **P1** |
| Room-type deactivation ∥ room creation | **Benign.** It equals "create, then deactivate", which BR-RT-22 allows. This review's own earlier claim is withdrawn. | Retraction R-07 |
| PR-RM-03 query lacks future reservations and the room-row lock; overstaying CHECKED_IN rows are excluded by "covers today" | Confirmed. Overstay semantics are open (ROOM §4). | FND-30, extended. Kept at **P2**: latent until Sprint 2 data exists (the reviewer rated it P1). |
| Sign-in or confirmation ∥ deactivation leaves a live session on an Inactive account | Confirmed. DEC §4.1's per-request check tests only "revoked or idle", not `is_active`, against BR-AUTH-27. | **New FND-37 (P1)** |
| `@Version` on `dms_session` and `refresh_token`: a bulk revoke is undone by a stale flush; parallel refreshes both rotate | Confirmed as a physical-implementation hazard of the ERD1 §1 convention. | **New FND-38 (P1)** |
| REJECTED audit rows lost on rollback | Confirmed against BR-RT-10 and BR-AUTH-86 | **New FND-39 (P2)** |
| Text floor compares lexicographically (`'9' > '10'`); `'01'` and `'1'` both accepted | Confirmed | **New FND-40 (P2)** |
| Last-admin protection depends on the deactivation path, READ COMMITTED isolation and a fresh count; Sprint 1 has a single-admin recovery gap under AR-1 | Confirmed. PostgreSQL REPEATABLE READ reuses the snapshot taken before the lock wait. | FND-31, extended |
| Non-account actors (bootstrap, seed, migration, unauthenticated decline) undefined for `created_by`, `assigned_by` and `audit_event` | Confirmed | FND-32, raised to **P2** |
| Sprint 2 check-then-insert invariants (one pending change, at least one role, deactivation vs incoming reassignment) need row locks | Confirmed. A partial index cannot reference "today". | **New FND-41 (P2, Sprint 2)** |
| Application-only invariants, and immutable fields silently ignored instead of rejected | Confirmed against PR-RM-02's alternative flows ("Reject the update") | **New FND-42 (P3)** |
| `account_identity` status semantics incomplete | Confirmed | **New FND-43 (P3)** |
| Things done right: derived capacity and rent, versioned association, identity history, classification FKs, partial unique indexes, no hard deletes | Agrees with §9 | — |

**Remaining independence limit.** Both reviewers are AI models of the same family. A human reviewer must still check FND-28–43 before the first migration.

## 6 Findings

Each finding uses the same fields, in this order:

1. Classification, severity and confidence.
2. Type: one of source-grounded BR contradiction, AC underspecification, notation ambiguity, or physical-schema risk.
3. Diagram element.
4. Conflicting source.
5. Expected behaviour against what is drawn.
6. Counterexample.
7. Correction.
8. Test.
9. Impact on WBS, PR and BR. US and AC IDs are **TO-BE-LINKED** (§8).

### FND-01: D-04 stores room capacity and rent on ROOM

- **CONFIRMED CONTRADICTION · P1 · HIGH** · Source-grounded BR contradiction.
- **Diagram:** D-04, entity ROOM, attributes `capacity int` and `rent_price decimal` (plain columns, crow's foot).
- **Source:** ROOM §General business rules, BR-RM-39 ("must not store independent bed capacity, rent price, or overrides of either"); §2.6 BR-RT-09, BR-RT-11; §1.4 BR-RM-47. MATRIX §Business constraints. BAREADME ("Rooms have no capacity or rent overrides").
- **Expected:** capacity and rent are derived from the effective type association. **Drawn:** independent columns on each room.
- **Counterexample:** rooms A101 and A102 share type T. A101's `rent_price` is edited to 1.2M while T's rent is 1.0M, so residents of the same type are billed differently, against BR-RT-14.
- **Correction:** remove both columns and derive them (ERD1 §8).
- **Test:** a schema test asserts that `room` has no capacity or rent column; the API rejects these fields with 400.
- **Impact:** WBS 1.04, 1.08; PR-RM-01, PR-RM-02; BR-RM-39, 47, BR-RT-09, 11, 14.

### FND-02: D-04 has no room types, capacity versions or rent history

- **CONFIRMED CONTRADICTION · P1 · HIGH** · BR contradiction.
- **Diagram:** D-04, the whole diagram (entities BUILDING, FLOOR, ROOM, STUDENT, ROOM_ASSIGNMENT, ROOM_STATUS_HISTORY, USER_ACCOUNT).
- **Source:** ROOM §2 intro and §2.1–2.6; BR-RT-05, 11, 19; BR-RM-56.
- **Expected:** a logical ROOM_TYPE with immutable capacity versions and effective-dated rent. **Drawn:** none of these.
- **Counterexample:** a type's capacity revision cannot be recorded without rewriting every room's history.
- **Correction:** use the ERD1 housing tables.
- **Test:** a capacity check at a past date uses the old capacity version.
- **Impact:** WBS 1.04, 1.08; PR-RT-01 to 05; BR-RT-*.

### FND-03: D-04 ROOM_ASSIGNMENT cannot distinguish reservation states or future periods

- **CONFIRMED CONTRADICTION · P1 · HIGH** · BR contradiction.
- **Diagram:** D-04 ROOM_ASSIGNMENT (`assignment_id`, `room_id`, `student_id`, `assigned_at`, `ended_at`).
- **Source:** ROOM §Definitions (Allocated, CheckedIn, CheckedOut, Cancelled; "Physical occupancy counts CheckedIn assignments only"); BR-RM-40; BR-RM-06; CHARTER §6.2 Room assignment.
- **Expected:** status plus a planned period, including future reservations. **Drawn:** timestamps only.
- **Counterexample:** a student allocated for next semester cannot be told apart from a current resident, so a room with only a future reservation could be set to Inactive (BR-RM-06 violated).
- **Correction:** the ERD1 `room_assignment` lifecycle.
- **Test:** INV-29: with a future Allocated row present, the Inactive transition is rejected.
- **Impact:** WBS 1.04, 1.08, 2.05; PR-RM-03; BR-RM-01, 06, 40.

### FND-04: D-04 has no room-number uniqueness, and ROOM lacks the building key needed for it

- **HIGH-RISK DESIGN GAP · P2 · HIGH** · Physical-schema risk.
- **Diagram:** D-04 ROOM (`room_number` with no UK; only `floor_id` FK).
- **Source:** ROOM §1.1 BR-RM-03 ("unique within the same building").
- **Expected:** uniqueness scoped to the building. **Drawn:** none. The building is reachable only through FLOOR, so a simple constraint is impossible.
- **Counterexample:** A101 on floor 1 and A101 on floor 2 of the same building both insert.
- **Correction:** ERD1: `room.building_id` plus a unique (`building_id`, lower(`room_number`)).
- **Test:** INV-20.
- **Impact:** WBS 1.04, 1.08; PR-RM-01, 02; BR-RM-03.

### FND-05: D-04 FLOOR is not unique per building

- **HIGH-RISK DESIGN GAP · P3 · HIGH** · Physical-schema risk; superseded.
- **Diagram:** D-04 FLOOR (`floor_id` PK, `building_id` FK, `floor_number`).
- **Source:** ROOM §1.1 BR-RM-02; DEC BQ-06e and BQ-13 (floor as text label 1..`floor_count`).
- **Counterexample:** two "floor 3" rows in one building make room placement ambiguous.
- **Correction:** none needed. ERD1 removes the FLOOR table, per the BA decision.
- **Test:** INV-19.
- **Impact:** WBS 1.04; BR-RM-02.

### FND-06: D-03 does not make the Google subject unique

- **HIGH-RISK DESIGN GAP · P1 · HIGH** · BR contradiction and security.
- **Diagram:** D-03 USER_ACCOUNT, attributes `sso_provider`, `sso_tenant_id`, `sso_subject` with no UK marker (verified in a crop). Only `university_email` is UK.
- **Source:** AUTH §2.5 BR-AUTH-05; §10.1 BR-AUTH-72; §9.9 BR-AUTH-94, 103; APISPEC §8.1 step 4.
- **Counterexample:** two accounts carry the same `sso_subject`. Sign-in then resolves an arbitrary one, which is a possible privilege mix-up between a Staff and a Student account.
- **Correction:** ERD1 `account_identity` with a partial unique (`iss`, `sub`).
- **Test:** INV-07.
- **Impact:** WBS 1.04, 1.06; PR-AUTH-01, 03, 07, 08.

### FND-07: D-03 email uniqueness does not state case-insensitivity

- **NOTATIONAL AMBIGUITY · P2 · MEDIUM** · Physical-schema risk.
- **Diagram:** D-03 `USER_ACCOUNT.university_email` UK.
- **Source:** AUTH §4.6 and §9.9, BR-AUTH-143, 144, 146.
- **Defender view:** "UK" in a logical ERD need not mean a case-sensitive constraint. The risk is in the translation.
- **Counterexample:** `A@hust.edu.vn` and `a@hust.edu.vn` both insert under a plain `UNIQUE`.
- **Correction:** a functional unique index (ERD1 §7).
- **Test:** INV-06.

### FND-08: D-03 USER_ROLE allows duplicate and classification-incompatible roles

- **HIGH-RISK DESIGN GAP · P2 · HIGH** · BR contradiction.
- **Diagram:** D-03 USER_ROLE (`user_role_id` PK, `account_id` FK, `role_id` FK, `assigned_at`, `revoked_at`; no UK, verified in a crop); ROLE `role_category`.
- **Source:** AUTH §7.5 BR-AUTH-51, 53, 60, 61.
- **Counterexample:** the same role is assigned twice, or HOUSING_MANAGER is assigned to a Student account; nothing structural prevents either.
- **Correction:** ERD1 PK (`account_id`, `role_code`) plus composite FKs on classification.
- **Test:** INV-02, INV-03.
- **Impact:** WBS 1.04; PR-AUTH-06, 03, 08.

### FND-09: D-03 STUDENT is not tied to Student-classified accounts

- **HIGH-RISK DESIGN GAP · P2 · MEDIUM**
- **Diagram:** D-03 STUDENT `account_id` FK,UK; the "represents" edge is ‖ to o| (verified in a crop).
- **Source:** AUTH §1.4, BR-AUTH-61.
- **Counterexample:** a Staff account receives a student profile.
- **Correction:** the ERD1 composite FK on `classification = STUDENT`.
- **Test:** INV-17.

### FND-10: D-03 has no marker for completed initial provisioning

- **NOTATIONAL AMBIGUITY · P3 · MEDIUM**
- **Diagram:** D-03 (no bootstrap entity).
- **Source:** AUTH §8.3 step 8 ("DMS marks initial provisioning as completed"); BR-AUTH-85, 86.
- **Defender view:** completion could be inferred from an AUDIT_EVENT row, which is fragile but possible. Downgraded to P3.
- **Correction:** ERD1 `system_bootstrap`.
- **Test:** INV-13.

### FND-11: D-03 import model cannot show the student identifier or an explicit "errors expired" state

- **OPEN POLICY/CONTRACT · P3 · MEDIUM** · Future.
- **Diagram:** D-03 STUDENT_IMPORT_ERROR (`row_number`, `error_code`, `error_message`, `created_at`; verified in a crop) and STUDENT_IMPORT_BATCH.
- **Source:** AUTH §9.7 ("Show the relevant student identifier where available"); BR-AUTH-134–137.
- **Defender view:** expiry can be derived from `finished_at` plus 90 days, so the remaining gap is the missing identifier. Sprint 2.
- **Correction:** add `student_identifier`, and either `error_details_purged_at` (as D-06 had) or a documented derivation, in ERD v2.
- **Test:** INV-37.
- **Impact:** WBS 2.03; PR-AUTH-08 Method B.

### FND-12: Legacy ERDs have no audit home for room creation and update or for any room-type operation

- **HIGH-RISK DESIGN GAP · P2 · MEDIUM**
- **Diagram:** D-03 AUDIT_EVENT references only `subject_account_id` and `related_batch_id`; D-04 ROOM_STATUS_HISTORY covers status only.
- **Source:** ROOM BR-RM-38 (creation, update, status: previous and new values), BR-RT-10 (all type operations including rejected deactivations).
- **Defender view:** `details_json` could hold a target, but it would not be queryable by target.
- **Correction:** the ERD1 generic `audit_event` (`target_type`, `target_id`).
- **Test:** INV-15.

### FND-13: D-03 STUDENT uses `enrollment_year`; Auth specifies enrollment status

- **CONFIRMED CONTRADICTION · P3 · HIGH**
- **Source:** AUTH §9.3 ("Enrollment status").
- **Correction:** ERD1 `enrollment_status`.

### FND-14: D-03 `sso_tenant_id` belongs to the earlier Microsoft-oriented design

- **CONFIRMED CONTRADICTION · P3 · HIGH**
- **Source:** BAREADME (Google OIDC); APISPEC §8 ("earlier Microsoft-oriented BA/ERD specifications").
- **Correction:** drop it.

### FND-15: D-05 `reassign_type` cannot represent a room's type history or capacity version

- **CONFIRMED CONTRADICTION · P1 · HIGH** · BR contradiction.
- **Diagram:** D-05 relationship `reassign_type` between ROOM (n) and ROOM_TYPE (1), attributes `effective_date` and `status`, verified in a crop. ROOM has no link to CAPACITY_VERSION.
- **Source:** ROOM §Definitions ("Every room references exactly one existing room type and capacity version at any given time"; "Historical associations preserve their original version"); §2 intro ("A room association identifies both the logical type and the capacity version"); BR-RM-45, 54, 56; BR-RT-19.
- **Expected:** a room has many dated associations, each naming a version. **Drawn:** an n:1 relationship, so each room has at most one type and no version.
- **Counterexample:** A101 moves from type T1 to T2 next month. The current and pending associations cannot both exist, and the capacity at last month's date is unknowable.
- **Correction:** the ERD1 `room_type_association` associative table.
- **Test:** INV-22.
- **Impact:** WBS 1.04, 1.08; PR-RM-01, 05; PR-RT-04.

### FND-16: D-05 M:N `assignment` cannot hold repeated stays of one student in one room

- **NOTATIONAL AMBIGUITY · P2 · MEDIUM**
- **Diagram:** D-05 relationship `assignment` between ROOM (n) and STUDENT (m), with `start_date`, `end_date` and `status`.
- **Source:** ROOM §Definitions (periodic assignments); CHARTER §6.2.
- **Defender view:** some Chen variants allow relationship history, but standard relationship identity is the participating entities.
- **Counterexample:** a student stays in room B205 in 2026 and again in 2027.
- **Correction:** an associative entity with its own key (D-08 historical and ERD1).

### FND-17: D-05 notation is incomplete

- **NOTATIONAL AMBIGUITY · P3 · MEDIUM**
- **Diagram:** D-05 draws every line single (no total or partial participation) and shows key attributes **bold**, while its own subtitle says keys are "gạch chân" (underlined).
- **Correction:** annotate or redraw only if D-05 is kept as a reference.

### FND-18: D-01 and D-02 name "HUST SSO" as the identity provider

- **CONFIRMED CONTRADICTION · P2 · HIGH**
- **Diagram:** D-01 external system «external system» HUST SSO, "Identity provider for user authentification"; D-02 node "HUST SSO External Identity Provider".
- **Source:** BAREADME ("Google OpenID Connect is the identity provider/protocol choice … Provider selection is settled"); APISPEC §2 TD-021; DEC BQ-01.
- **Counterexample:** an integrator configures a HUST IdP that the decisions never selected.
- **Correction:** relabel as Google OIDC, or annotate the diagrams as historical.
- **Test:** a review checklist confirms that every diagram cited in specs uses Google OIDC.
- **Impact:** WBS 1.03, 1.06; PR-AUTH-01.

### FND-19: D-01 assigns room configuration to Accommodation Staff and omits Housing Manager

- **CONFIRMED CONTRADICTION · P2 · HIGH**
- **Diagram:** D-01 edge label "Manages buildings, rooms and beds; processes applications, allocates rooms, manages residency and assigns maintenance tasks" from "Accomodation Staff". No Housing Manager actor.
- **Source:** MATRIX §Reconciled operation grants; BAREADME §Confirmed decisions; CHARTER §4 ST-01 and ST-03.
- **Counterexample:** permissions designed from D-01 would grant room creation to Accommodation Staff.
- **Correction:** add Housing Manager with the room and type duties.
- **Test:** an API security test: Accommodation Staff calling `POST /api/rooms` gets 403.
- **Impact:** WBS 1.03, 1.08; PR-RM-01–03, PR-RT-*.

### FND-20: D-01 actor wording overstates or omits duties

- **NOTATIONAL AMBIGUITY · P3 · MEDIUM**
- Student "updates personal profile", whereas AUTH §10.4 lets a student update only their phone.
- System Administrator shows no student provisioning (PR-AUTH-08).

### FND-21: D-02 stores payment receipts in a backend upload directory

- **OPEN POLICY/CONTRACT · P2 · MEDIUM** · Future.
- **Diagram:** D-02 "Local File Handler Payment Receipt Uploads" and "Backend Upload Directory Payment Receipt Images".
- **Source:** DEPLOY §Limits ("Render's filesystem is temporary … local uploads will not survive restarts"); DEC BQ-14 (deployment deferred).
- **Counterexample:** a redeploy loses every receipt.
- **Correction:** decide object storage in the Sprint 2 payment specification.
- **Impact:** WBS 2.07.

### FND-22: D-02 module list and frontend technology are not backed by other sources

- **OPEN POLICY/CONTRACT · P3 · MEDIUM**
- D-02 shows six modules, including "Reporting & Audit" and "User & Profile Management". ARCHOV §2 (D-10) shows seven candidates with audit in platform, and calls the list "not approved final inventory".
- "React + TypeScript" appears nowhere else.
- **Correction:** settle the module inventory in planning (ARCH §Approved structure).

### FND-23: ARCHOV §2 has no faithful rendered image

- **CONFIRMED CONTRADICTION (documentation) · P3 · HIGH**
- `[image2]` (line 148) is byte-identical to `[image1]`, so it shows the §1 context diagram, not the §2 module structure. This review rendered the §2 Mermaid source for the first time.
- **Correction:** regenerate the image.

### FND-24: Refresh-token strategy, tentative in D-06, now decided by the BA

- **OPEN POLICY/CONTRACT · P3 · HIGH**
- **Diagram:** D-06 notes cell (historical): "REFRESH_TOKEN là phương án tạm: cơ chế lưu và thu hồi token đang hoãn quyết định". APISPEC §8 still lists refresh tokens as open.
- **Source:** DEC Q-03 (BA: "có refresh token, có rotate refresh token").
- **Status:** approved at BA level. Owner-level sign-off is **UNVERIFIED**, because BAREADME deferred token mechanisms.
- **Correction:** record owner confirmation, or accept the BA's authority explicitly.

### FND-25: Sign-in sequences D-11 and D-12 lag the decisions and omit required branches

- **HIGH-RISK DESIGN GAP · P2 · HIGH** · AC underspecification.
- **Diagram:**
  - D-11: messages "Resolve local USER_ACCOUNT by Google identity", "Secure delivery of DMS JWT (mechanism to decide)", "Authenticate token and enforce permission".
  - D-12: "Resolve linked USER_ACCOUNT", "Deliver DMS JWT (delivery mechanism open)".
- **Source:** AUTH §2.4 alternative flows (no account, Inactive, no role; BR-AUTH-87–89); §3.5; DEC Q-03, BQ-01, BQ-02, BQ-16.
- **Missing:**
  - the deny branches;
  - first-sign-in binding by verified email, and the confirmation step;
  - session-record creation;
  - `state`, nonce and PKCE checks;
  - the HttpOnly cookie delivery that has now been decided;
  - the per-request session check.
- **Counterexample:** an implementer following D-12 issues a JWT without checking Active status, or binds an account without confirmation.
- **Correction:** write a feature-level sequence in the PR-AUTH-01 spec, superseding D-11 and D-12 for implementation.
- **Test:** an unknown account gets no JWT and no row; an Inactive account is denied; "No" on the confirmation gives no binding.
- **Impact:** WBS 1.06; PR-AUTH-01, 02; BR-AUTH-01–06, 16–24, 87–89.

### FND-26: D-13 shows a provider access token used as a Bearer token

- **FALSE POSITIVE**
- D-13 is a generic OAuth teaching image in a learning-links workbook (SRC-17, no authority), not a DMS design.
- The DMS rule is APISPEC TD-021: DMS issues its own JWT. Recorded only as a warning against reuse.

### FND-27: ERD1 does not state the initial room-type association date

- **HIGH-RISK DESIGN GAP · P2 · HIGH** · AC underspecification.
- **Diagram:** D-14, `ROOM_TYPE_ASSOCIATION.effective_from` (no comment); ERD1 §8 "Effective room type at date d".
- **Source:** ROOM §1.1 PR-RM-01 step 9 and postconditions (the room is created linked to the latest version); BR-RT-06 and BR-RM-45 apply to **later** changes.
- **Counterexample:** an implementer applies "first day of next billing month" to the initial row. A room created on 15 March then has no effective type, and therefore no capacity, until 1 April.
- **Correction:** state in ERD1 that the initial association is effective on the creation date (business timezone).
- **Test:** INV-23.
- **Impact:** WBS 1.04, 1.08; PR-RM-01.

### FND-28: ERD1 sets no lock protocol for the capacity-revision race

- **HIGH-RISK DESIGN GAP · P1 · HIGH** · Raised from P2 after the independent check.
- **Diagram:** D-14 ROOM_TYPE, ROOM_TYPE_CAPACITY_VERSION, ROOM_TYPE_ASSOCIATION; ERD1 §8 "Type capacity can be revised". The composite FK proves only that a version belongs to its type, not that it is the latest.
- **Source:** ROOM §2.3 PR-RT-04 preconditions; BR-RT-18, 19; ARCH §Persistence and concurrency ("Every competing path … must follow the same locking protocol").
- **Counterexample:**
  1. PR-RT-04 sees no referencing rooms and inserts v2.
  2. PR-RM-01, having already read latest = v1, inserts a room on v1.
  3. Both commit, leaving a room on a superseded version and a revision made while the type was referenced.
  - No serial order produces this.
- **Correction:** PR-RT-04, PR-RM-01, and in Sprint 2 PR-RM-05, lock the `room_type` row (`FOR UPDATE`) and then re-read the latest version.
- **Not a race:** type deactivation ∥ room creation (Retraction R-07).
- **Test:** two threads behind a latch on Testcontainers. Either the revision fails, or the room uses v2.
- **Impact:** WBS 1.08; PR-RT-04; PR-RM-01.

### FND-29: ERD1 sets no lock protocol for building races

- **HIGH-RISK DESIGN GAP · P1 · HIGH** · Raised from P2.
- **Diagram:** D-14 BUILDING (status, `is_deleted`, `floor_count`) and ROOM; ERD1 §8 "Building can be deleted".
- **Source:** DEC BQ-06b, BQ-12, §4.4; ROOM BR-RM-02.
- **Counterexamples:**
  - Soft delete commits while room 101 is being created in the same building. The result is a room in a deleted building, and the building's code is free for reuse. This also breaks DEC §4.8's premise that unfiltered `@ManyToOne` loads are safe "because a building with rooms cannot be deleted".
  - Deactivation commits while a room is being created. The result is an Inactive building with an Available room.
  - `floor_count` drops from 10 to 5 while a room is created on floor 8.
- **Correction:** room creation and room status changes lock the `building` row `FOR SHARE`; building edit, deactivate and delete take `FOR UPDATE`.
- **Test:** INV-30, with one race test per pair.

### FND-30: ERD1 defines only "reserved today", while PR-RM-03 needs current or future reservations

- **HIGH-RISK DESIGN GAP · P2 · HIGH** · AC underspecification.
- **Diagram:** D-14 §8 "Reserved today".
- **Source:** ROOM §1.3 BR-RM-06 ("any current or future capacity-reserving … assignment"); BR-RM-49.
- **Counterexample:** a room's only reservation starts next semester. Reusing the dashboard query allows Inactive.
  - A CHECKED_IN row whose `expected_end_date` has passed but which was never checked out is excluded too. Overstay semantics are open (ROOM §4).
- **Correction:**
  - Define "blocks Inactive" as any ALLOCATED or CHECKED_IN row whose end is null or not before today. The simplest safe form is any ALLOCATED or CHECKED_IN row.
  - Take the `room` row lock (ARCH §Persistence and concurrency) before counting. A `version` check on `room` cannot detect inserts into `room_assignment`.
- **Note:** the independent reviewer rated this P1. It is kept at P2 because it is latent until Sprint 2 creates assignments.
- **Test:** INV-29, with a future-ALLOCATED fixture.
- **Impact:** WBS 1.08; PR-RM-03.

### FND-31: ERD1 describes last-administrator locking only on the role path

- **HIGH-RISK DESIGN GAP · P2 · MEDIUM**
- **Diagram:** D-14 §7, the `account_role` row "Last-administrator protection".
- **Source:** AUTH §5.5 BR-AUTH-64, 67 (deactivation path); §7.5 BR-AUTH-65, 66.
- **Correction:**
  - PR-AUTH-04 deactivation, PR-AUTH-06 role removal and self-changes all take the same lock, in a fixed order: role row, then account row.
  - The transaction runs at READ COMMITTED (the PostgreSQL default). Under REPEATABLE READ the snapshot predates the lock wait, so both administrators could be removed.
  - The count is a fresh aggregate run after the lock.
- **Sprint 1 recovery gap.** Sprint 1 has one bootstrap administrator, and staff provisioning and the §4.9 correction are out of scope. If the wrong person binds the bootstrap email (AR-1), BR-AUTH-64 blocks deactivating them and no other administrator exists. Recovery would need a technical-operator procedure.
- **Test:** INV-05, plus a mixed test of role removal racing deactivation.

### FND-32: ERD1 leaves actors that are not DMS accounts undefined

- **HIGH-RISK DESIGN GAP · P2 · MEDIUM** · Raised from P3.
- **Diagram:** D-14 §1 common columns `created_by` and `updated_by` (type, nullability and FK unstated); `account_role.assigned_by` FK; `audit_event.actor_type` and `actor_account_id` (no CHECK).
- **Source:** BR-AUTH-47, 86, 96; DEC §4.5 ("audited as created by `SEED`").
- **Problem:**
  - The bootstrap account and its role, seeded accounts and migration-inserted roles have no account actor, so a NOT NULL FK would force fake self-references.
  - `IDENTITY_BINDING_DECLINED` (DEC §4.1) is performed by an unauthenticated person. Attributing it to the account would pollute the DEC §4.9 step 4 review, which filters by `actor_account_id`.
- **Correction:**
  - Make actor columns nullable, with an actor type.
  - Add a CHECK: a non-null account id exactly when `actor_type = USER`.
  - Record declines as `actor_type = SYSTEM` with the attempted account as the target.

### FND-33: ERD1 creates ROOM_ASSIGNMENT before the allocation specification exists

- **OPEN POLICY/CONTRACT · P2 · MEDIUM** · Sprint 2 coupling.
- **Diagram:** D-14 ROOM_ASSIGNMENT (status names, nullable `expected_end_date`).
- **Source:** ROOM §4 ("Fine-grained accommodation allocation, cancellation, no-show and open-ended assignment-period behavior" unresolved); DEC Q-15, BQ-07.
- **Defender view:** the table is needed now for BR-RM-06 and the dashboard, and migrations are additive.
- **Correction:** mark the columns ASSUMED and add no Sprint 1 write path.
- **Test:** none of the Sprint 1 APIs write `room_assignment`.

### FND-34: ERD1 departs from ARCHOV §3 representative mapping (A-1, A-3)

- **OPEN POLICY/CONTRACT · P3 · MEDIUM**
- `student` is keyed by `account_id`, not by `student_id`.
- There are no `PERMISSION` or `ROLE_PERMISSION` tables.
- **Defender view:** ARCHOV calls the mapping "representative".
- **Correction:** confirm both with the team before the first changeset.

### FND-35: BR-AUTH-84's "verified SSO identity at provisioning" conflicts with binding at first sign-in

- **OPEN POLICY/CONTRACT · P2 · MEDIUM**
- **Source:** AUTH §8.5 BR-AUTH-84; §4.6 BR-AUTH-42; §9.9 BR-AUTH-92, against DEC Q-02, Q-04, BQ-01 and accepted risk AR-1.
- **Correction:** the BA amends the BR wording, or records an explicit exception, so the spec and implementation do not diverge silently.

### FND-36: The D-08 notes cell applied one effective-date rule to every `effective_from`

- **CONFIRMED CONTRADICTION (historical) · P2 · MEDIUM** · Confidence is MEDIUM because the file was deleted and only the recorded parse remains.
- **Diagram:** D-08 cell id `notes`: "effective_from là ngày 1 của tháng hợp lệ kế tiếp, sau tháng xa nhất đã sinh hoá đơn (BR-RT-06, BR-RT-32, BR-RM-45, BR-RM-55)", covering RENT_PRICE and TYPE_ASSOCIATION.
- **Source:** ROOM §2.6 BR-RT-07 ("initial rent price effective on its creation date"); §2.1 PR-RT-02 step 5.
- **Correction:** no action, since the file is gone. Its lesson is carried into FND-27.

### FND-37: A session can be created for an account deactivated during sign-in

- **HIGH-RISK DESIGN GAP · P1 · HIGH** · Security; found by the independent check.
- **Design:** DEC §4.1 "Per-request check" rejects only sessions that are "revoked or idle". The sign-in and BQ-16 confirmation flow reads the account before creating `dms_session`. D-14 `dms_session`, `user_account`.
- **Source:** AUTH §5.5 BR-AUTH-26, 27; §2.5 BR-AUTH-03; §3.5 (no absolute session lifetime; GAP-AUTH-06).
- **Counterexample:**
  1. The callback, or the confirmation POST minutes later, reads the account as Active.
  2. An administrator's deactivation commits and revokes every existing session.
  3. The callback inserts a new session.
  - The session lives indefinitely on an Inactive account. A role change in Sprint 2 has the same gap.
- **Correction:** do both of these.
  - The per-request check also verifies `user_account.is_active`: one join on the same lookup.
  - Session creation re-reads the account under `FOR SHARE`, and deactivation updates the account row before revoking.
- **Test:** pause sign-in after the account read, deactivate, resume, then call an API. Expect 401.
- **Impact:** WBS 1.06; PR-AUTH-01, 04; BR-AUTH-03, 26, 27.

### FND-38: Optimistic `version` on session and token tables can undo revocation and bypass reuse detection

- **HIGH-RISK DESIGN GAP · P1 · MEDIUM** · Physical-implementation risk; found by the independent check.
- **Design:** ERD1 §1 gives `version` to every mutable table, including `dms_session` and `refresh_token`. DEC §4.1 Refresh row.
- **Source:** BR-AUTH-14, 26; DEC Q-03 (rotation with reuse detection).
- **Counterexamples:**
  - **Revocation undone.**
    1. A request loads its session.
    2. An administrator revokes the account's sessions with a bulk JPQL update. A bulk update does not increment `version`.
    3. The request then flushes its `last_activity_at` change, rewriting every column. `revoked_at` returns to null.
  - **Reuse detection bypassed.** Two parallel refreshes both read `rotated_at` as null and both rotate.
  - Medium confidence: this depends on how the implementation is written.
- **Correction:** no `@Version` on these two tables. Use single-column conditional updates (`… WHERE revoked_at IS NULL`, `… WHERE rotated_at IS NULL`) and check the affected row count.
- **Test:** interleave a revoke with an activity update; run two parallel refreshes with the same token.
- **Impact:** WBS 1.06; PR-AUTH-02, 04.

### FND-39: Audit rows for rejected operations are lost on rollback

- **HIGH-RISK DESIGN GAP · P2 · MEDIUM**
- **Design:** D-14 `audit_event.outcome = REJECTED`; no transaction policy stated.
- **Source:** ROOM BR-RT-10 ("Rejected deactivations with pending incoming reassignments must also be audited"); PR-RT-05 step 5; AUTH BR-AUTH-86 (attempted repeat initialisation).
- **Counterexample:** the use case writes the REJECTED event and then throws, so the event rolls back with everything else.
- **Correction:** write rejection audit events in an independent transaction.
- **Test:** a rejected bootstrap repeat leaves one REJECTED row. In Sprint 2, a rejected type deactivation does too.

### FND-40: A text floor label has no defined numeric comparison

- **HIGH-RISK DESIGN GAP · P2 · HIGH** · Physical risk; this review's own earlier choice of domain-only validation is reversed.
- **Design:** D-14 `room.floor varchar` with no CHECK; DEC §4.4 ("`floor_count` cannot drop below the highest numbered floor that has a room").
- **Source:** DEC BQ-06e, BQ-13.
- **Counterexample:**
  - `MAX(floor)` over text ranks `'9'` above `'10'`. With rooms on floors 9 and 10, reducing `floor_count` to 9 passes.
  - `'01'` and `'1'` are both accepted.
- **Correction:** add a CHECK that the label is a canonical positive integer string, and compare after casting to an integer. Relaxing it for basements later is an additive migration.
- **Test:** INV-19, with floors `9`, `10` and `01`.

### FND-41: Sprint 2 check-then-insert invariants need explicit row locks

- **HIGH-RISK DESIGN GAP · P2 · HIGH** · Sprint 2.
- **Source:**
  - BR-RT-17 and BR-RM-54: one pending change.
  - BR-RT-23: no type deactivation while an incoming reassignment is pending.
  - BR-AUTH-56: at least one role.
- **Problem:** `UNIQUE (…, effective_from)` catches only same-date duplicates, and no partial index can reference "today".
- **Counterexamples:**
  - Two reassignments computed for 2027-01 and 2027-02 both commit.
  - Two administrators concurrently remove a staff member's two roles, leaving none.
- **Correction:** lock the `room_type`, `room` or `user_account` row before each check-then-insert, and document this in ERD1 §7.

### FND-42: Several invariants are application-only, and immutable fields may be silently ignored

- **NOTATIONAL AMBIGUITY · P3 · MEDIUM**
- **Application-only invariants:**
  - every room has an initial association;
  - every type has v1 and an initial rent;
  - every Student account has a `student` row (BR-AUTH-138);
  - later rent and association rows start on day 1 of a month (BR-RT-06, BR-RM-45).
- **Ignore versus reject:**
  - "No update path" for `building_id` and `floor` must *reject* the request, as PR-RM-02's alternative flows require ("Reject the update").
  - JPA `updatable = false` would silently ignore the change.
- **Correction:** state these in ERD1 §7 and cover them with tests.

### FND-43: `account_identity` status semantics are incomplete

- **NOTATIONAL AMBIGUITY · P3 · MEDIUM**
- **Problems:**
  - An ACTIVE row may still carry `unbound_at`.
  - REVOKED and BLOCKED are not distinguished in writing.
  - The "BLOCKED never rebinds" rule is application-only, so it must be checked on both the (`iss`, `sub`) path and the email-match path.
- **Correction:** add a CHECK that ACTIVE rows have no unbound data, and define each status in ERD1.

## 7 False-positive retractions (Pass B)

| ID | Hypothesis | Verdict and evidence |
| --- | --- | --- |
| R-01 | AUDIT_EVENT requires a single mandatory USER_ACCOUNT actor | **False in every diagram.** D-03: the `actor` and `subject` edges show \|o (zero or one) at USER_ACCOUNT, verified in a crop. D-06 (historical): the `performs` edges were plain lines, meaning partial participation per its legend. ERD1: `actor_account_id` is nullable, with `actor_type` covering SYSTEM, SEED and BOOTSTRAP. The events that genuinely lack a DMS actor are bootstrap and repeat attempts (BR-AUTH-86). No BR requires auditing failed sign-ins. |
| R-02 | Overview diagrams omit attributes | **Intentional.** D-07's subtitle reads "Chỉ thể hiện thuộc tính khoá và trạng thái…". ERD1 §3 says the overview is attribute-free by design. |
| R-03 | D-08 `ROOM.bed_capacity` and `monthly_rent` are stored overrides | **False.** Cells `ROOM_bed_capacity` and `ROOM_monthly_rent` use `dashed=1` ellipses, which the legend cell `lg_a3` defines as "derived"; the notes cell also calls them derived. They remain a translation hazard (01-diagram-to-schema-risks §3). |
| R-04 | D-08's FLOOR partial key is wrong | **False as notation.** FLOOR used `shape=ext;double=1` (weak entity) with an identifying double rhombus `has_floor`, which is correct Chen. Building scope belongs to physical design. The table is superseded by DEC BQ-06e. |
| R-05 | D-03 TOKEN_SESSION cannot implement a sliding 30-minute inactivity limit (no `last_activity_at`) | **False.** `expires_at` can slide on each meaningful activity. |
| R-06 | D-13 misuses a provider token | See FND-26. |
| R-07 | Room-type deactivation racing room creation produces a room on an Inactive type (this review's own earlier claim in FND-28) | **Benign.** The interleaving equals "create, then deactivate", which BR-RT-22 allows ("Deactivation may occur despite existing room associations"), provided the initial association is dated on the creation day. Found by the independent check. |

## 8 Unknowns, missing evidence and traceability

- **Deleted diagrams.** D-06–D-08 cannot be re-inspected, and their visual layout was never verified.
- **Missing rule texts.** BR-AUTH-147–149, 151–153 and 162–174 are cited in AUTH §10.4 but defined nowhere (the BA is reviewing them).
- **Missing registers.** The decision registers (DMS 1–8, RT-01–27, TD-001–025) are absent, so their contents are UNVERIFIED.
- **Traceability v3.**
  - `docs/traceability/TRACEABILITY_CONTRACT.md` and `tools/traceability/` exist at the repository root (untracked).
  - `docs/traceability/registry.json` **does not exist**, and no `specs/` feature exists. All US and AC IDs are therefore **TO-BE-LINKED**, to be backfilled by 00C and `/speckit-specify`.
  - **Layout conflict.** `trace.py` requires every `source_refs.path` to start with `docs/`, but the original BA sources are under `backend/docs/`. Either run `trace.py --root backend`, with the registry under `backend/docs/traceability/`, or relocate the traceability files. This needs a decision before 00C.
  - **Missing pack files.** The contract cites `templates/traceability-registry.schema.json` and `templates/registry.template.json`, which are absent. Its test command path `tools/traceability/tests` does not match the actual nested `tools/traceability/traceability/tests/`.
- **Independence.** ERD1 and DEC were produced by the same AI that reviews them here. §5 records an independent check, but a human review is still required.
- **Open questions the sources do not answer:**
  - May a room in an Inactive building leave Inactive? ROOM §1.3 allows Inactive → UnderMaintenance with no condition, while DEC BQ-06b requires every room to be Inactive at the moment of deactivation.
  - Which rent applies to the partial month in which a type or room is created? ROOM §4 leaves Finance partial-month rules open.
  - What is the technical-operator recovery for a wrongly bound bootstrap administrator in Sprint 1 (FND-31)?

## 9 Correct design choices to keep

| Choice | Diagram | Evidence |
| --- | --- | --- |
| Capacity and rent derived, never stored on ROOM | D-05, D-08 (historical), ERD1 | BR-RM-39; BR-RT-09, 11 |
| A room-type association carries the capacity version, with a composite FK so the version belongs to the type | D-08 (historical), ERD1 | ROOM §2 intro; BR-RM-56; BR-RT-19 |
| Insert-only capacity versions and rent rows | ERD1 | BR-RT-05, 17, 30 |
| Optional audit actor with an actor type | D-03, ERD1 | BR-AUTH-86 (technical-operator bootstrap) |
| Identity binding history with partial unique keys | ERD1 | BR-AUTH-05, 72, 154–157; DEC BQ-16 |
| Classification enforced by composite FKs | ERD1 | BR-AUTH-53, 61 |
| Session record with server-side revocation | D-03 (`auth_version`, TOKEN_SESSION), ERD1 | BR-AUTH-12–31 |
| The DMS JWT, not the Google token, authorises APIs | D-09, D-11, D-12 | APISPEC TD-021 |
| Soft delete limited to BUILDING, with partial unique indexes | ERD1 | DEC BQ-12, BQ-17 |

## 10 Coverage score, top five and gate

**Coverage.**

- Artifacts present in the repository: 14 (D-01–D-05, D-09–D-14). All 14 were inspected visually.
- Every artifact that has a structural form (the Mermaid sources of D-09–D-12 and the 4 blocks of D-14) was also parsed and rendered without errors.
- Raster images D-01–D-05 and D-13 have no source, so structural inspection is not applicable.
- Including the 3 deleted `.drawio` files, **14 of 17 artifacts are fully verifiable (82%)**. D-06–D-08 are structural-historical only, with **VISUAL NOT VERIFIED**, because the user deleted them before this review.

**Top five, by priority:**

1. **Legacy PNG ERDs (D-03, D-04, D-05) must not be used as a schema source** (FND-01, 02, 03, 06, 15: P1 contradictions with owner-endorsed rules).
2. **Session security races** in the DEC §4.1 and ERD1 design (FND-37, 38, P1): check `is_active` on every request, do not use optimistic `version` on session and token tables, and use conditional single-column updates.
3. **Missing lock protocol in ERD1** for capacity revision, building changes and last-administrator paths (FND-28, 29 at P1; FND-31, 41). The lock rules must also state READ COMMITTED isolation.
4. **ERD1 specification gaps:**
   - the future-reservation query (FND-30);
   - the initial association date and business-date provider (FND-27);
   - numeric floor comparison (FND-40);
   - rejected-operation audit (FND-39);
   - non-account actors (FND-32).
5. **Out-of-date or wrong reference diagrams:**
   - sign-in sequences (FND-25);
   - BR-AUTH-84 wording (FND-35);
   - context and architecture images that misname the IdP and misassign room configuration (FND-18, 19).

**Gate recommendation: ACCEPT WITH CONDITIONS.** This applies to ERD v1 as the Sprint 1 schema baseline, and to proceeding with the platform foundation. It is not owner approval. The conditions:

| # | Condition | Findings |
| --- | --- | --- |
| C1 | Amend the ERD1 and DEC §4.1 text before the first business changeset: lock protocol and isolation level; future-reservation query; initial association date; numeric floor CHECK; actor model and CHECK; rejected-audit transaction; no `version` on session and token tables; per-request `is_active` check; identity status CHECK | FND-27–32, 37–43 |
| C2 | Team or BA confirms assumptions A-1 to A-6 before the first business changeset | FND-34 |
| C3 | Mark the legacy PNG ERDs as historical, not a schema source | FND-01–17 |
| C4 | Write the PR-AUTH-01 feature sequence and get the BA to settle the BR-AUTH-84 wording before sign-in work | FND-25, FND-35 |
| C5 | Decide the traceability registry location before 00C | §8 |
| C6 | A human reviewer checks FND-28–43, which come from AI self-review plus same-family independent review | §5 |

Legacy diagrams D-03–D-05 and D-01–D-02 on their own would be **REJECT PENDING DESIGN DECISIONS** as implementation references.

## 11 Post-review resolution (2026-11-21)

Condition C1 was applied in three commits on branch `docs/sprint1-preflight`:

| Commit | Content |
| --- | --- |
| `fc34e4b` | ERD v1 revision 2 |
| `52928bb` | 01-ba-decisions §4.1 session design |
| `b1a889c` | ERD v1 revision 2.1, fixing issues found when revision 2 was re-checked |

The same independent subagent that ran §5 re-checked revision 2; its report was verified here before use. **None of this is human approval.** Condition C6 remains open, and revision 2.1 has not itself been re-checked independently.

The re-check report numbered its findings F1–F11. The second column maps them to this audit's FND IDs.

| Finding | Re-check of revision 2 | Revision 2.1 action | Status now |
| --- | --- | --- | --- |
| FND-27 initial association date | Resolved (F11, part) | — | Addressed in text |
| FND-28 capacity-revision race | **Resolved** (F1): `room_type` FOR UPDATE against FOR SHARE, with a re-read | — | Addressed in text |
| FND-29 building races | **Partial** (F2): delete, deactivate and `floor_count` races closed; the PR-RM-03 building lock checks nothing (N2) | The PR-RM-03 building check is made conditional on OQ-1 | Waiting for the BA (OQ-1) |
| FND-30 Inactive check | **Resolved** (F3). The predicate is deliberately stricter than BR-RM-06 (no-show ALLOCATED rows block). | Strictness documented in ERD1 §8 | Addressed; Sprint 2 item (cancellation and no-show) |
| FND-31 last administrator | **Partial** (F8): lock order, READ COMMITTED and a fresh count are stated; no Sprint 1 recovery if the single administrator is wrongly bound | Recorded as OQ-3 | Waiting for the BA (OQ-3) |
| FND-32 non-account actors | **Resolved** (F10) | Documented that `SYSTEM` also covers declines by unauthenticated people | Addressed |
| FND-37 sign-in against deactivation | **Resolved** (F4). The per-request `is_active` check alone would not suffice, because a reactivated account would revive the race-created session; both mechanisms are needed. | — | Addressed |
| FND-38 optimistic version on session and token tables | **Resolved** (F5) | Refresh now checks the session first; logout and revoke also mark refresh tokens; refreshes are single-flight (N4) | Addressed |
| FND-39 rejected-audit rollback | **Resolved** (F6). A nested transaction could exhaust the connection pool (N4). | REJECTED rows are written after the rollback, not nested | Addressed |
| FND-40 floor comparison | **Resolved** (F7) | — | Addressed |
| FND-41 Sprint 2 lock rules | **Resolved** (F9) | — | Addressed |
| FND-42 application-only invariants | **Partial** (F11): partial-month rent is undecided | Recorded as OQ-2 | Waiting for the BA (OQ-2, Sprint 2) |
| FND-43 identity status | **Partial** (N3): REVOKED had no approved procedure | REVOKED marked reserved and unused | Addressed |
| N1 bootstrap insert order (new) | Found in revision 2: the foreign key fails if `system_bootstrap` is inserted first | The account is inserted first | Addressed |

**Open questions for the BA** (also in ERD1 §12):

- **OQ-1.** May a room in an Inactive building leave Inactive?
- **OQ-2.** Which rent applies to a creation-month partial period?
- **OQ-3.** What is the Sprint 1 recovery if the single bootstrap administrator is wrongly bound?

**C1 status:** addressed in text, except the parts waiting on OQ-1 and OQ-3. Conditions C2–C6 are unchanged.

## 12 S1-F05 occupancy and free-capacity report

**2026-11-21 · Affected production work BLOCKED.** The F05 counter-review and decisions files were absent in the active checkout. The repository contains the audit method above and no standalone audit-prompt pack. This pass applied the feature's ERD challenge and the prosecutor/defender checks. The [inventory](00-source-inventory.md) identifies the original [room ERD (D-04)](../../ba/ERD/ERD_room_management.png) and [dormitory ERD (D-05)](../../ba/ERD/erd_dormitory_hust.png). Both PNGs were inspected visually. They have no editable structure in the checkout. ERD1 §§3, 5, 8 and 11 were checked against their Mermaid relationships and accompanying text.

| Finding | Evidence and counterexample | Disposition |
| --- | --- | --- |
| FND-01/02/15 (legacy P1), FND-16 | D-04 puts capacity on ROOM. D-05 shows capacity versions, yet its room/type edge does not select a version for each effective interval. Two continuing reservations leave one free bed before a change from three beds to four and two free beds after it. Using the latest version for both periods rewrites history. | C3 retires these drawings as physical schema sources. ROOM §2.7, BR-RM-39/56 and BR-RT-11/19 govern the report. Retain FND-16 as a partial repeated-stay dependency. WBS 1.04/1.08 and DEC Q-06 supply no individual BED or active-bed index. |
| FND-03 (legacy P1), FND-30/33 | D-04 shows assigned/ended timestamps without status. D-05 gives the assignment a period and status, with no transition history. In an Available two-bed room with one current Allocated stay and one CheckedIn stay, reserved = 2, physical = 1 and free = 0. A future stay enters the count when it becomes effective. | Use ROOM §1, BR-RM-01/40/52 and CHARTER §§6.3.2–3. The F04 deactivation guard also considers outstanding future stays. Its answer cannot supply a current report. The read-only table exception A7 covers Sprint 1 reads. The source of production assignment history remains a dependency. |
| **F05-TIME · P1 OPEN** | ROOM §1 excludes an end before a new start. The feature requires coincident effective end/start to be nonoverlapping. ERD1 §8 counts the expected end day. For a same-day handover the last occupied business date alone cannot tell which student was present at the handover. A terminal status today cannot reconstruct yesterday's occupancy on its own. | **BLOCKED** for a production time mapping, period or historical reads. Q-07/Q-17/BQ-07 settle open/refresh, business today and the configured timezone. BA and accommodation must reconcile expected and actual ends, cancellation and status history. |
| **F05-SCOPE · P1 OPEN** | MATRIX leaves shared room-list/detail reads and record filters open. DEC §§4.2 and 4.7 name intended readers, including Housing Manager and Accommodation Staff for the dashboard. A building B total can disclose B's occupancy to a reader scoped to A even if B's individual rooms are hidden. | **BLOCKED** for positive staff exposure until the operation and its record scope have human approval. Apply scope before filtering or totalling. Separate directory, dashboard and student own-room access. |

The [counter-review](02-independent-counter-review.md) checks these findings against existing human approvals. The [decision register](03-design-decisions.md) identifies what can be specified independently and what evidence would release each block. WBS 2.05 writers and PostgreSQL contention tests remain deferred.
