# Sprint 1 pre-flight: source inventory

> Historical Sprint 1 audit. For the approved November 2026 Sprint 2 sources, current precedence and downstream documentation changes, use [Sprint 2 source reconciliation](../sprint2/00-source-reconciliation.md). Repository-state and missing-source statements below retain their original audit date.

**Type:** Read-only audit output. This is not a requirements source and grants no approvals.
**Prepared:** 2026-11-19, against `main` at `d9eb69e` plus the uncommitted working tree.
**Companion reports:** [traceability](00-requirements-traceability.md), [conflicts and authority](00-source-conflicts.md), [proposed scope](00-proposed-scope.md).

> **Status update (2026-11-19, after preparation).** The user deleted the three untracked `.drawio` ERDs (D-06–D-08). The three ERD PNGs (D-03–D-05) were restored to the working tree from `origin/main`, and their sha256 values match the manifest. The Sprint CSV (SRC-01) is also no longer on disk; its content was read in full before removal. Statements below that describe D-06–D-08 as present, or D-03–D-05 as deleted, record the state at preparation time.

> **Update 2026-11-21.** The user restored the Sprint CSV at `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, and it is now committed. Its WBS 1.01–1.09 rows match the content read on 2026-11-19. The file is now **Windows-1252** encoded, not UTF-8. Its only non-ASCII byte is `0x96`, an en dash in row WBS 3.04 ("1,000–3,000"); that is the character that was lost as U+FFFD in the earlier copy.

## 0 Location and method

- The request named `docs/`. The repository has **no root `docs/` folder**. All project documentation is under `backend/docs/`, so these reports are in `backend/docs/reviews/sprint1/`. No `reviews/` folder existed before, so no earlier generated report was used as input.
- All paths below are relative to the repository root.
- No original file was moved, renamed, edited or restored. Deleted ERD images were read from Git objects (`git show HEAD:<path>`) into a scratch folder outside the repository.
- Text files were read in full. XLSX files were parsed cell by cell with openpyxl. The DOCX was parsed from `word/document.xml`, because python-docx is not installed. `.drawio` files were parsed as mxGraph XML. All PNG images, including base64 images embedded in Markdown and the image inside `Resources.xlsx`, were extracted and viewed.
- **UNVERIFIED** marks any statement that the repository cannot prove.

## 1 Actual repository state

| Fact | Evidence |
| --- | --- |
| Three commits. `main`, `origin/main` and `origin/t3/init-frontend-backend-docs` all contain the same 24 tracked files. | `git log --all`, `git ls-tree -r` on every ref |
| **No implementation exists on any ref:** no `.java` files, `pom.xml`, `mvnw`, `backend/src/`, Liquibase changelog, `Dockerfile`, `render.yaml`, Compose file, `.github/`, `.githooks/` or `.env.example`. | `find`; `git ls-tree` per ref |
| `backend/README.md` and `frontend/README.md` say only "Temporary placeholder". | File contents |
| Uncommitted deletions: `backend/docs/ba/ERD/ERD_account_management.png`, `ERD_room_management.png`, `erd_dormitory_hust.png`. | `git status` |
| Untracked additions: `backend/docs/ba/ERD/{account-management,dormitory-overview,room-management}.drawio`, `backend/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, `.specify/`, `.claude/skills/speckit-*`. | `git status` |
| `.specify/memory/constitution.md` is byte-identical to `.specify/templates/constitution-template.md`. Every principle is still a `[PLACEHOLDER]`. | `diff` → identical |

### 1.1 Documentation statements contradicted by the repository

These documents describe code and tooling that are not present. Their technology choices are recorded here as conventions; their implementation-status statements are false for this repository. Whether that code exists in another repository is **UNVERIFIED**.

| Claim | Source and heading | Repository fact |
| --- | --- | --- |
| Auth skeleton classes under `src/main/java/vn/edu/hust/dmhust/modules/auth/` (`LoginStubService.java` and others) | `backend/docs/auth/README.md` §Process coverage; `backend/docs/architecture.md` §Approved structure | Absent |
| An empty Liquibase master `db.changelog-master.xml` | `architecture.md` §Persistence and concurrency | Absent |
| ArchUnit, Spotless, Surefire/Failsafe, Testcontainers tests `BootstrapIT`, `SharedDevIT`, `BootstrapSecurityTest` | `architecture.md`; `conventions/development.md` §Tests and checks; `deployment.technical.md` §Verification | Absent |
| Compose (PostgreSQL only), CI that validates and packages, a Java 21 Dockerfile and a Render Blueprint | `architecture.md` §Operational scope; `deployment.technical.md` §Configuration | Absent |
| Optional `.githooks/pre-commit` hook and a PR template | `development.md` §Git and review | Absent |
| BA README: "Earlier copies remain available in Git history." | `backend/docs/ba/README.md` intro | **False for this repository.** No blob on any ref matches the manifest's `supersedesSha256` values `4fc4e730…` (the truncated Auth 0.3.2 overview) or `14014abc…` (the earlier DOCX). |

## 2 Authority tiers used in these reports

| Tier | Meaning | Sources |
| --- | --- | --- |
| T1 | Owner-confirmed reconciliation, as recorded in the repository | `backend/docs/ba/README.md` §Confirmed decisions (dated 2026-11-11); `backend/docs/ba/access-control-matrix.md` ("The project owner approved this reconciliation…") |
| T2 | Detailed current BA rules. **All are still marked Draft.** | Room v0.4, corrected Auth v0.3, Charter v0.4 |
| T3 | Technology and API conventions | `conventions/api-specification.md` (items marked *Approved* with TD-xxx), `ba/software-architecture-overview.md` ("Approved architecture principles"), `architecture.md`, `development.md`, deployment documents |
| T4 | Desired scope | Sprint CSV |
| T5 | Historical or illustrative material | `HUST_DMS_Access_Control_Matrix.xlsx` (superseded inside the reconciled scope); the DOCX exemplar |
| T6 | Supplied diagrams, pending adversarial review | `Diagram/*.png`, the ERDs, embedded images |
| T7 | No requirements authority | `Resources.xlsx`, `.specify/`, `.claude/` |

The repository holds no signed record, meeting minute or decision register for T1. T1 authority is therefore taken as recorded in those two files; the owner's actual sign-off is **UNVERIFIED**.

## 3 Document inventory

Folder abbreviations used in this table: `BPS/` = `backend/docs/ba/Business Process Specification/`; `ba/` = `backend/docs/ba/`.

| ID | Exact path | Format | Stated version, status and date | Original or derived | Git | Readable, and how read | Tier | Conflicts |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| SRC-01 | `backend/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` | CSV, UTF-8, CRLF, 33 rows | No version. Every task is "Not Started". The authoring date is not stated; the file time 2026-11-19 21:07 is copy time (**UNVERIFIED**). | Original (supplied) | Untracked, outside `docs/` | Read in full. Row WBS 3.04 contains a literal U+FFFD (`1,000�3,000`); the original character was lost before it reached the repository. | T4 | CF-01, 05, 07–10, 12, 14 |
| SRC-02 | `backend/docs/ba/README.md` | MD | Confirmed decisions dated 2026-11-11 | Derived (consolidation notes) | Tracked | Read in full | T1 | All |
| SRC-03 | `backend/docs/ba/access-control-matrix.md` | MD | "Current working permission matrix"; owner-approved; scoped | Derived (reconciliation) | Tracked | Read in full | T1 | CF-05, 08, 10, 11, 15 |
| SRC-04 | `backend/docs/ba/manifest.json` | JSON | Source archive `SE Project-20261111T155939Z-1-001.zip` | Derived | Tracked | Read in full. All 11 listed files present on disk match their sha256 (6 Markdown files only after CRLF→LF normalisation). The 3 ERD PNGs are missing on disk but match from `HEAD`. | Integrity only | CF-17 |
| SRC-05 | `BPS/HUST_Room_Management_Process_Specification_v0.4.md` | MD, 652 lines | v0.4, Draft; created 05/11/2026; RT-01–RT-27 reconciled 09/11/2026; "Draft for stakeholder review" | Original | Tracked | Read in full | T2, endorsed by T1 | CF-08–13 |
| SRC-06 | `BPS/Auth_Account_Management_Business_Process_Spec_Auth_v0.3.md` | MD, 1097 lines | v0.3, "Draft, pending BA review", 07/11/2026. SRC-02 says it replaces a truncated "0.3.2" overview. | Original (corrected copy) | Tracked | Read in full. Some tables are broken across lines (§2.4, §5.4, §7.4, §11.1), and sections 10–14 are plain text, not headings. All text is recoverable. | T2, endorsed by T1 | CF-01–05, 07, 14, 16 |
| SRC-07 | `ba/HUST_Dormitory_Management_Project_Charter_v0.4.md` | MD | v0.4, Draft; created 05/11/2026; last updated 09/11/2026 ("decisions 1–8 reconciled") | Original | Tracked | Read in full | T2 | CF-02, 05, 09, 10, 12, 13 |
| SRC-08 | `backend/docs/conventions/api-specification.md` | MD, plus 1 Mermaid block and 1 base64 PNG (line 308) | v0.1 consolidation draft, 2026-11-07. Items are marked Approved, Open or Guidance and cite TD-001–TD-025. | Original | Tracked | Text read in full; image extracted and viewed (D-12) | T3 | CF-03, 04, 06, 07, 08 |
| SRC-09 | `ba/software-architecture-overview.md` | MD, plus 3 Mermaid blocks and 3 base64 PNGs (lines 146, 148, 150) | v0.1, 2026-11-07. "Approved architecture principles; preliminary module inventory…". Section 5 is missing from the numbering. | Original | Tracked | Text read in full; images extracted and viewed (D-09–D-11) | T3 | CF-08, 10, 12, 18, 19 |
| SRC-10 | `backend/docs/architecture.md` | MD | Undated | Derived (repository guidance) | Tracked | Read in full. Its status claims are false (§1.1). | T3 (conventions only) | CF-04, 06, 12, 20 |
| SRC-11 | `backend/docs/auth/README.md` | MD | "structural stubs only" | Derived | Tracked | Read in full. Describes code that is absent. | No authority over status | CF-20 |
| SRC-12 | `backend/docs/conventions/development.md` | MD | Undated | Derived | Tracked | Read in full | T3 | CF-05, 11 |
| SRC-13 | `backend/docs/deployment.business.md` | MD | Undated | Derived | Tracked | Read in full | T3 | CF-20 |
| SRC-14 | `backend/docs/deployment.technical.md` | MD | Undated | Derived | Tracked | Read in full | T3 | CF-20 |
| SRC-15 | `ba/HUST_DMS_Access_Control_Matrix.xlsx` | XLSX, 2 visible sheets: `Sprint 1 - Room Management (Det` (title truncated in file), A1:I13; `Full System RBAC (All Modules)`, A1:H17. No images. | No version | Original | Tracked | Every cell parsed | T5. Superseded for reconciled operations; README calls it "historical proposals". | CF-05–12, 15 |
| SRC-16 | `BPS/BSP-examplar-template.md.docx` | DOCX holding Markdown text; no embedded media | "0.3 example alignment", aligned 2026-11-11 | Derived (updated exemplar) | Tracked | Every paragraph extracted from `word/document.xml` | T5, illustrative. Its own header says it "is not a complete replacement" for the Auth specification. | CF-16 |
| SRC-17 | `ba/Resources.xlsx` | XLSX, 1 sheet `Trang tính1`: 5 rows of learning links and 1 embedded image | None | Original | Tracked | Cells and image extracted | T7 | — |
| SRC-18 | `README.md`, `backend/README.md`, `frontend/README.md` | MD | Placeholders | — | Tracked | Read in full | None | — |
| SRC-19 | `.specify/**` (Spec Kit 1.4.2.dev0, Claude integration, PowerShell scripts, `workflows/speckit/workflow.yml`) | JSON, YAML, MD, PS1 | Constitution unfilled | Tooling | Untracked | Read: constitution, init options, integration and workflow. PowerShell scripts were not reviewed. | None | CF-20 |
| SRC-20 | `.claude/skills/speckit-*/SKILL.md` (9 files) | MD | — | Tooling | Untracked | Not reviewed (tooling, not requirements) | None | — |

No duplicate filenames or competing versions of one document exist in the working tree. The only version pairs are (a) the corrected Auth v0.3 against the archived truncated 0.3.2, which is not present in this repository, and (b) the ERD PNGs (deleted from the working tree, still in `HEAD`) against the untracked `.drawio` ERDs. §4 lists both ERD sets.

### 3.1 Referenced sources that are absent

| Missing source | Referenced by | Effect |
| --- | --- | --- |
| Decision register for DMS Decisions 1–8 and RT-01–RT-27 | Charter v0.4 header; Room v0.4 header and §3 | The SRC-02 owner decision deferred retrieval. Contents are **UNVERIFIED**. |
| TD-001–TD-025 technical decision register | SRC-08 §2; SRC-02 §Remaining source notes | Contents **UNVERIFIED**. The API specification's own Approved labels are used instead. |
| Truncated Auth overview 0.3.2 and the earlier `original/` and `current/` copies | SRC-02 intro; SRC-04 `supersedesSha256` | Not in this repository's history (§1.1) |
| Student Profile Management specification | SRC-06 §10.4; GAP-AUTH-07 | Student edit and search workflows are unspecified |
| Accommodation process (allocation, check-in, checkout) specification | SRC-05 §4; SRC-03 grants only | Allocation and occupancy behaviour cannot be fully specified |
| Building and floor management process | SRC-05 PR-RM-01 precondition ("The target building, floor … already exist") | No process exists |
| Billing and payment-obligation specification | SRC-05 BR-RT-15/16/32, BR-RM-44/55 | Rent and reassignment protections cannot be exercised |
| BR-AUTH-147–149, 151–153 and 162–174 | SRC-06 §10.4, "Applicable existing rule IDs" | **Defined nowhere in the repository.** Contents **UNVERIFIED**. |
| BR-AUTH-08–10 | Not defined in SRC-06 | Defined only in the DOCX exemplar, SRC-16 §2 |

## 4 Diagram inventory

"Structural" means machine-readable elements (cells, attributes, edges, or Mermaid text). "Visual" means a rendered image was actually viewed. Content summaries are neutral observations. **No diagram is judged correct or incorrect here;** that is the next review's job.

### 4.1 Standalone diagram files

| ID | Path | Format and size | Tabs or pages | Visible title | Structural: possible / done | Visual: possible / done |
| --- | --- | --- | --- | --- | --- | --- |
| D-01 | `backend/docs/ba/Diagram/system context diagram.png` | PNG 1088×782, original (manifest) | 1 | No title. Central node reads "Hust Domitory Management System". | No (raster; no source file) / — | Yes / **done** at full resolution |
| D-02 | `backend/docs/ba/Diagram/system architecture diagram.png` | PNG 3320×2480, original | 1 | Tier headers "1. PRESENTATION TIER", "2. APPLICATION TIER - MODULAR MONOLITH", "3. DATA TIER" | No / — | Yes / **done** at 2000×1494; all labels legible |
| D-03 | `backend/docs/ba/ERD/ERD_account_management.png` | PNG 3596×3298, original. **Deleted in working tree.** | 1 | No title (crow's-foot notation) | No / — | Yes, from the `HEAD` object / **done** at 2000×1834; legible |
| D-04 | `backend/docs/ba/ERD/ERD_room_management.png` | PNG 1598×2748, original. **Deleted in working tree.** | 1 | No title (crow's-foot notation) | No / — | Yes, from `HEAD` / **done**; legible |
| D-05 | `backend/docs/ba/ERD/erd_dormitory_hust.png` | PNG 5834×3750, original. **Deleted in working tree.** | 1 | "SƠ ĐỒ THỰC THỂ LIÊN KẾT (ERD) - HỆ THỐNG QUẢN LÝ KÝ TÚC XÁ HUST" (Chen notation) | No / — | Yes, from `HEAD` / **done** at 2000×1286; attribute text and cardinalities legible |
| D-06 | `backend/docs/ba/ERD/account-management.drawio` | Uncompressed mxGraph XML from `app.diagrams.net`. Untracked; file time 2026-11-17; not in manifest. | 1 tab: "Account management" (3300×2420) | "ERD – TÀI KHOẢN, PHÂN QUYỀN VÀ PHIÊN (Auth v0.3)" | Yes / **done**: 198 cells, 111 vertices, 85 edges | **Not possible here:** no draw.io renderer is installed. **Not done.** |
| D-07 | `backend/docs/ba/ERD/dormitory-overview.drawio` | Same as D-06 | 1 tab: "Dormitory overview" (3750×2700) | "ERD TỔNG THỂ – HỆ THỐNG QUẢN LÝ KÝ TÚC XÁ HUST" | Yes / **done**: 176 cells, 99 vertices, 75 edges | **Not done** |
| D-08 | `backend/docs/ba/ERD/room-management.drawio` | Same as D-06 | 1 tab: "Room management" (3200×2250) | "ERD – QUẢN LÝ PHÒNG VÀ LOẠI PHÒNG (Room v0.4)" | Yes / **done**: 171 cells, 97 vertices, 72 edges | **Not done** |

**Observed content, without verdicts:**

- **D-01.** Actors: Student, System Administrator, "Maintenance staff", "Accomodation Staff" and Finance Staff. There is no Housing Manager actor. The external system is labelled «external system» **HUST SSO**, "Identity provider for user authentification". The Accommodation Staff edge reads "Manages buildings, rooms and beds; processes applications, allocates rooms, manages residency and assigns maintenance tasks". The System Administrator edge reads "Manages staff accounts, roles, permissions and system configuration".
- **D-02.** Presentation tier: "Web Application React + TypeScript" and "Student Portal / Staff Portal / Admin Portal". Application tier: "REST API Spring Boot" and "Authentication & Authorization Spring Security", plus six business modules: User & Profile Management, Dormitory & Room Management, Accommodation Management, Billing & Payment Management, Maintenance Management, Reporting & Audit. Also "Local File Handler Payment Receipt Uploads". Data tier: "PostgreSQL Database" and "Backend Upload Directory Payment Receipt Images". External: "HUST SSO External Identity Provider", reached by an "Authentication Flow" edge.
- **D-03.**
  - USER_ACCOUNT: account_id PK, university_email UK, account_type, status, sso_provider, **sso_tenant_id**, sso_subject, sso_verified_at, **auth_version**, created_at, updated_at, deactivated_at.
  - ROLE (role_code UK, role_category), PERMISSION (permission_code UK, resource, action), ROLE_PERMISSION, USER_ROLE (assigned_at, revoked_at).
  - TOKEN_SESSION (expires_at, revoked_at, revocation_reason) and REFRESH_TOKEN (token_hash UK, used_at).
  - STUDENT: student_id PK (string), account_id FK and UK, full_name, phone, faculty, academic_program, **enrollment_year**.
  - STUDENT_IMPORT_BATCH, STUDENT_IMPORT_ERROR, AUDIT_EVENT (actor, subject, related_batch, details_json).
- **D-04.**
  - BUILDING (building_code UK, building_name, description) → FLOOR (floor_number) → ROOM (room_number, **capacity int**, **rent_price decimal**, status, created_at, updated_at).
  - ROOM_ASSIGNMENT (room_id, student_id, assigned_at, ended_at). **No status column.**
  - ROOM_STATUS_HISTORY (changed_by → USER_ACCOUNT); STUDENT (student_id only); USER_ACCOUNT (account_id only).
  - No ROOM_TYPE entity and no BED entity.
- **D-05.**
  - Entities: BUILDING (building_id, name, total_floors), FLOOR, ROOM (room_id, room_number, status), ROOM_TYPE (room_type_id, name, description, status), CAPACITY_VERSION (version_id, version_num, bed_capacity), RENT_SCHEDULE (price_id, monthly_rent, effective_date), MAINTENANCE (maintenance_id, is_blocking, status), STUDENT (student_id, name, **gender, dob, address**), ACCOUNT (account_id, sso_identity, classification, status), ROLE.
  - Relationships: ROOM–ROOM_TYPE via "reassign_type" (n:1, with effective_date and status); ROOM–STUDENT via "assignment" (n:m, with start_date, end_date, status); STUDENT–ACCOUNT via "has_acc" (1:1).
  - No BED entity.
- **D-06.**
  - USER_ACCOUNT: university_email, account_type, status, sso_provider, sso_subject, sso_verified_at, created_at, deactivated_at. There is **no** sso_tenant_id or auth_version.
  - ROLE with holds(assigned_at, revoked_at); PERMISSION with grants(granted_at).
  - STUDENT: student_id, full_name, phone, faculty, academic_program, **enrollment_status**.
  - DMS_SESSION (created_at, **last_activity_at**, revoked_at, revocation_reason) and REFRESH_TOKEN.
  - STUDENT_IMPORT_BATCH (… error_details_purged_at) and weak entity STUDENT_IMPORT_ERROR.
  - AUDIT_EVENT (event_type, target_type, target_id, outcome, details) and SYSTEM_BOOTSTRAP (bootstrap_key, completed_at).
  - The notes box cites BR-AUTH-05/72/154, 143–146, 53/59/61, 51/56, 63–67, 16/23/26/31 and 133–137, BR-RM-38 and BR-RT-10. It states (Vietnamese) that REFRESH_TOKEN is a provisional option because the token storage and revocation mechanism is deferred.
- **D-07.** Subtitle: "only key and status attributes are shown; full attributes are in the room and account ERDs". It combines the D-06 and D-08 entities. No BED entity.
- **D-08.**
  - ROOM: room_id, room_number, status, and bed_capacity and monthly_rent drawn as **dashed ellipses, which the legend defines as derived attributes**.
  - Weak entities FLOOR, TYPE_ASSOCIATION (effective_from, scheduled_at), CAPACITY_VERSION (version_number, bed_capacity, created_at), RENT_PRICE (effective_from, monthly_rent, scheduled_at) and ROOM_STATUS_HISTORY.
  - ROOM_TYPE (room_type_id, name, description, status) and BUILDING (building_code, building_name, address, description).
  - Associative entity ROOM_ASSIGNMENT (status, start_date, expected_end_date, checked_in_at, checked_out_at, cancelled_at).
  - MAINTENANCE_REQUEST (is_blocking, status, completion_reported_at) and PAYMENT_OBLIGATION (billing_month, amount, payment_status, generated_at), linked to ROOM_ASSIGNMENT and RENT_PRICE.
  - The notes box cites BR-RM-01/03/35/39/40/45/54/55/56 and BR-RT-06/09/11/17/18/19/25/27/30/32. No BED entity.

### 4.2 Diagrams embedded in other files

| ID | Host and location | Format | Visible title or content | Structural: possible / done | Visual: possible / done |
| --- | --- | --- | --- | --- | --- |
| D-09 | SRC-09 §1 "Context and integrations": Mermaid `flowchart LR` (lines 10–19) and `[image1]` (line 146, PNG 1815×730) | Mermaid text and PNG | Student browser, Housing staff browser, Frontend application, Spring Boot DMS backend, PostgreSQL, **Google Identity Platform**, Email / file storage | Yes / **done** (text read) | Yes / **done**; the render matches the Mermaid labels |
| D-10 | SRC-09 §2 "Logical backend structure": Mermaid `flowchart TB` (lines 29–55) and `[image2]` (line 148) | Mermaid text and PNG | The Mermaid shows seven candidate modules (Identity, Student, Room, Application, Allocation, Finance, Maintenance) and platform APIs. | Yes / **done** | **No matching render exists.** `image2` is byte-identical to `image1` (sha256 prefix `d904c694…`), so it shows the §1 context flow. A visual check of §2 needs the Mermaid rendered. |
| D-11 | SRC-09 §4 "Sign-in and request authorization": Mermaid `sequenceDiagram` (lines 84–107) and `[image3]` (line 150, PNG 1006×804) | Mermaid text and PNG | User, Browser/frontend, DMS backend, Google OIDC, PostgreSQL. "Secure delivery of DMS JWT (mechanism to decide)". | Yes / **done** | Yes / **done**. The lower edge shows clipped page text, so it is a screenshot crop. |
| D-12 | SRC-08 §8.1: Mermaid `sequenceDiagram` (lines 205–225) and `[image1]` (line 308, PNG 1177×791) | Mermaid text and PNG | "Deliver DMS JWT (delivery mechanism open)" | Yes / **done** | Yes / **done** |
| D-13 | SRC-17 `xl/media/image1.png`, anchored at sheet cell H4 (PNG 1536×1024) | PNG inside XLSX | "OAuth 2.0 Authorization Code Grant — Server-side application · with PKCE". A generic teaching diagram with User/Browser, Client Application, Authorization Server and Resource Server; not DMS-specific. | No / — | Yes / **done** |

The repository contains no PlantUML, standalone Mermaid (`.mmd`), SVG, JPG, PDF, BPMN or YAML design files. `.specify/workflows/speckit/workflow.yml` is tooling.

### 4.3 Verification counts

| Group | Discovered | Structurally parsed | Visually inspected | Both |
| --- | --- | --- | --- | --- |
| Original, manifest-listed diagram files (D-01–D-05) | 5 | 0 (raster only) | **5** (D-03–D-05 only via `HEAD` objects) | 0 |
| Untracked `.drawio` ERDs (D-06–D-08); derived, unapproved | 3 | **3** | **0** | 0 |
| **All standalone diagram files** | **8** | **3** | **5** | **0** |
| Embedded Mermaid diagrams (D-09–D-12) | 4 | 4 (text) | 3 with matching renders; D-10 has no correct render | 3 |
| Embedded XLSX image (D-13) | 1 | 0 | 1 | 0 |

### 4.4 Prerequisites for the adversarial diagram review

1. ~~Export D-06, D-07 and D-08 to PNG or SVG.~~ No longer applicable: the user deleted them. Their visual layout was never verified.
2. Render the SRC-09 §2 Mermaid block. The embedded `image2` is the wrong image.
3. D-03–D-05 are restored and are now the only ERDs. The owner should decide how ERD v1 is produced from them (Q-14 in the conflicts report).
4. D-01–D-05 are all raster images with no editable source in the repository. Only visual review is possible for them.
