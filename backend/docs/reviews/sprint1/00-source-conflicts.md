# Sprint 1 pre-flight: source conflicts and authority

> Historical Sprint 1 conflict audit. The [Sprint 2 reconciliation](../sprint2/00-source-reconciliation.md) records later resolutions for profile-review ownership, recovery, ranking overrides, immediate allocation, checkout clearance and Finance scope. Preserve the older decisions below as dated evidence.

**Type:** Read-only audit output. Prepared 2026-11-19. Source IDs (SRC-xx) and diagram IDs (D-xx) refer to the [source inventory](00-source-inventory.md).

## 0 How authority is decided

1. **T1, owner-confirmed reconciliation** (SRC-02 §Confirmed decisions, SRC-03) is stronger than earlier workbook proposals and stronger than the backlog wording.
2. **T2, detailed current BA rules** (Room v0.4, corrected Auth v0.3, Charter v0.4) govern business behaviour. All three are marked *Draft*. SRC-02 states: "The source specifications remain drafts. Confirmed choices above resolve the listed discrepancies without implying approval of every source detail."
3. **T3, architecture and API conventions** govern technology, but not business rules.
4. **T4, the Sprint CSV**, sets desired scope. It does not silently override T1 or T2.
5. **T5 to T7**: the workbook, the exemplar and the diagrams carry no authority where they contradict T1 or T2. The diagrams are not judged here.

Status values used below:

- **RESOLVED:** a stronger source decides the question.
- **DISPUTED:** sources compete and authority cannot be established. No approval is assumed.
- **OPEN:** no source decides the question.
- **DEFERRED:** the owner explicitly postponed it.

## 1 Authority matrix, by decision

| ID | Decision | Competing claims (source → claim) | Governing source and reasoning | Status | Question |
| --- | --- | --- | --- | --- | --- |
| DEC-01 | Authentication method | SRC-01 WBS 1.06 → "Login, change password"; AC "Passwords hashed". SRC-06 §1.2 → out of scope: "Local username/password authentication"; BR-AUTH-78/79. | T1 + T2: SRC-02 confirms Google OIDC plus DMS JWT, and SRC-06 excludes local passwords. The backlog cannot override them. | **RESOLVED** (SSO only). The backlog wording is obsolete and needs a formal amendment. | Q-01 |
| DEC-02 | Identity provider | SRC-06 → "university SSO"; GAP-AUTH-01 → "Use Google SSO for now as proof of concept … Status: Open". D-01 and D-02 → "HUST SSO". SRC-15 H3 → "HUST Central SSO". SRC-02 → "Google OpenID Connect … Provider selection is settled." | T1 (SRC-02, 2026-11-11) postdates SRC-06 (07/11). Whether HUST users have Google accounts in a university domain is **UNVERIFIED**. | **RESOLVED** (Google OIDC). Domain restriction is **OPEN**. | Q-02 |
| DEC-03 | How a provisioned account links to a Google identity | SRC-08 §8.1 step 4 → link by (`iss`, `sub`); "Email alone is not the permanent association key". SRC-06 PR-AUTH-03/08 → the administrator supplies a "verified" SSO identity before first login. GAP-AUTH-02 → the mechanism is "unspecified … Open". D-03 → `sso_tenant_id`; D-06 → `sso_provider`, `sso_subject`. | No source says how an administrator learns a user's Google `sub` before that user's first sign-in. | **OPEN** | Q-02 |
| DEC-04 | Automatic account creation on SSO | None compete. SRC-06 BR-AUTH-87–89; SRC-02. | T1 + T2 | **RESOLVED** (never) | — |
| DEC-05 | Credential for protected APIs | SRC-08 TD-021 → DMS-signed JWT. SRC-02 confirms. | T1 + T3 | **RESOLVED** | — |
| DEC-06 | Session policy | SRC-06 BR-AUTH-16–24, 26, 31: 30-minute inactivity, several concurrent sessions, logout ends only the current session, deactivation and role change end all sessions. SRC-02: "Existing explicit Auth business policies, including logout and session invalidation, still apply." | T2, reaffirmed by T1. GAP-AUTH-06: "Accepted provisional policy; security review required." | **RESOLVED** (business rule) | — |
| DEC-07 | Token delivery, storage, refresh, revocation and inactivity mechanism; CSRF and CORS | SRC-08 §8 lists these as "Open and security-critical before coding authentication". D-03 → TOKEN_SESSION, REFRESH_TOKEN, `auth_version`. D-06 → DMS_SESSION.`last_activity_at`, with REFRESH_TOKEN marked provisional. | SRC-02 defers them: "Envelope fields, token delivery/storage, revocation mechanisms, CORS, tracing, and endpoint contracts are deferred". | **DEFERRED** | Q-03 |
| DEC-08 | Staff role separation | SRC-15 E2 → "Housing Manager / Accommodation Staff (ROLE_HOUSING_MANAGER)". SRC-01 → "Administrator manages … buildings, rooms, beds and occupancy". D-01 → Accommodation Staff "Manages buildings, rooms and beds", with no Housing Manager actor. SRC-03 → separate roles; "System Administrator does not automatically inherit housing or accommodation privileges." | T1 (SRC-02, SRC-03), consistent with T2 (Charter ST-01/ST-03) and T3 (SRC-12: "System Administrator is not an implicit superuser"). | **RESOLVED** | — |
| DEC-09 | Where roles come from | SRC-15 H3 → "Spring Security maps SSO claims to internal roles". SRC-15 H5 → "Primary identity attributes synced from HUST SSO". SRC-06 PR-AUTH-01 step 11 → DMS reads the account's assigned roles; BR-AUTH-02/03. SRC-10 → "Never infer staff roles from arbitrary provider claims." | T2 + T3 over T5 | **RESOLVED** (local role assignments only) | — |
| DEC-10 | Who manages buildings and floors, and how | SRC-07 §5.1 → "Housing Managers administer dormitory buildings, floors…". SRC-15 A6 → combined role has CRUD. SRC-05 → only a precondition, "The target building, floor … already exist". SRC-03 → silent. | T2 (Charter) names Housing Manager, but there is no process, attribute list, uniqueness rule or lifecycle. | **OPEN** | Q-08 |
| DEC-11 | Route prefix | SRC-15 → `/api/v1/...`. SRC-08 TD-016 → `/api`, with "No `/v1` prefix". SRC-02 → "Follow `/api`." | T1 + T3 | **RESOLVED** (`/api`) | — |
| DEC-12 | Response, status and pagination conventions | SRC-08 §4–7. SRC-12 → use 400, "Do not import … 422". | T3. Field semantics: "open until the shared DTO contract is frozen". | **RESOLVED** (style). DTO fields are **OPEN**. | Q-16 |
| DEC-13 | Permanent deletion | SRC-01 1.07 → "CRUD". SRC-15 A10 → "Soft Delete Room Record \| DELETE /api/v1/rooms/{id}", with Housing Manager "Delete". SRC-06 BR-AUTH-68; SRC-05 BR-RM-13, BR-RT-27; SRC-08 §12 → "Do not infer … that a physical delete is valid for rooms or students." | T2 + T3 | **RESOLVED** (no hard delete of accounts, rooms or room types) | — |
| DEC-14 | What "archive" means for a student | SRC-01 1.07 → "archive keeps history". No BA source defines "archive". The candidate is PR-AUTH-04 deactivation (BR-AUTH-28, 69, 70). | No source maps the term. | **DISPUTED** | Q-09 |
| DEC-15 | Student profile edit, search and attributes | SRC-01 1.07 → "Create/edit/search". SRC-06 §10.4 → field-level rights, with workflows "defined separately" (GAP-AUTH-07). Attribute lists differ: SRC-06 §9.3 enrollment *status*; D-03 `enrollment_year`; D-05 gender, dob, address; D-06 `enrollment_status`. | The T2 field-rights table is usable. The search and edit workflows are absent. BR-AUTH-147–174 are not defined anywhere (**UNVERIFIED**). | **OPEN** (workflow); **DISPUTED** (attribute set) | Q-10 |
| DEC-16 | Source of room capacity and rent | SRC-15 A4/A5 → bed count and rent on the room. D-04 → ROOM.`capacity`, `rent_price`. SRC-08 §6 → "Room capacity must be positive. Rent price is required…". SRC-09 §6 → "valid capacity/rent constraints". SRC-05 BR-RM-39, BR-RT-09/11 → derived from the room type. | T1: SRC-02 says "Rooms have no capacity or rent overrides". | **RESOLVED** (derived from room-type versions) | — |
| DEC-17 | Scope of room-number uniqueness | SRC-15 A4 → "per Building/Floor". SRC-09 §6 → "(for instance, room number per floor)" with "Do not infer…". SRC-05 BR-RM-03 → per building. SRC-10 → "per building under BR-RM-03". | T2 + T3 | **RESOLVED** (per building) | — |
| DEC-18 | BED as a stored entity | SRC-01 1.04 → "Building, Room, Bed, Residency mapped". SRC-01 1.08 → "beds". SRC-15 A13 → `GET /api/v1/rooms/{id}/beds` (cites retired BR-RM-07). D-01 → "beds". SRC-05, SRC-07 §6.2 and all ERDs (D-03–D-08) → no Bed entity; a bed is a capacity unit ("one bed is reserved"). | T4 and T5 want it; T2 never defines it; T1 is silent. | **DISPUTED** | Q-06 |
| DEC-19 | Reservations against physical occupancy | SRC-15 A6 → "Cannot set to Inactive if active resident count > 0". SRC-09 §7 → "checks active occupancy against capacity". SRC-05 → capacity-reserving = Allocated + CheckedIn, including future periods; "Physical occupancy counts CheckedIn assignments only." SRC-03 → "Available does not guarantee an unreserved bed." | T1 + T2 for capacity rules. The CSV's "free-bed counts" metric is undefined. | **RESOLVED** (rule). Dashboard metric **OPEN**. | Q-07 |
| DEC-20 | "One active bed per student enforced by DB constraint" | SRC-01 1.04 AC. SRC-07 §6.3.2 → "A student cannot have overlapping Allocated or CheckedIn room assignments for the same period." SRC-05 §4 → allocation details unresolved. | The intent is supported by T2. The mechanism and the allocation process are unspecified. | **OPEN** | Q-06, Q-15 |
| DEC-21 | Effective date of rent changes and room-type reassignments | SRC-15 A9 → "takes effect on the 1st day of the following billing month". SRC-05 BR-RT-15/16/32, BR-RM-44/45/55 → first eligible month after the latest already-generated obligation, paid or unpaid. | T1 (SRC-02 §Room and pricing conflict). It cannot be exercised until payment obligations exist (CSV WBS 2.06, Sprint 2). | **RESOLVED** (rule), **gated** (data) | Q-11 |
| DEC-22 | Pending schedule replacement | SRC-15 A9 → "Submitting a new schedule overwrites any pending future price change." SRC-05 BR-RT-17, BR-RM-54 → reject; immutable. | T1 (SRC-02 worked example: a second submission "is rejected while the first is pending") | **RESOLVED** (reject) | — |
| DEC-23 | Billing-month timezone | SRC-12 → "The billing timezone itself remains an open project decision." | — | **OPEN** | Q-17 |
| DEC-24 | Room status → Available without maintenance data | SRC-05 BR-RM-50/51 require completion of blocking maintenance. Maintenance is not in Sprint 1. D-08 adds MAINTENANCE_REQUEST.`is_blocking`. | The rule is fixed (T2); its data source does not exist in Sprint 1. | **OPEN** | Q-12 |
| DEC-25 | Check-in to a room that is not Available | SRC-07 §6.3.3 → "A student cannot check in to a room that is no longer Available." SRC-05 BR-RM-08/09 keep existing assignments when a room is UnderMaintenance; BR-RM-52 says "subject to room check-in rules", which are not defined. | Two T2 drafts are not explicitly reconciled. | **DISPUTED** | Q-15 |
| DEC-26 | Rent value type | SRC-05 BR-RT-02 → "positive integer". D-04 → `rent_price decimal`. SRC-01 2.02 → "decimal money defined". | T2 fixes validation. Storage type is a design choice. | **RESOLVED** (positive integer). Storage **OPEN** (minor). | — |
| DEC-27 | ERD baseline | D-03–D-05: manifest-listed; deleted in the working tree at preparation time, since restored. D-06–D-08: untracked, titled "(Auth v0.3)" and "(Room v0.4)", not in the manifest, no approval record; since deleted by the user. SRC-10 → "Do not generate tables from preliminary ERD images without reconciling current process rules." | No ERD is approved. The only remaining set (D-03–D-05) contains conflicts with T1 rules already recorded (CF-08, CF-17). | **OPEN** | Q-14 |
| DEC-28 | Module inventory | SRC-09 §2 → seven candidate modules, "not approved final inventory". D-02 and SRC-15 → six modules ("6 module trong backend"). SRC-10 → "still preliminary". | T3 says it is preliminary. | **OPEN** | — |
| DEC-29 | Stack and tooling | SRC-10: Java 21, Spring Boot 3.5, PostgreSQL, Liquibase, Hibernate validate. SRC-12: Spotless with Google Java Format, Testcontainers (no H2). SRC-08: springdoc (TD-020), `.env` (TD-025). D-02: React + TypeScript frontend. | T3. TD register contents **UNVERIFIED**. The React + TypeScript frontend appears only in D-02. | **RESOLVED** (backend) | — |
| DEC-30 | How OpenAPI is produced | SRC-01 1.03 → "OpenAPI (auth/student/room)" as a design deliverable. SRC-08 TD-020 → code-first springdoc, plus the §12 per-endpoint contract template. | T3 governs technology. These fit together: contract records first, then generated OpenAPI. | **RESOLVED** | — |
| DEC-31 | Initial System Administrator mechanism | SRC-06 PR-AUTH-07 (rules fixed). SRC-06 §13 → "Deployment-time administrator provisioning mechanism" deferred to architecture. D-06 → SYSTEM_BOOTSTRAP. | No decision exists. | **OPEN** | Q-04 |
| DEC-32 | Staff accounts in Sprint 1 | SRC-01 places "admin user management" in WBS 2.03 (Sprint 2). Sprint 1 room operations need Housing Manager accounts. PR-AUTH-03/06 rules are complete in SRC-06. | Scope timing only | **OPEN** | Q-05 |
| DEC-33 | Student bulk import | SRC-01 WBS 2.03 (Sprint 2). GAP-AUTH-05: file schema not finalised. | T4 places it in Sprint 2. | **RESOLVED** (out of Sprint 1); schema **OPEN** | — |
| DEC-34 | Read permissions for rooms, room types and price history | SRC-15 A3 → everyone may read; students "Available only". SRC-03 → "Shared directory, room/type detail, price-history, and audit reads need operation-specific permissions… This matrix does not infer those grants". | T1 explicitly leaves this unresolved. | **OPEN** | Q-13 |
| DEC-35 | Charter alignment with SSO (GAP-AUTH-11) | SRC-06 GAP-AUTH-11 → "Charter update required". SRC-07 §5.1/§5.2 now separate the identity provider (in scope) from the student information system (out of scope). | T2: the Charter v0.4 text resolves it. | **RESOLVED** | — |
| DEC-36 | Allocation, check-in and checkout in Sprint 1 | SRC-01 1.08 → "occupancy" and "Capacity never exceeded". SRC-03 grants them to Accommodation Staff. SRC-05 §4 → "Fine-grained accommodation allocation, cancellation, no-show and open-ended assignment-period behavior" unresolved. SRC-01 2.05 → allocation in Sprint 2. | There is no process specification. | **OPEN** | Q-15 |
| DEC-37 | Implementation status | SRC-10, SRC-11, SRC-13, SRC-14 and SRC-12 describe existing code and CI. The repository has none. | Repository facts override documentation statements. | **RESOLVED** (no code exists) | — |

## 2 Conflict details

### CF-01 Local password and change-password against SSO only (DEC-01)

- SRC-01, row WBS 1.06: "Login, change password and role-based home (SV sees own profile and room)". AC: "Passwords hashed; Student cannot call Admin's APIs or see other students' data; Students see their own profile and room". WBS 2.03 also says "password change works".
- SRC-06 §1.2, out of scope: "Local username/password authentication." §1.7 assumption 5: "DMS does not store university passwords." BR-AUTH-78: "University SSO is DMS's only supported normal authentication method." BR-AUTH-79: "DMS must not provide local-password fallback during SSO outages."
- SRC-02 §Confirmed decisions: "Google OpenID Connect is the identity provider/protocol choice. The backend issues DMS JWTs for protected APIs. Provider selection is settled."
- **Reasoning.** T1 and T2 agree. The CSV's authoring date is unknown and it cites no owner decision, so it cannot overrule them. The "Passwords hashed" AC has nothing to apply to. The other two clauses of the AC ("Student cannot call Admin's APIs…", "own profile and room") remain valid once "Admin" is read as the staff roles (CF-05).

### CF-02 Google OIDC against "university" or "HUST" SSO (DEC-02)

- SRC-06 uses "university SSO" throughout. GAP-AUTH-01 reads: "Use Google SSO for now as proof of concept Status: Open; SA investigation required."
- D-01 is labelled «external system» **HUST SSO**. D-02 is labelled **HUST SSO** External Identity Provider. SRC-15 H3 reads "Federated login via HUST SSO".
- D-09, D-11, D-12, SRC-08 TD-021 and SRC-09 §1/§4 all show Google.
- **Reasoning.** SRC-02 (2026-11-11) is the latest dated statement and closes provider selection. The "university SSO" wording in SRC-06 should be read as "the configured external IdP (Google OIDC)". It is **UNVERIFIED** whether "university" users means a specific HUST Google Workspace domain. That affects hosted-domain checks (Q-02). The diagram labels are passed to the diagram review; no verdict is given here.

### CF-03 Identity linking and pre-provisioning verification (DEC-03)

- SRC-08 §8.1 step 4: "The backend associates Google's stable provider subject (`sub`, with issuer/provider context) with a local `USER_ACCOUNT`. Email alone is not the permanent association key." SRC-08 §8 also lists "Account provisioning, account linking … required in the earlier Microsoft-oriented BA/ERD specifications" as open.
- SRC-06 PR-AUTH-03 precondition: "The intended staff member has a verified university SSO identity". §9.3: the SSO identity is "Verified, unique, immutable after creation". GAP-AUTH-02: "The mechanism through which administrators obtain and verify a user's stable SSO identity before their first login remains unspecified."
- D-03 has `sso_tenant_id` (consistent with the "Microsoft-oriented" note). D-06 drops it.
- **Reasoning.** A Google `sub` is normally unknown until the user's first sign-in, so the "verified identity at provisioning" precondition is not satisfiable as written without a binding rule. The candidates, none of them approved, are:
  - (a) provision by university email, then bind (`iss`, `sub`) on the first sign-in whose verified email matches, after which `sub` is authoritative;
  - (b) obtain `sub` out of band;
  - (c) an invitation flow.

  Option (a) is consistent with "not the *permanent* association key", but it needs owner approval because it decides what "verified" means.

### CF-04 DMS JWT against session inactivity and revocation (DEC-06, DEC-07)

- SRC-06 §3.5: "Each DMS session expires after 30 consecutive minutes of inactivity." "Automatic background requests must not indefinitely extend session validity." "User-initiated logout terminates only the current session." Also BR-AUTH-26 (deactivation invalidates all sessions) and BR-AUTH-31 (role change invalidates all sessions).
- SRC-08 §8: "Refresh-token issuance/storage/rotation, logout, revocation, and behavior after account deactivation or permission changes" are open. "do not assume localStorage, cookies, or any specific transport until selected."
- SRC-10 §HTTP and security: "Resolve token delivery, logout, revocation, timeout, and provider identity verification before coding sign-in." "CSRF remains enabled while browser credential transport is undecided."
- **Reasoning.** The business behaviour is fixed (T2, reaffirmed by T1). A purely stateless JWT cannot meet per-session logout, a sliding 30-minute inactivity limit, or immediate invalidation on deactivation or role change. Some server-side session state is implied, but the owner deferred the mechanism. **Sign-in is gated.** D-03's TOKEN_SESSION/`auth_version` and D-06's DMS_SESSION are candidates for the diagram review, not decisions. What counts as "meaningful authenticated activity" is undefined.

### CF-05 System Administrator, Housing Manager and Accommodation Staff (DEC-08, DEC-09)

- SRC-01: 1.03 AC "Admin/Student permissions defined"; 1.07 "Administrator manages student profiles"; 1.08 "Administrator manages buildings, rooms, beds and occupancy".
- SRC-15 sheet 2, column D: "Housing Manager / Accommodation Staff (ROLE_HOUSING_MANAGER)", with CRUD on rooms, applications and allocation. Column C: ROLE_ADMIN.
- D-01: Accommodation Staff "Manages buildings, rooms and beds; processes applications, allocates rooms, manages residency and assigns maintenance tasks". No Housing Manager actor appears.
- SRC-02: "Housing Manager and Accommodation Staff are separate roles … The workbook's combined role column must not grant both sets of permissions to either role by default."
- SRC-03: Housing Manager alone holds the room and room-type grants; Accommodation Staff alone holds allocation, check-in and checkout. "System Administrator does not automatically inherit housing or accommodation privileges."
- SRC-06 §1.4: five staff roles; System Administrator manages accounts and roles.
- **Reasoning.** T1 governs. In the backlog, "Administrator" maps as follows: student account provisioning → System Administrator (PR-AUTH-08); room and room-type configuration → Housing Manager; allocation and occupancy changes → Accommodation Staff.

### CF-06 `/api` against `/api/v1` (DEC-11)

- SRC-15 column C: `GET /api/v1/rooms` and similar routes.
- SRC-08 §2: "Business route prefix `/api` TD-016"; "Versioning: No `/v1` prefix". SRC-02 §Remaining source notes: "Follow `/api`."
- **Reasoning.** Resolved by T1 and T3. None of the routes in SRC-15 are approved (SRC-08 §12).

### CF-07 Hard delete against archive or deactivation (DEC-13, DEC-14)

- SRC-01 1.07: "(CRUD, search, archive)"; AC: "archive keeps history".
- SRC-15 A10: "Soft Delete Room Record | DELETE /api/v1/rooms/{id} | … Housing Manager: Delete". The same row's note says: "Hard deletion is strictly prohibited … Rooms must be transitioned to Inactive status." The row contradicts itself.
- SRC-06: BR-AUTH-68 ("must not provide permanent account deletion"), BR-AUTH-69 ("Deactivation is the standard method…"), BR-AUTH-70. SRC-05: BR-RM-13 and BR-RT-27.
- **Reasoning.** No hard delete: RESOLVED. "Archive" a student is DISPUTED. The closest defined operation is account deactivation (PR-AUTH-04), but that also blocks sign-in and invalidates sessions, which may not be what "archive" intends.

### CF-08 Room-level capacity and rent against derived room-type versions (DEC-16, DEC-26)

- SRC-15 A4: "Bed Count > 0, Initial Rent Price > 0". A5: "Update Room Physical Info (Room Number, Bed Count)". A8/A9: rent per room under the retired PR-RM-04.
- D-04: ROOM.`capacity int`, ROOM.`rent_price decimal`. SRC-08 §6: "Room capacity must be positive. Rent price is required and greater than zero." SRC-09 §6 step 5: "valid capacity/rent constraints".
- SRC-05 BR-RM-39: "must not store independent bed capacity, rent price, or overrides of either". BR-RT-09, BR-RT-11, BR-RM-47. Retired IDs: "PR-RM-04 → PR-RT-01", "BR-RM-04 → BR-RT-11", "BR-RM-07 → BR-RM-43, BR-RM-56".
- SRC-02: "Rooms have no capacity or rent overrides". SRC-03: "Room create/update payloads must not accept independent capacity or price overrides." D-08 draws them as derived attributes.
- **Reasoning.** Resolved by T1. **Consequence for Sprint 1:** creating a room (PR-RM-01) requires an Active room type with a capacity version and a rent price (PR-RT-02). Room-type creation is therefore a prerequisite, not optional.

### CF-09 BED entity and the one-active-bed constraint (DEC-18, DEC-20)

- SRC-01 1.04 AC: "User, Student, Building, Room, Bed, Residency mapped; one active bed per student enforced by DB constraint". SRC-01 2.05: "unique bed assignments".
- SRC-15 A13: "PR-RM-01 / BR-RM-07 | Query Bed-Level Allocation & Occupancy Status | GET /api/v1/rooms/{id}/beds … (Occupied vs Vacant)". BR-RM-07 is retired in SRC-05 §3.
- SRC-07 §6.2 lists Building, Floor, Room, Room type, Student and Room assignment, with no Bed. SRC-05 counts capacity per room-type version: "one bed is reserved for its assignment period". No ERD (D-03–D-08) has a BED entity.
- **Reasoning.** No T1 or T2 source defines individual beds. A BED table would add identity, per-bed status and assignment rules that no source specifies. "One active bed per student" can be expressed without BED as the SRC-07 §6.3.2 rule (no overlapping Allocated or CheckedIn assignments for one student). How to enforce that is a design choice for later. **DISPUTED; owner decision required.**

### CF-10 Allocated reservations against CheckedIn occupancy (DEC-19)

- SRC-05 §Definitions: "Capacity-reserving assignments: Allocated and CheckedIn … including future reservations … Physical occupancy counts CheckedIn assignments only." BR-RM-01, BR-RM-40, BR-RM-06.
- SRC-15 A5: "New Bed Count cannot be less than current active student assignments". A6: "Cannot set to Inactive if active resident count > 0". Both count residents only and ignore future reservations.
- SRC-09 §7: "checks active occupancy against capacity", and "Details on assignment states … must be reconciled in the subsequent allocation process design."
- SRC-01 1.08 AC: "free-bed counts match DB". SRC-07 §6.3.3 checkout step 5: "occupied-bed count and reserved-bed count are updated."
- **Reasoning.** For capacity and status checks, Room v0.4 governs: count Allocated plus CheckedIn over the overlapping period, including future periods. "Free beds" needs a definition: as of which date or period, and minus reservations or minus physical occupants (Q-07).

### CF-11 Future-effective changes and generated payment obligations (DEC-21, DEC-22, DEC-23)

- SRC-05 BR-RT-15/16/32 and BR-RM-44/45/55: the effective date is the first eligible month after the latest already-generated affected obligation, paid or unpaid, even across gaps (§2.7). BR-RT-17 and BR-RM-54: pending schedules are immutable.
- SRC-15 A9: "Price change takes effect on the 1st day of the following billing month. Submitting a new schedule overwrites any pending future price change."
- SRC-01 schedules obligations ("monthly invoices") in WBS 2.06 (Sprint 2). SRC-12: the billing timezone is an open decision.
- **Reasoning.** The rule is resolved by T1. PR-RT-01 (rent schedule) and PR-RM-05 (reassignment) depend on reading generated obligations and on a billing-month calendar. Neither exists in Sprint 1. Building them against an empty placeholder would mean shipping protections that nothing exercises.

### CF-12 Building and floor management, and room-number scope (DEC-10, DEC-17)

- Building attributes differ by source: SRC-07 §6.2 "Building ID, name, address, number of floors"; D-04 `building_code` UK, `building_name`, `description`; D-05 `name`, `total_floors`; D-08 `building_code`, `building_name`, `address`, `description`.
- Floor: SRC-07 "Floor number, building ID". D-08 draws FLOOR as a weak entity of BUILDING.
- There is no process for create, edit or deactivate, no rules, and no permission entry in SRC-03.
- Room-number uniqueness is resolved per building (DEC-17).

### CF-13 Check-in eligibility and maintenance-dependent transitions (DEC-24, DEC-25)

- SRC-07 §6.3.3: "A student cannot check in to a room that is no longer Available."
- SRC-05 BR-RM-08/09: UnderMaintenance keeps existing assignments. PR-RT-05 postconditions: "check-in still governed by room operational status". The check-in rules themselves are not specified.
- SRC-05 BR-RM-50/51: transitions to Available require that "Maintenance Staff have reported completion". No maintenance data source exists in Sprint 1. SRC-15 A7 proposes `PATCH /api/v1/maintenance/{id}/status`, which is not approved.

### CF-14 Student profile scope and attributes (DEC-15)

- SRC-06 §9.3 required: SSO identity, Student ID, full name, university email. Optional: phone, faculty, academic program, enrollment status. §10.4 field rights: Student may update own phone; System Administrator may correct name and email and update faculty, program and enrollment status. Student ID and SSO identity are immutable (BR-AUTH-154–161).
- SRC-06 §10.4: "Detailed processes for modifying student profiles, searching for students, and displaying profile information will be defined separately."
- Attribute drift: D-03 `enrollment_year`; D-05 `gender`, `dob`, `address`; SRC-07 "contact information". SRC-09 §3: STUDENT primary key = university-issued `student_id`.

### CF-15 Read permissions (DEC-34)

- SRC-15 A3: all roles read the room directory; Student "R - Available only". A8: Student sees current rent only.
- SRC-03 §Permissions still outside this reconciliation: reads "need operation-specific permissions and record filters. This matrix does not infer those grants from a staff title or copy them from the workbook's combined role column."

### CF-16 Integrity of Auth rule IDs

- BR-AUTH-147–149, 151–153 and 162–174 are cited in SRC-06 §10.4 but defined nowhere in the repository (**UNVERIFIED**).
- BR-AUTH-08, 09 and 10 are defined only in SRC-16 (the exemplar), for example "BR-AUTH-09 | Successful SSO authentication does not automatically grant staff or administrator permissions." The corrected spec omits them.
- BR-AUTH-143, 144 and 146 are each defined twice in SRC-06 (§4.6 and §9.9), with slightly different wording that does not change the meaning.
- The ID GAP-AUTH-05 means "Student import file schema" in SRC-06 but "Administrator eligibility" in SRC-16.
- SRC-02 declares SRC-06 authoritative "despite the lower version label". SRC-06 governs; SRC-16 is illustrative.

### CF-17 ERD baseline (DEC-27)

- D-03–D-05 are listed in the manifest with matching checksums but are deleted in the working tree (uncommitted).
- D-06–D-08 are untracked (file time 2026-11-17), not in the manifest, and claim alignment with "(Auth v0.3)" and "(Room v0.4)". No approval is recorded.
- They differ materially, including: room capacity and rent stored on the room (D-04) or derived (D-08); ROOM_ASSIGNMENT with no status (D-04) or a full lifecycle (D-08); `sso_tenant_id` and `auth_version` (D-03) against `last_activity_at` and SYSTEM_BOOTSTRAP (D-06); student attributes.
- No verdict is given here. They go to the adversarial diagram review.
- **Update:** the user later deleted D-06–D-08, and D-03–D-05 were restored from `origin/main`. Only D-03–D-05 remain for the review.

### CF-18 Module inventory (DEC-28)

- SRC-09 §2 lists seven candidate modules, "not approved final inventory".
- D-02 shows six modules, including "Reporting & Audit" and "User & Profile Management".
- SRC-15 says "6 module trong backend" ("6 modules in the backend").

### CF-19 Embedded render mismatch

- In SRC-09 §2 the image `image2` is byte-identical to `image1` (§1 context). The §2 Mermaid module diagram has no faithful render. This is recorded for the diagram review.

### CF-20 Documentation claims an implementation that does not exist (DEC-37)

- See [source inventory §1.1](00-source-inventory.md). In addition, the Spec Kit constitution (`.specify/memory/constitution.md`) is an unfilled template, so Spec Kit has no project principles to check plans against.

## 3 Open questions for the owner

> **Answered 2026-11-20 and 2026-11-21.** The BA's answers, their consequences, the accepted risks and the remaining follow-up questions are in [01-ba-decisions.md](01-ba-decisions.md), which supersedes the statuses below where they differ.

Ordered by how much Sprint 1 work each one blocks.

| ID | Question | Blocks | Decisions |
| --- | --- | --- | --- |
| Q-01 | Confirm the WBS 1.06 amendment: remove "change password" and "Passwords hashed", and replace them with Google OIDC sign-in plus a DMS JWT. Also confirm that the WBS 2.03 "password change works" is removed. | Backlog AC for 1.06 | DEC-01 |
| Q-02 | Which Google accounts are eligible (a specific HUST Workspace hosted domain or domains, or any Google account)? How does an administrator supply a "verified" identity before the first sign-in: (a) email, then bind `sub` on the first verified sign-in; (b) collect `sub` out of band; or (c) an invitation? | PR-AUTH-01, 03, 07 and 08; the identity schema | DEC-02, DEC-03 |
| Q-03 | Session mechanism: a server-side session record or JWT with a revocation store; how the token is delivered (HttpOnly cookie or bearer header); whether refresh tokens exist; what counts as "meaningful activity"; CSRF and CORS policy. | PR-AUTH-01 and 02; every protected endpoint | DEC-07 |
| Q-04 | How is the initial System Administrator provisioned (a one-shot CLI or job, environment-driven bootstrap, or another controlled procedure)? | Any staff login | DEC-31 |
| Q-05 | How will Housing Manager and Accommodation Staff accounts exist in Sprint 1: move PR-AUTH-03 and 06 into Sprint 1, or use a controlled seeding procedure? | Demonstrating WBS 1.08 | DEC-32 |
| Q-06 | Should the system store individual beds (a BED entity), or only room capacity? What exactly must "one active bed per student" enforce? | ERD v1 (WBS 1.04); occupancy | DEC-18, DEC-20 |
| Q-07 | Define the occupancy dashboard metrics: the as-of date or period, and how reserved, physically occupied and free beds are calculated. | WBS 1.08 AC | DEC-19 |
| Q-08 | Building and floor process: actor (Housing Manager?), attributes, uniqueness (`building_code`?), editability, deactivation; or seed them as reference data only for Sprint 1? | WBS 1.04 and 1.08; PR-RM-01 precondition | DEC-10 |
| Q-09 | Does "archive student" mean PR-AUTH-04 account deactivation? If not, define it. | WBS 1.07 | DEC-14 |
| Q-10 | Student edit and search in Sprint 1: which fields, filters and roles? Supply the texts of BR-AUTH-147–174. Fix the student attribute set (enrollment status or year; gender, dob, address?). | WBS 1.07 | DEC-15 |
| Q-11 | Defer PR-RT-01 (rent schedule) and PR-RM-05 (type reassignment) to Sprint 2, alongside payment obligations? | WBS 1.08 scope | DEC-21 |
| Q-12 | Without a maintenance module, should transitions to Available be blocked, or is "no recorded blocking maintenance" acceptable as resolved? | PR-RM-03 completeness | DEC-24 |
| Q-13 | Read permissions per role for the room and room-type directory, details and price history, including Students. | Read endpoints and the dashboard | DEC-34 |
| Q-14 | *(Updated: the `.drawio` candidates were deleted and the PNG ERDs restored.)* How should ERD v1 be produced: revise the restored PNG ERDs (D-03–D-05) to match Room v0.4 and Auth v0.3, or redraw them? Known recorded conflicts include ROOM.`capacity` and `rent_price` with no ROOM_TYPE (D-04, CF-08), ROOM_ASSIGNMENT with no status (D-04), and `sso_tenant_id` (D-03, CF-03). | Migrations (WBS 1.04) | DEC-27 |
| Q-15 | Is allocation, check-in or checkout in Sprint 1 at all, given there is no process specification? Can a student check in to an UnderMaintenance room? | WBS 1.08 "capacity never exceeded" demonstration | DEC-25, DEC-36 |
| Q-16 | Freeze the envelope DTO fields with the frontend, and list the allowed CORS origins. | Shipping any endpoint | DEC-12 |
| Q-17 | Which timezone defines a billing month? | Rent and reassignment scheduling | DEC-23 |
