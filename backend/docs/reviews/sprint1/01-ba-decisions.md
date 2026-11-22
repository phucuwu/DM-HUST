# Sprint 1: BA decisions on the pre-flight questions

**Type:** A decision record plus proposals. First prepared 2026-11-20, **updated 2026-11-21 (rounds 2 to 10)**.

**Inputs.** Rounds 1 and 2 came as files at the repository root, both untracked. Round 3 was relayed by the user in chat. All answers are quoted verbatim in Vietnamese below.

| Round | Questions answered | Source |
| --- | --- | --- |
| 1 (2026-11-20) | Q-01–Q-17 from the [conflicts report §3](00-source-conflicts.md) | `ask.md` |
| 2 (2026-11-21) | BQ-01–BQ-11, the follow-ups raised by this record | `ask2.md` |
| 3 (2026-11-21) | BQ-08 and BQ-12–BQ-15, plus a new platform requirement for soft deletes | Chat message; quoted in §2.1 |
| 4 (2026-11-21) | BQ-16, BQ-17 | Chat message; quoted in §2.2 |
| 5 (2026-11-21) | BQ-18–BQ-22 | `ask3.md`; quoted in §2.3 |
| 6 (2026-11-21) | BQ-23–BQ-30, including the owner's confirmation of BQ-25 | `ask4.md`; quoted in §2.4 |
| 7 (2026-11-21) | BQ-31–BQ-35 | `ask5.md`; quoted in §2.5 |
| 8 (2026-11-21) | SD-03–SD-06 and the constitution amendment (owner) | `ask6.md`; quoted in §2.6 |
| 9 (2026-11-21) | Approvals of the constitution, reviews, engineering choices and all S1-F01 and S1-F02 ACs | `can-duyet.md`; [05-approval-record.md](05-approval-record.md); §2.7 |
| 10 (2026-11-21) | Auth v0.4 delegation | Chat message; §2.8 |

**Authority.** These answers are the latest explicit stakeholder decisions and supersede older draft text. Where an answer departs from an owner-confirmed decision or a security rule in the Auth or Room specification, it is recorded as an **accepted risk or exception** in §5, never applied silently.

**Effect on other reports.** This record supersedes §3 of [00-source-conflicts.md](00-source-conflicts.md), and §1 and §4 of [00-proposed-scope.md](00-proposed-scope.md), wherever they differ.

## 1 Round 1: Q-01 to Q-17

| Q | BA answer (verbatim) | Interpretation | Status |
| --- | --- | --- | --- |
| Q-01 | "Có" **(superseded by BQ-25, 2026-11-21)** | Remove change-password and password hashing from WBS 1.06, and "password change works" from WBS 2.03. Sign-in is Google OIDC with a DMS-issued JWT. | DEC-01 **CONFIRMED** |
| Q-02 | "Mọi tk + (a)" **(superseded by BQ-26 and BQ-28)** | Any Google account may sign in. The administrator provisions an account by email. On the user's first sign-in with a matching email, DMS binds (`iss`, `sub`). | DEC-02/03 **RESOLVED**. BQ-01 refined it (§2). |
| Q-03 | "Dùng JWT, có refresh token, có rotate refresh token, có CSRF token / Cookie HttpOnly / Có request đến các endpoint cần authenticated / Not sure … check kĩ" | Access JWT plus a rotating refresh token, both in HttpOnly cookies, with CSRF protection. Authenticated requests count as activity. CSRF, CORS and SSO research is delegated (§3). | DEC-07 **RESOLVED**. BQ-02 and BQ-03 refined it. |
| Q-04 | "Biến môi trường, trong .env ấy" | The initial System Administrator comes from environment variables (§4.5). | DEC-31 **RESOLVED** |
| Q-05 | "Seed" | Housing Manager and Accommodation Staff accounts are seeded for Sprint 1. | DEC-32 **RESOLVED**, with exception AR-3 |
| Q-06 | "Sức chứa phòng. Số giường = sức chứa của phòng. …" | No BED entity. Bed count equals the effective type capacity. | DEC-18 **RESOLVED**. BQ-11 confirmed the related rule. |
| Q-07 | "… lấy data mới nhất trong db tại thời điểm mở … nút 'Làm mới' / Allocated + CheckedIn" | The dashboard is a snapshot taken on open, with a refresh action. Reserved = Allocated + CheckedIn. | DEC-19 **RESOLVED**. BQ-07: build it in Sprint 1 (§4.7). |
| Q-08 | "Housing Manager. … 3 thuộc tính … Mã toà không trùng case insensitive, ignore toà đã bị xoá … Cho sửa …, ngừng hoạt động được / Làm luôn API …, không seed …" | Housing Manager manages buildings (code, address, floor count). Build the API; no seeding. | DEC-10 **RESOLVED**. BQ-06 refined it (§4.4). |
| Q-09 | "Đúng. … IsActive = false, thu hồi mọi token của user đó" | Archiving a student is PR-AUTH-04 deactivation and revokes all sessions (BR-AUTH-26). | DEC-14 **RESOLVED** |
| Q-10 | "Miễn là ko phải sinh viên thì được tìm kiếm. Tự đề xuất trường … nhiều cột (cẩn thận logic and or) / … cuối tuần duyệt lại doc / Tự đề xuất" | Every staff role may search, with fields and filters delegated. BR-AUTH-147–174 are still pending BA review. | DEC-15 **RESOLVED by delegation**. BQ-04 and BQ-09 refined it (§4.3). |
| Q-11 | "Ok" | PR-RT-01 and PR-RM-05 move to Sprint 2. | DEC-21 **OUT of Sprint 1** |
| Q-12 | "… để chặn đi. Lúc code thì comment #TODO …" | Block transitions to Available until a maintenance module exists. | DEC-24 **CONFIRMED** by BQ-05 (AR-2) |
| Q-13 | "Cái gì cảm giác nhạy cảm thì không cho vd lịch sử giá" | Read permissions delegated; deny anything sensitive. | DEC-34 **RESOLVED by delegation** (§4.2) |
| Q-14 | "… Sửa theo hướng nào dễ dev hơn thì sửa." | The ERD approach is delegated. The restored PNG ERDs predate Room v0.4 (CF-08, CF-17). | DEC-27 **RESOLVED by delegation** (§4.6) |
| Q-15 | "Sprint 2 làm" | Allocation, check-in and checkout move to Sprint 2. | DEC-25, DEC-36 **OUT of Sprint 1** |
| Q-16 | "Tự chốt với frontend … Not sure vụ CORS …" | The envelope DTO is agreed with the frontend. CORS follows §3.2. | DEC-12 **delegated** |
| Q-17 | "Cho phép config thông qua .env, mặc định là VN" | The business timezone is configurable, default `Asia/Ho_Chi_Minh`. | DEC-23 **RESOLVED** |

## 2 Round 2: BQ-01 to BQ-11

| BQ | Question (short) | BA answer (verbatim) | Interpretation | Status |
| --- | --- | --- | --- | --- |
| BQ-01 | **(Superseded by BQ-28.)** Bind only when Google is authoritative for the email (Gmail or Workspace)? | "Không, sinh viên chỉ đăng nhập bằng acc google bình thường, không phân biệt account của workspace, sẽ xác minh danh tính sinh viên sau" | Any Google account may bind by email, with no Gmail or Workspace restriction. Student identity will be verified later by another means. | **DECIDED**, accepted risk AR-1. The later verification step is BQ-15. |
| BQ-02 | Background requests and silent refresh do not reset the 30-minute timer? | "Đồng ý" | As proposed | **CONFIRMED** |
| BQ-03 | Where is the frontend hosted? | "Cùng parent domain, khác subdomain. Ví dụ: backend ở api.example.com, frontend ở app.example.com" | Frontend and API share one registrable domain on different subdomains. They are the same *site* but different *origins*. | **DECIDED** (§3.2). The actual domain is open (BQ-14). |
| BQ-04 | Finance and Maintenance see only student ID, name and email? | "Đồng ý" | As proposed | **CONFIRMED** |
| BQ-05 | Re-confirm: blocking means a room in UnderMaintenance or Inactive cannot return to Available until a maintenance module exists | "Chấp nhận phương án: Nếu 'chặn' thì phòng nào đã chuyển sang UnderMaintenance hoặc Inactive trong Sprint 1 sẽ không bao giờ quay lại Available được cho đến khi có module bảo trì." | Block, knowingly | **CONFIRMED**, AR-2 |
| BQ-06a | Does "deleted" mean deactivated? | "không" | Deleting a building is a **separate** operation from deactivating it. | **DECIDED**. Its rules are BQ-12. |
| BQ-06b | Deactivate only when every room is Inactive? | "đúng" | As proposed | **CONFIRMED** |
| BQ-06c | Is reactivation allowed? | "có" | As proposed | **CONFIRMED** |
| BQ-06d | Is the address required? | "có" | As proposed | **CONFIRMED** |
| BQ-06e | Are floors numbered from 1? | "có, nhưng DB lưu là VARCHAR, không phải INT (phòng trường hợp như Tầng Hầm)" | Floors are numbered from 1, but stored as text so labels such as a basement are possible later. | **DECIDED** (§4.4). Basement rules are BQ-13. |
| BQ-07 | Capacity-only dashboard in Sprint 1, or move it to Sprint 2? | "Làm ngay tại Sprint 1" | Build the full dashboard in Sprint 1. Reserved counts are 0 until allocation exists in Sprint 2. | **DECIDED** (§4.7) |
| BQ-08 | Student reactivation (PR-AUTH-05) in Sprint 1? | *(not answered in `ask2.md`; answered in round 3)* | See §2.1 | **CONFIRMED** (§2.1) |
| BQ-09 | Keep optional `gender` for Sprint 2 allocation? | "Có" | As proposed | **CONFIRMED** |
| BQ-10 | Seed staff accounts only in dev and demo? | "Xác nhận !" | As proposed | **CONFIRMED**, AR-3 |
| BQ-11 | Does the Charter §6.3.2 rule against overlapping assignments per student still apply from Sprint 2? | "Đúng !" | Yes, for the Sprint 2 allocation design | **CONFIRMED** |

### 2.1 Round 3 (2026-11-21)

| ID | BA answer (verbatim) | Interpretation | Status |
| --- | --- | --- | --- |
| BQ-08 | "có" | Student reactivation (PR-AUTH-05) is in Sprint 1. | **CONFIRMED** |
| BQ-12 | "soft delete, đúng, chỉ xóa tòa chưa từng có phòng nào" | As proposed: soft delete, only for a building that never had a room, with no restore. | **CONFIRMED** (§4.4) |
| BQ-13 | "không nhận thêm nhãn nào khác nhé, tạm chỉ nhận từ 1 đến số tầng" | A floor must be an integer string from `1` to `floor_count`. The column stays VARCHAR. | **CONFIRMED** |
| BQ-14 | "Hiện tại chúng tôi dự tính sẽ chạy localhost, deploy để sau" | Sprint 1 runs on localhost only. Shared-dev and production hosting, and the real domain, are deferred. | **DEFERRED** (§3.3) |
| BQ-15 | **(Superseded by BQ-29g.)** "lúc checkin ở Sprint 2, hãy đề xuất cho chúng tôi cách xử lý khi phát hiện liên kết sai" | Identity is verified at check-in in Sprint 2. A correction procedure is proposed in §4.9. | **PROPOSAL**; approval is BQ-16 |
| PLAT-1 | "làm 1 method để tất cả các query vào db tự động filter các row IsDeleted = True, và 1 method để bypass. 2 method này sẽ nằm trong 1 folder tên là platform. Folder này dành cho những thứ gì dùng chung được cho toàn bộ codebase. Nó sẽ na ná như là helper function ấy. Tất cả module gọi hàm/class tỏng platform được, nhưng platform không phụ thuộc vào bất kì module nào" | A shared soft-delete mechanism in `platform`: one part makes every query skip deleted rows automatically, the other is an explicit bypass. `platform` depends on no business module, which matches the existing rule in `architecture.md` ("Platform code must not depend on business modules"). | **REQUIREMENT** (§4.8); scope question BQ-17 |

### 2.2 Round 4 (2026-11-21)

| ID | BA answer (verbatim) | Interpretation | Status |
| --- | --- | --- | --- |
| BQ-16 | **(Superseded by BQ-28 and BQ-29g.)** "Duyệt ! Thêm màn hình xác nhận ở lần đăng nhập đầu" | The wrong-binding procedure in §4.9 is approved as the exceptional handling of BR-AUTH-155 and 156. The first-sign-in confirmation screen is adopted (§4.1). | **CONFIRMED** |
| BQ-17 | "Đúng, bắt đầu vẽ ERDv1 đi" | Only entities with an approved delete operation carry `is_deleted` (BUILDING today). ERD v1 can start. | **CONFIRMED**; ERD v1 drafted (§4.6) |

### 2.3 Round 5 (2026-11-21, `ask3.md`)

| ID | BA answer (verbatim) | Interpretation | Status |
| --- | --- | --- | --- |
| BQ-18 | "A" | A room in an Inactive building stays Inactive until the building is reactivated. Resolves OQ-1. | **CONFIRMED** |
| BQ-19 | "A" | Accept the risk of a wrongly bound sole administrator in Sprint 1 (localhost only). Recovery is to recreate the database. A written operator runbook (BR-AUTH-156) is required before any shared deployment. Resolves OQ-3. | **CONFIRMED**, accepted risk AR-5 |
| BQ-20 | "Tôi nghĩ rằng chỗ này bạn đã hiểu sai vấn đề, tôi cần phương thức đăng nhập chính vẫn là sử dụng email và mật khẩu như các trang web bình thường, tài khoản google chỉ là để làm phương thức đăng nhập bổ sung HOẶC sẽ liên kết tải khoản Google sau và tài khoản google này hoàn toàn là tài khoản cá nhân, không liên quan gì đến trường hết, cái gọi là xác minh danh tính mà tôi muốn nói đó là sau khi đăng nhập lần đầu xong, sẽ hiện 1 pop up để user nhập hồ sơ sinh viên vào, người quản lý sẽ duyệt hồ sơ và user đó mới được có quyền để tiếp tục thao tác" | See CF-21 (§5.1). The BA rejects the premise of the question. Sign-in is to be **email and password first**; a personal Google account is an additional method or is linked later; "identity verification" means that after the first sign-in the user fills in a student-profile form and a manager approves it before the user gets any further permission. | **CONFLICT CF-21**, **resolved in round 6** (BQ-25: owner confirmed). See §2.4 and §5.1. |
| BQ-21 | "BA vẫn chưa có thông tin" | The texts of BR-AUTH-147–149, 151–153 and 162–174 are still unavailable. | **OPEN** |
| BQ-22a | "Đồng ý" | A-1 confirmed | **CONFIRMED** |
| BQ-22b | "Đồng ý" | A-2 confirmed | **CONFIRMED** |
| BQ-22c | "Không, tên hiển thị là họ và tên, không dùng nickname" | A-3 rejected as worded. The name DMS shows for an account is the person's full name, never a nickname or free-form display name. | **DECIDED**; ERD1 identity revision follows CF-21 |
| BQ-22d | "Đống ý, không cần thêm" | A-4 confirmed; no extra values | **CONFIRMED** |
| BQ-22e | "Đồng ý" | A-5 confirmed | **CONFIRMED** |
| BQ-22f | "Đồng ý" | A-6 confirmed; settled again in Sprint 2 | **CONFIRMED** |

### 2.4 Round 6 (2026-11-21, `ask4.md`)

| ID | BA answer (verbatim) | Interpretation | Status |
| --- | --- | --- | --- |
| BQ-23 | "A" | Sprint 1 staff come from development-only seeds. Staff provisioning and role management (PR-AUTH-03, 06) are Sprint 2, and are required before any shared deployment. Seeded staff get their initial password from the environment, in development profiles only. | **CONFIRMED** |
| BQ-24 | "A" | AC-S1-F03-004-05 is superseded by AC-S1-F02-008-02. | **CONFIRMED** |
| BQ-25 | "A. Chấp nhận cách mới (\"Chủ dự án\")" | The owner confirms the BQ-20 model: email and password is the main sign-in method; a personal Google account is linked later; a student gets permissions only after a manager approves the profile. This replaces the owner decision of 2026-11-11 on the identity provider and Q-01. The BA is to revise Auth v0.3. | **CONFIRMED by the owner** (relayed by the user). Resolves CF-21. |
| BQ-26 | "B" | People **register themselves** with email and password. No administrator pre-provisioning of student accounts. BR-AUTH-87/88 must be revised by the BA. The sub-question (anyone, or only certain email domains) was not answered: BQ-31. | **DECIDED**; eligibility open (BQ-31) |
| BQ-27a | "Đồng ý" | Password of 8–64 characters, no composition rules, common passwords rejected | **CONFIRMED** |
| BQ-27b | "Đồng ý" | Change in the profile page with the current password; other sessions are signed out, the current one stays | **CONFIRMED** |
| BQ-27c | "Đồng ý" | Sprint 1: a System Administrator sets a temporary password, which must be changed at the next sign-in. Self-service reset by email is later. | **CONFIRMED** |
| BQ-27d | "Đồng ý" | Five consecutive failures lock password sign-in for that account for 15 minutes. The same error for an unknown email and a wrong password. | **CONFIRMED** |
| BQ-27e | "Đồng ý" | All session rules (BR-AUTH-12–31) are unchanged | **CONFIRMED** |
| BQ-28 | "Chọn A, và người dùng không được gỡ liên kết" | A signed-in user links a personal Google account from the profile page; the Google email need not match. Users cannot unlink. No binding by email. | **CONFIRMED**; AR-1 retired |
| BQ-29a | "Chỉ tài khoản sinh viên" | Only Student accounts go through profile approval | **CONFIRMED** |
| BQ-29b | "Housing Manager" | Housing Manager approves or rejects student profiles | **DECIDED** (a new grant outside MATRIX) |
| BQ-29c | "Chỉ xem và sửa hồ sơ của mình, đổi mật khẩu, đăng xuất." | Before approval a student may only view and edit their own profile, change their password and sign out | **CONFIRMED** |
| BQ-29d | "Đồng ý" | A rejection needs a reason; the student edits and resubmits, without limit | **CONFIRMED** |
| BQ-29e | "Không hiện tại cơ chế như trên tôi đã cho đổi thành B.Người dùng **tự đăng ký** bằng email và mật khẩu nên không cần phần này nữa" | Administrators do not create student accounts or enter student data. The student enters the profile after registering. PR-AUTH-08 Method A is replaced. | **DECIDED**. The fate of CSV import (Method B, Sprint 2) is BQ-34. |
| BQ-29f | "Đồng ý" | After approval: the Student ID never changes (BR-AUTH-158, 159); only a System Administrator corrects name and email (Auth §10.4); the student edits only the phone number | **CONFIRMED** |
| BQ-29g | "Đồng ý, bỏ kiểm tra danh tính khi nhận phòng (chính sửa file csv với phần sprint 2)" | Profile approval replaces the identity check at check-in. BQ-15, the §4.9 correction procedure and BQ-16 are superseded. The original Sprint CSV has no row about an identity check at check-in, so there is nothing to edit there. | **CONFIRMED** |
| BQ-30 | "A" | Sprint 1: password sign-in, password change, administrator reset to a temporary password, profile submission and approval, session rules. Sprint 2: Google linking and Google sign-in, self-service reset by email. | **CONFIRMED** |

### 2.5 Round 7 (2026-11-21, `ask5.md`)

| ID | BA answer (verbatim) | Interpretation | Status |
| --- | --- | --- | --- |
| BQ-31 | "A" | Anyone may register with any email; no domain restriction. Profile approval is the gate. | **CONFIRMED** |
| BQ-32 | "A" | Accept the risk that someone registers first with another person's email (accepted risk AR-6). Recovery: the Housing Manager rejects the impostor's profile; a System Administrator corrects the impostor account's email to an unusable value and deactivates it; the real owner registers; every step is audited. Email verification is added in Sprint 2. | **CONFIRMED** |
| BQ-33 | "A" | The bootstrap administrator's initial password comes from `DMS_BOOTSTRAP_ADMIN_PASSWORD`; it must be changed at first sign-in; without it no administrator is created. | **CONFIRMED** |
| BQ-34 | "A" | Both administrator student creation and CSV/XLSX import (PR-AUTH-08 Methods A and B) are dropped. Students get accounts only by self-registration. The "import" in WBS 2.03 is not built. | **CONFIRMED** |
| BQ-35 | "A" | Registration states plainly that the email is already used (accepted risk AR-7). Registrations from one source address are rate-limited over a time window. | **CONFIRMED** |

### 2.6 Round 8 (2026-11-21, `ask6.md`): owner approval of security decisions

| ID | Answer (verbatim) | Interpretation | Status |
| --- | --- | --- | --- |
| SD-03 | "A" | HS256 access JWT (10 minutes, no roles in claims, `kid` rotation) plus a rotating opaque refresh token bound to the session; reuse revokes the session (S1-F02 research.md SD-03). Also closes FND-24 (owner sign-off on refresh tokens). | **APPROVED by the owner** |
| SD-04 | "Đồng ý SD-04" | One-statement check and touch per meaningful request, no throttle; background requests checked but never extend the session. Replaces the throttle in §4.1. | **APPROVED by the owner** |
| SD-05 | "Đồng ý" | HttpOnly cookies; CSRF on every unsafe request including sign-in and registration; CORS allowlist from the environment | **APPROVED by the owner** |
| SD-06 | "A (chủ dự án và trưởng nhóm FE)" | The S1-F02 contract (`specs/002-identity-session/contracts/identity-api.yaml`), its error codes, and HTTP 429 for the registration rate limit, an approved addition to APISPEC §5 | **APPROVED by the owner and the frontend lead** |
| Constitution 2.0.0 | "Chủ dự án chấp nhận (chủ dự án sẽ duyệt PR sau cùng khi đã hoàn thành code)" | The owner accepts the amendment now; formal PR approval follows when the code is complete | **ACCEPTED by the owner**; PR approval pending |

### 2.7 Round 9 (2026-11-21): approvals, `can-duyet.md`

The full answered document is kept verbatim as [05-approval-record.md](05-approval-record.md). Summary:

| Item | Answer (verbatim) | Effect |
| --- | --- | --- |
| 1 Constitution 2.0.0 and 2.0.1 | "Đồng ý" | Constitution 2.0.1 approved; formal PR merge follows |
| 2 Adaptations A1, A2, A5, A6, A7 | "Đồng ý" | Confirmed |
| 3 C6 | "Đã review FND-37, FND-38 và ERD v1 bản 3, chấp thuận, PO review, ngày 21/11/2026" | FND-37, FND-38 closed; ERD v1 revision 3 accepted. FND-28, 29 and the P2/P3 findings not covered |
| 4 Sign-in sequence (C4) | "Đồng ý" | C4 and FND-25 closed |
| 5 S1-F01 engineering choices (D-4) | "Đồng ý" | R1–R16 accepted, including HTTP 405 and 415 |
| 6 `trace.py` change (D-5) | "Đồng ý" | Accepted |
| 7 S1-F02 engineering choices | "Đồng ý" | B1–B12 accepted |
| 8a `error.details` shape | "Đồng ý đề xuất" | `[{"field","code","message"}]` agreed |
| 8b Pagination names | "Đồng ý đề xuất" | `items`, `page`, `size`, `totalElements`, `totalPages` agreed |
| 9 S1-F01 ACs | "Tất cả đều ok" | 41 ACs `ready` |
| 10 S1-F02 ACs, including the nine team proposals | "Tất cả đều ok" | 73 ACs `ready`; the nine proposals are accepted as part of the approved ACs |
| 11 Revise Auth v0.3 | "Chấp nhận, hãy sửa lại đặc tả Auth v0.3" | The team drafts Auth v0.4 for BA review; v0.3 is kept unchanged as history |
| 12 BR-AUTH-147–174 | "Đồng " (read as "Đồng ý") | Work from Auth v0.3 §10.4 until the texts arrive |
| 13 Source set | "Người xác nhận PO, mã xác nhận 211126" | Source lock written with review ref 211126 |

### 2.8 Round 10 (2026-11-21): Auth v0.4

| Item | Instruction (verbatim, relayed by the user) | Effect |
| --- | --- | --- |
| Auth v0.4 | "soạn Auth v0.4, BA ủy quyền cho phép soạn và sử dụng chính thức" | The BA delegates the drafting of Auth v0.4 to the team and authorizes its official use. The team wrote `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md` from rounds 5–9. Version 0.3 is kept unchanged as history. |

**What v0.4 does.** Retires 59 rule IDs, rewords 26 rules without changing their meaning, and adds BR-AUTH-175–206; PR-AUTH-08 is retired, and PR-AUTH-09–12 are added (§0 and §14 of v0.4).

**Limits.**

- The content was written by an AI under delegation. No human has read it yet, so the BA should still read it.
- The trace registry still cites v0.3 until a human gives a review reference for v0.4. The source lock (`docs/traceability/source-lock.json`) may only cover reviewed sources, and v0.3's wording of every rule that Sprint 1 ACs cite is unchanged in meaning in v0.4.

### 2.9 Round 11 (2026-11-21): S1-F04 approvals, `ask-s1-f04.md`

The answered document is kept verbatim as [06-approval-record-s1-f04.md](06-approval-record-s1-f04.md). Approver: "Người duyệt: PO, ngày 21/11/2026".

| Item | Question (short) | Answer (verbatim) | Effect |
| --- | --- | --- | --- |
| S4-1 | Approve the 52 ACs of `specs/004-housing/spec.md` | "A" | All Sprint 1 ACs of S1-F04 `ready`; the 7 Sprint 2 ACs stay `deferred` |
| S4-2 | Approve the ERD v1 §11 handling of FND-28 and FND-29 | "A" | **FND-28 and FND-29 closed by human review (C6).** Housing schema and code may proceed after tasks, analyze and G6 |
| S4-3 | Fixture rows prove Sprint 1 guards only | "A" | Fixture rule accepted |
| S4-4 | Buildings through operations, no seed (Q-08) | "A" | Q-08 reconfirmed |
| S4-5 | PR-RT-03, 04, 05 in Sprint 1 | "A" | Confirmed |
| S4-6 | No audit row for a no-op; REJECTED audit only where a rule requires it | "A" | DA-11 confirmed |
| S4-7 | Inactive guard: any ALLOCATED or CHECKED_IN row (stricter), or only current and future reservations (BR-RM-06) | "B" | **The stricter guard (DA-9) is rejected.** The guard follows BR-RM-06: only reservations that are current or in the future block Inactive. An ALLOCATED row whose period has ended (a no-show) no longer blocks. Whether a CHECKED_IN row past its expected end date, never checked out, is "current" is a team interpretation (CHARTER §6.3.3 "Checkout must be recorded before the assignment is considered terminated"), kept `draft` until the BA confirms it (AC-S1-F04-008-11). |
| S4-8 | Formal approval to move the Sprint 1 ACs to `ready` | "Người duyệt: PO, ngày 21/11/2026" | Gate G4 met for S1-F04 |
| S4-9 | Is an overstaying CHECKED_IN row (expected end passed, never checked out) still "current", so it blocks Inactive (AC-S1-F04-008-11)? | "BA đồng ý AC-008-11" (relayed by the user in chat, 2026-11-21) | AC-S1-F04-008-11 `ready`; ERD v1 §8 interpretation confirmed |

### 2.10 Round 12 (2026-11-21): S1-F04 plan decisions, `ask-s1-f04-plan.md`

The answered document is kept verbatim as [07-approval-record-s1-f04-plan.md](07-approval-record-s1-f04-plan.md). The answers carry no name or date; they were addressed to the roles listed below and relayed by the user on 2026-11-21.

| Item | Addressed to | Question (short) | Answer (verbatim) | Effect |
| --- | --- | --- | --- | --- |
| D-2 | Frontend and backend leads | Housing routes, DTO field names and error codes (`specs/004-housing/contracts/housing-api.md`), including `version` on edits | "A" | Contract **AGREED** as written |
| D-3 | Architect | Reject unknown JSON fields: named forbidden fields per DTO **and** the global Jackson setting | "A" | Both layers approved. The global setting also applies to S1-F02 (AC-S1-F02-010-04). |
| D-4 | Architect | Research R1–R12 and the `housing` / `accommodation` module split, keeping the foreign keys to `user_account` and `student` | "A" | Approved. The S1-F02 schema dependency (DEP-2) stays. |

### 2.11 Round 13 (2026-11-21): S1-F04 analysis follow-up, `ask-s1-f04-analyze.md`

The answered document is kept verbatim as [08-approval-record-s1-f04-analyze.md](08-approval-record-s1-f04-analyze.md). The answers carry no name or date, although the document asked for them; they were addressed to the roles listed below and relayed by the user on 2026-11-21.

| Item | Addressed to | Question (short) | Answer (verbatim) | Effect |
| --- | --- | --- | --- | --- |
| A-1 | PO / BA | Approve the six ACs added by `/speckit.analyze`: field lengths and trimming (AC-S1-F04-001-07, 002-05, 006-09); stale `version`, omitted fields and explicit `null` in edits (AC-S1-F04-001-08, 003-04, 007-05) | "A. Duyệt cả 6" | The six ACs are `ready`; S1-F04 has 53 Sprint 1 ACs `ready` |
| A-2 | Frontend and backend leads | Contract addendum: an omitted field is unchanged; `null` on a required field gives 400; `null` on `description` clears it; maximum lengths after trimming (`code`, `roomNumber`, `floor` 20; `name` 200; `address` 500) | "A. Đồng ý" | Addendum in `specs/004-housing/contracts/housing-api.md` **AGREED** |
| A-3 | S1-F02 implementer or architect | On every request S1-F02 exposes the account's DMS roles as `ROLE_<code>` authorities and the account UUID as the principal name (DEP-1) | "A" | Agreed; S1-F04 task T071 proves it against the real sign-in |
### 2.9 S1-F03 approvals (2026-11-21, `ask8.md`)

The answered document is kept verbatim as [07-approval-record.md](07-approval-record.md).

| Item | Answer (verbatim) | Effect | Status |
| --- | --- | --- | --- |
| D-1a Field matrix | "A" | The S1-F03 field-level authorization matrix is approved, including the cells marked proposal | **APPROVED** |
| D-1b Corrections only on approved profiles | "A" | AC-S1-F03-002-08 | **APPROVED** |
| D-1c Email correction keeps sessions | "A" | AC-S1-F03-002-11 | **APPROVED** |
| D-1d Archived pending profile hidden from the review queue | "A" | AC-S1-F03-004-08 | **APPROVED** |
| D-1e Unapproved profiles visible only to Housing Manager and System Administrator | "A" | AC-S1-F03-005-06 | **APPROVED** |
| D-1f S1-F03 ACs | "Đồng ý"; approver "PO duyệt" | Draft ACs set to `ready` | **APPROVED by the PO** |
| D-2 SD-07 contract | "A"; approver "PO duyệt" | Routes and error codes approved; the frontend lead fixes field names when the OpenAPI file is sent with the plan | **APPROVED by the PO**; frontend field-name review pending |
| D-3 No administrator student creation | "A" | CF-F03-1 stays resolved by Auth v0.4 | **CONFIRMED** |
| D-4 Student Profile Management processes | "Hãy gợi ý cho chúng tôi quy trình cho các việc trên" | The BA asks the team to propose the processes. Proposal in §4.11, sent for approval as `ask9.md`. | **PROPOSAL pending** |
| D-5 Duplicate AC | "A" | AC-S1-F03-002-02 superseded by AC-S1-F02-013-08 | **CONFIRMED** |

### 2.10 Student Profile Management processes (2026-11-21, `ask9.md`)

The answered document is kept verbatim as [08-approval-record.md](08-approval-record.md). Approver: "PO xác nhận".

| Item | Answer (verbatim) | Effect | Status |
| --- | --- | --- | --- |
| P-1 Correction request | "A" | §4.11 P-1 as proposed; reviewed by a System Administrator | **APPROVED** |
| P-2 Own change history | "A" | §4.11 P-2 as proposed; actor shown by role only | **APPROVED** |
| P-3 Notice of administrator changes | "A" | Home notice in Sprint 1; in-app and email notices in Sprint 2 | **APPROVED** |
| P-4 Sprint placement | "B" | **P-1 is also built in Sprint 1**, together with P-2 and the Sprint 1 part of P-3. Only the Sprint 2 notices stay in Sprint 2. | **APPROVED** |

### 2.11 Wording of the new S1-F03 ACs (2026-11-21, `ask10.md`)

The answered document is kept verbatim as [09-approval-record.md](09-approval-record.md). Approver: "PO".

| Item | Answer (verbatim) | Effect |
| --- | --- | --- |
| D-6a Correction request only after approval | "A" | AC-S1-F03-008-04 as written |
| D-6b All or nothing when one field fails | "A" | AC-S1-F03-008-07 as written |
| D-6c Only System Administrators list and decide requests | "A" | AC-S1-F03-008-05, 008-09 as written |
| D-6d History readable in every profile state | "A" | AC-S1-F03-009-05 as written |
| D-6e Notice only for administrator changes | "A" | AC-S1-F03-010-01, 010-03 as written |
| D-6 The 18 ACs | "A" | AC-S1-F03-008-01 to 010-03 set to `ready` |

### 2.12 S1-F03 plan approvals (2026-11-21, `ask11.md`)

The answered document is kept verbatim as [10-approval-record.md](10-approval-record.md). Approver: "PO".

| Item | Answer (verbatim) | Effect |
| --- | --- | --- |
| K-1 ERD v1 revision 4 | "A" | `profile_correction_request`, `student.history_last_viewed_at` and the profile audit-event shape approved; gate G6 passed for them |
| K-2 `account_directory` view | "A" | Approved, documented exception to Constitution IV ("only through that module's public Java `api`"): the student module may read this one identity view in SQL |
| K-3 New routes, field and codes | "A"; approver "PO" | The four P-1 to P-3 routes, `adminChangeNotice`, `CORRECTION_REQUEST_ALREADY_OPEN` and `CORRECTION_REQUEST_STATE_CONFLICT` approved; history GET records the view time |
| K-4 Field names of the SD-07 routes | "A" (addressed to the frontend lead; no name given) | Field names in `specs/003-student-accounts/contracts/student-api.yaml` accepted |
| K-5 Changes carried into S1-F02 | "A" | S1-F02 tasks T097 to T099 added: field-level profile audit with `actorRole`; review queue hides Inactive accounts; `AccountLifecycle#reactivate` and `AccountAdministration#correctEmail` |

### 2.13 S1-F03 analysis findings (2026-11-21, `ask12.md`)

The answered document is kept verbatim as [11-approval-record.md](11-approval-record.md). Approver: "PO".

| Item | Answer (verbatim) | Effect |
| --- | --- | --- |
| R-1 History before approval | "A" | Reading one's own profile history is part of viewing one's own profile. AC-S1-F02-013-01 reworded (meaning unchanged); S1-F02 task T100 opens the history operation in the pre-approval allowlist. |
| R-2 BR-AUTH-29 in Sprint 1 | "A" | BR-AUTH-29 is not applicable to AC-S1-F03-004-01 in Sprint 1 (no Google linking yet): removed from the AC's tested rules, to be re-added in Sprint 2. AC wording unchanged. |
| R-3 Duplicate ACs | "A" | AC-S1-F03-002-01 and 005-04 both kept; one test covers both |

## 3 Research: CSRF, CORS and Google SSO (delegated in Q-03 and Q-16)

All checks were made on 2026-11-20 and 2026-11-21 against official sources.

| # | Finding | Source |
| --- | --- | --- |
| R-1 | `onrender.com`, `vercel.app`, `netlify.app`, `pages.dev` and `github.io` are public suffixes. Every subdomain under them is a separate site. | Public Suffix List |
| R-2 | `SameSite=Lax` cookies are sent cross-site only on a top-level navigation that uses a safe method (GET). `Strict` cookies are never sent cross-site. | MDN, `Set-Cookie`, SameSite |
| R-3 | Spring keeps the OAuth2 authorization request (`state`, PKCE verifier) in the HttpSession by default (`HttpSessionOAuth2AuthorizationRequestRepository`). | Spring Security 6.5, OAuth2 Client, Authorization Grant Support |
| R-4 | Spring Security 6.5 configures CSRF for single-page apps with `CookieCsrfTokenRepository.withHttpOnlyFalse()` and a custom `SpaCsrfTokenRequestHandler`. The shorter `csrf.spa()` is not in 6.5. | Spring Security 6.5, CSRF, Single-Page Applications |
| R-5 | Google is authoritative for an email only when it ends in `@gmail.com`, or when `email_verified` is true and `hd` is set. Use `sub` as the identifier. | Google Identity, "Verify the Google ID token"; Google OpenID Connect |
| R-6 | Confidential clients can enable PKCE through `requireProofKey` or a request customizer. | Spring Security 6.5, Authorization Grant Support |
| R-7 | `CookieCsrfTokenRepository.setCookieCustomizer(Consumer<ResponseCookieBuilder>)` is available. `setCookieDomain` has been deprecated since 6.1. | Spring Security 6.5 API, `CookieCsrfTokenRepository` |
| R-8 | "Cookies do not provide isolation by port." | RFC 6265 §8.5 |
| R-9 | Spring Boot 3.5 uses Hibernate 6.6 (`hibernate-core` 6.6.x). Hibernate 6.6 supports `@FilterDef(autoEnabled = true)`, which makes a filter active in every session. Filters apply to entity queries "but not to direct fetching, unless otherwise configured using the `applyToLoadByKey` flag", so `applyToLoadByKey = true` is needed for loads by id. Entities already held in the persistence context are returned without the filter. | Hibernate ORM 6.6 User Guide, Filters; Spring Boot 3.5 dependency versions |
| R-10 | Hibernate's built-in `@SoftDelete` (since 6.4) is the recommended native soft delete, but the 6.6 guide describes no runtime way to read deleted rows. It therefore cannot provide the bypass the BA requires. | Hibernate ORM 6.6 User Guide, Soft Delete |
| R-11 | Redirect URIs must use HTTPS, but "Localhost URIs (including localhost IP address URIs) are exempt from this rule." | Google, OAuth 2.0 for Web Server Applications, redirect URI validation |

### 3.1 How cookie and CSRF settings can break SSO

1. If the cookie for the login exchange is `SameSite=Strict`, it is not sent when Google redirects back, so the login fails. Use `Lax` (R-2, R-3).
2. If the callback uses `response_mode=form_post`, it becomes a cross-site POST, which the CSRF filter rejects and which carries no Lax cookies. Keep the default GET callback.
3. A fully stateless configuration breaks the default session-based authorization request storage. Keep a short session for the login exchange only.
4. A frontend and API on different sites turn every API cookie into a third-party cookie, which some browsers block. **BQ-03 avoids this:** `app.example.com` and `api.example.com` are the same site.

### 3.2 Cookie, CSRF and CORS setup for the chosen topology (BQ-03)

- **Same site, different origins.**
  - Cookies set by `api.example.com` are first-party, and both `Lax` and `Strict` cookies are sent on `fetch` calls from `app.example.com`.
  - **CORS is still required**, because the origins differ.
- **CORS.**
  - Read an explicit allowlist from the environment (`DMS_CORS_ALLOWED_ORIGINS`, for example `https://app.example.com`).
  - Set `allowCredentials=true`.
  - Allow the methods GET, POST, PUT, PATCH, DELETE and OPTIONS.
  - Allow the headers `Content-Type`, `X-XSRF-TOKEN` and `X-Background-Request`.
  - Never use `*`.
- **CSRF cookie.**
  - JavaScript on `app.example.com` cannot read a host-only cookie set by `api.example.com`.
  - The `XSRF-TOKEN` cookie is therefore set with `Domain=<parent domain>`, taken from `DMS_COOKIE_DOMAIN`, through `setCookieCustomizer` (R-7). It stays non-HttpOnly, `Secure` and `SameSite=Lax`.
- **Local development.**
  - `localhost:5173` and `localhost:8080` are the same site.
  - Cookies are shared across ports (R-8), so no cookie domain is needed.
  - CORS lists `http://localhost:5173`.
- **Shared dev and production** are deferred (BQ-14). When they arrive they need the real parent domain, with `api.*` and `app.*` DNS records.
  - A bare `*.onrender.com` backend cannot share cookies with a frontend on another host (R-1).

### 3.3 Local-only setup for Sprint 1 (BQ-14)

- The frontend dev server (for example `http://localhost:5173`) and the backend (`http://localhost:8080`) are the same site, and cookies are shared across ports (R-8). No cookie domain is set.
- CORS allows `http://localhost:5173` with credentials.
- The `Secure` cookie attribute comes from configuration (`DMS_COOKIE_SECURE`): `false` in the `local` profile, `true` everywhere else. This avoids relying on whether each browser accepts `Secure` cookies from `http://localhost` (**UNVERIFIED** per browser).
- The Google OAuth client registers `http://localhost:8080/login/oauth2/code/google`. Google exempts localhost from its HTTPS rule (R-11).
- Deployment to Render and Neon (F-08) is deferred.

## 4 Designs under delegated authority (current version)

These are **proposals** built on the decisions above. The BA may override any of them.

### 4.1 Session and token model (BR-AUTH-12–24, 26, 31; Q-03, BQ-01–03)

> **Round 8 (2026-11-21).** The owner approved SD-03 to SD-06 (§2.6). Where they differ from this table, they win: no roles in the access JWT; no once-a-minute activity throttle; CSRF also on sign-in and registration.
>
> **Round 6 (2026-11-21).** The "Sign-in" and "Account resolution" rows below describe Google-only sign-in and are **superseded** for Sprint 1 by password sign-in (§4.10). They remain the starting point for Google linking in Sprint 2, minus binding by email (BQ-28). The session, JWT, refresh, CSRF, logout and revocation rows still apply.

| Element | Design |
| --- | --- |
| Sign-in | The frontend sends the browser, as a top-level navigation, to `https://api.<domain>/oauth2/authorization/google`. Spring OAuth2 Login requests the scopes `openid email profile` with `state`, `nonce` and PKCE. The callback is `https://api.<domain>/login/oauth2/code/google` (query-mode GET), registered in the Google console for each environment. A short HttpSession exists only for this exchange; its cookie is `HttpOnly; Secure; SameSite=Lax` and the session is invalidated after success. On success, DMS redirects to the configured `DMS_FRONTEND_BASE_URL` only, never to a redirect target supplied in the request. |
| Account resolution | First look up the account by (`iss`, `sub`). If none is found, match the email case-insensitively against accounts with no Google identity bound yet, and **require `email_verified=true`** (BQ-01 does not distinguish Gmail from Workspace). The account must be Active and have at least one role. **First-sign-in confirmation (BQ-16):** before binding, DMS keeps the pending binding only in the short login session and redirects to a frontend confirmation page showing the account's name and student ID (or staff display name). *Yes* (`POST`, CSRF-protected) writes the binding, which is atomic under a unique (`iss`, `sub`) constraint and audited, then opens the DMS session. *No* discards the pending binding, audits `IDENTITY_BINDING_DECLINED` and signs the user out. An unconfirmed binding expires with the login session. Never create an account (BR-AUTH-88). |
| DMS session record | A server-side row: `sid`, account, `created_at`, `last_activity_at`, `revoked_at`, reason. **No optimistic `version` column**; every update is a conditional single-column update (amended 2026-11-21, audit FND-38; ERD v1 §11). It is created only after re-reading the account under `FOR SHARE`, which confirms it is still Active and has at least one role, so a concurrent deactivation cannot be missed (audit FND-37). |
| Access JWT | Signed by DMS, valid for about 10 minutes, carrying the account id and `sid`. Cookie `access_token`: host-only, `HttpOnly; Secure; SameSite=Lax; Path=/api`. |
| Per-request check | Validate the JWT, then look up `sid`. Reject the request if the session is revoked, idle for more than 30 minutes, **or its account is no longer Active**. All three conditions are checked in one query (amended 2026-11-21, audit FND-37). Otherwise update `last_activity_at` with a conditional update (`… WHERE id = sid AND revoked_at IS NULL`, at most once a minute), **unless** the request carries `X-Background-Request: true` (BQ-02). |
| Refresh | An opaque token, stored hashed, belonging to one session, rotated on every use. Rotation is a conditional update (`… SET rotated_at = now WHERE token_hash = h AND rotated_at IS NULL AND revoked_at IS NULL`). If **no row** is updated, the token is being reused, so the session is revoked. Two parallel refreshes therefore cannot both succeed (amended 2026-11-21, audit FND-38). A refresh **does not** count as activity (BQ-02). Cookie `refresh_token`: host-only, `HttpOnly; Secure; SameSite=Strict; Path=/api/auth/refresh`. |
| CSRF | `CookieCsrfTokenRepository.withHttpOnlyFalse()` with a domain customizer and `SpaCsrfTokenRequestHandler` (§3.2). The frontend sends `X-XSRF-TOKEN` on every unsafe method. |
| Logout | `POST /api/auth/logout` revokes the current session only, clears the cookies and returns 204. The Google session is left alone. |
| Deactivation and role change | Revoke every session of the account (BR-AUTH-26, 31) in the same transaction as the account change, using a conditional bulk update (`… WHERE account_id = ? AND revoked_at IS NULL`). Sessions are never loaded and re-flushed as whole entities, which could undo a revocation (audit FND-38). Lock order: the `role` row `SYSTEM_ADMINISTRATOR`, then the account row. Isolation is READ COMMITTED, and the last-administrator count is re-run after the locks (audit FND-31; ERD v1 §11). |
| Configuration | `DMS_JWT_SIGNING_KEY`, `DMS_FRONTEND_BASE_URL`, `DMS_CORS_ALLOWED_ORIGINS`, `DMS_COOKIE_DOMAIN` (unset locally), `DMS_COOKIE_SECURE` (`false` only in `local`), `DMS_BUSINESS_TIMEZONE` (default `Asia/Ho_Chi_Minh`) and the Google client id and secret. Startup fails if a required secret is missing. |

### 4.2 Read permissions (Q-13)

| Data | Housing Mgr | Accommodation | Finance | Maintenance | Sys Admin | Student |
| --- | --- | --- | --- | --- | --- | --- |
| Building and room directory | ✓ | ✓ | ✓ | ✓ | — | — (own room, from Sprint 2) |
| Room-type details and current capacity | ✓ | ✓ | ✓ | — | — | — |
| Current rent of a room type | ✓ | ✓ | ✓ | — | — | — (own room, from Sprint 2) |
| Rent history and pending schedules | ✓ | — | ✓ | — | — | — |
| Capacity-version history | ✓ | — | — | — | — | — |
| Occupancy dashboard | ✓ | ✓ | — | — | — | — |
| Room, room-type and building audit log | ✓ | — | — | — | — | — |
| Account and role audit log | — | — | — | — | ✓ | — |

### 4.3 Students (Q-10, BQ-04, BQ-09)

**Fields**

- Account: login email, which per Q-02 and BQ-01 is the email of the Google account used to sign in; it is unique and compared case-insensitively. Also classification, status, and at most one active Google binding (`iss`, `sub`), kept in the `ACCOUNT_IDENTITY` table (§4.9).
- Profile: `student_id` (required, unique, immutable), `full_name` (required), `phone`, `faculty`, `academic_program`, `enrollment_status` (STUDYING, ON_LEAVE, GRADUATED or WITHDRAWN) and `gender` (optional; **confirmed**, BQ-09).
- `dob` and `address` are excluded.

**Search**

- Allowed for every staff role.
- **Finance and Maintenance** receive only `student_id`, `full_name` and email (BQ-04). Other staff roles receive the full profile.
- Filters: `studentId` (exact or prefix); `name` (contains, case- and accent-insensitive); `email` and `phone` (contains); `faculty`, `program`, `enrollmentStatus`, `gender` and account `status` (multi-value).
- Different fields combine with **AND**; several values of one field combine with **OR**.
- Pagination and sorting follow APISPEC §7.

**Edit**

- These follow Auth §10.4.
- System Administrator may change `full_name`, email, `faculty`, `academic_program`, `enrollment_status` and `gender`.
- A student may change only their own `phone`.
- `student_id` and the Google identity can never be changed.

### 4.4 Buildings and floors (Q-08, BQ-06)

| Item | Design |
| --- | --- |
| Attributes | `code`: required, unique case-insensitively among **non-deleted** buildings, both Active and Inactive. Enforced by a partial unique index on `lower(code)` where `is_deleted = false`. `address`: **required**. `floor_count`: a positive integer. |
| Statuses | Active or Inactive, plus a separate soft-delete marker: `is_deleted`, `deleted_at`, `deleted_by` (BQ-06a; platform filter in §4.8). |
| Edit | All three attributes are editable (Housing Manager). A new code must stay unique. `floor_count` cannot drop below the highest numbered floor that has a room. |
| Deactivate | Allowed only when every room in the building is Inactive (BQ-06b). An Inactive building receives no new rooms. |
| Reactivate | Allowed (BQ-06c). The code stays reserved while the building is Inactive, so reactivation never collides. |
| Delete *(confirmed, BQ-12)* | A soft delete (`deleted_at`, `deleted_by`) by Housing Manager, allowed **only if the building has never had a room**. Rooms are never deleted (BR-RM-13) and must belong to an existing building (BR-RM-02). A deleted building disappears from every list, frees its code for reuse, and cannot be restored. |
| Floors | No separately managed floor entity. A room stores its floor as **VARCHAR** (BQ-06e). The value must be an integer string from `1` to `floor_count`. No other labels are accepted (confirmed, BQ-13); the column stays text so a later change needs no migration. The floor stays immutable on the room (BR-RM-35). |
| Audit | Every mutation records actor, time, and old and new values. |

### 4.5 Initial administrator and staff seed (Q-04, Q-05, BQ-10)

> **Round 6.** The bootstrap administrator and seeded staff now also need an initial password. Proposal in §4.10; the administrator part is BQ-33.

- **Initial administrator.**
  - `DMS_BOOTSTRAP_ADMIN_EMAIL` (plus an optional name) is read once at startup.
  - If bootstrap is not yet complete, DMS creates an Active Staff account with the System Administrator role, audits the action and marks bootstrap complete.
  - The Google identity binds at that person's first sign-in.
  - On later starts the variable is ignored and the attempt is audited. A second administrator is never created (BR-AUTH-85, 86).
- **Staff seed.**
  - Housing Manager and Accommodation Staff accounts are created only under the `local` and `shared-dev` profiles. Production never seeds staff (**confirmed**, BQ-10).
  - Their emails come from the environment.
  - Each seeded account is audited as created by `SEED`.

### 4.6 ERD v1 (Q-14)

ERD v1 is redrawn directly from Room v0.4, Auth v0.3 and this record, as a **Mermaid `erDiagram` in the repository**. The Liquibase migrations follow it. **Drafted:** [erd-v1.md](../../design/erd-v1.md).

It must include ROOM_ASSIGNMENT with the full status lifecycle even though allocation is Sprint 2, because two Sprint 1 features already read it:

- PR-RM-03 must refuse Inactive while capacity-reserving assignments exist (BR-RM-06);
- the dashboard counts reservations (§4.7).

It should also include:

- an `ACCOUNT_IDENTITY` table that holds Google bindings with their history (§4.9), instead of `iss` and `sub` columns on the account, so the Sprint 2 correction procedure needs no schema migration;
- the soft-delete columns, on BUILDING only (§4.8).

The restored PNGs remain only as history.

### 4.7 Occupancy dashboard (Q-07, BQ-07)

- Built in Sprint 1. Housing Manager and Accommodation Staff may read it.
- Data is read when the dashboard is opened, and a refresh action re-reads it.
- **Per room:** building code, floor, room number, room status, room-type name and status, current capacity, *reserved* and *free*.
  - *Reserved* = Allocated + CheckedIn assignments whose period covers today, in the business timezone.
  - *Free* = capacity − reserved.
- **Per building:** totals of the same figures.
- Filters: building, room status.
- Reserved is 0 until allocation arrives in Sprint 2. Tests must still cover non-zero cases with fixture data.

### 4.8 Platform soft-delete filter (PLAT-1)

Location: `vn.edu.hust.dmhust.platform.persistence.softdelete`, inside the `platform` folder. Every module may use it; `platform` imports no business module, and the ArchUnit rule from `architecture.md` enforces that.

| Part | Design |
| --- | --- |
| Base entity | `SoftDeletableEntity`, a `@MappedSuperclass` with `is_deleted` (`NOT NULL DEFAULT false`), `deleted_at` and `deleted_by`. It has a `markDeleted(actorId, Instant)` method and **no** undelete method (BQ-12: no restore). |
| Filter definition | One `@FilterDef(name = "softDelete", defaultCondition = "is_deleted = false", autoEnabled = true, applyToLoadByKey = true)` in the platform package (R-9). |
| Entity opt-in | Each soft-deletable entity extends the base class and carries `@Filter(name = "softDelete")`. Whether `@Filter` is inherited from a `@MappedSuperclass` is **UNVERIFIED**, so each entity annotates it explicitly, and an ArchUnit rule checks that every `SoftDeletableEntity` subclass has the annotation. |
| **Method 1: automatic filter** | Nothing to call. The filter is active in every Hibernate session (`autoEnabled`), so every JPQL, Criteria and Spring Data derived query, and every load by id (`applyToLoadByKey`), excludes deleted rows. |
| **Method 2: bypass** | `SoftDeleteBypass.includingDeleted(Supplier<T>)`: disables the filter on the current session, runs the supplier, and re-enables the filter in `finally`, including when an exception is thrown. It is meant for audit and history reads. It runs in its own read-only transaction, so deleted entities loaded during the bypass do not stay in a shared persistence context (R-9 caveat). |
| Deletion | Repositories for soft-deletable entities extend a platform base repository that exposes no `delete*` methods. Use cases call `markDeleted`, so a hard delete is impossible through repositories. |
| Database | Partial unique indexes skip deleted rows, for example the building code (§4.4). |
| Tests | A PostgreSQL Testcontainers test proves that a JPQL list excludes deleted rows, `findById` excludes deleted rows, the bypass includes them, and the filter is re-enabled after the bypass even on an exception. |

Known limits, to be documented in code:

- Native SQL queries are not filtered. Any native query must add `is_deleted = false` itself.
- `@ManyToOne` associations are not filtered: a live row that references a deleted row still loads it. This is acceptable now, because a building with rooms cannot be deleted.

**Rejected alternatives:**

- Hibernate `@SoftDelete` has no bypass (R-10).
- `@SQLRestriction` is static and cannot be switched off.

**Scope.** Only entities with an approved delete operation carry `is_deleted`; today that is BUILDING only. Rooms, room types and accounts keep their no-delete rules (BR-RM-13, BR-RT-27, BR-AUTH-68). See BQ-17.

### 4.9 Correcting a wrong identity binding (proposal for BQ-15)

> **Superseded 2026-11-21 (BQ-28, BQ-29g).** Google is linked only by the signed-in owner of the account, and profile approval replaces the check-in identity check. Kept as history.

**Context.** Under BQ-01, the first person who signs in with a matching, verified Google email binds the account. The BA will verify identity at check-in in Sprint 2. A wrong binding means someone other than the student holds the account.

**Detection, at check-in (Sprint 2).**

- Accommodation Staff check the student's physical ID against the DMS profile (`student_id`, `full_name`).
- The screen also shows the Google email currently bound and when it was bound.
- The student confirms that the email is theirs. If not, staff record an *identity mismatch report* on the account and do not complete check-in.

**Correction steps:**

1. **Contain.** The System Administrator deactivates the account (PR-AUTH-04). This revokes every session at once (BR-AUTH-26), so the wrong holder loses access.
2. **Unbind.** The System Administrator runs a separate **exceptional operation**, "Reset identity binding". It requires its own permission and a mandatory reason, and it does not appear in the normal account-edit screen.
   - The current binding is closed (`unbound_at`, `unbound_by`, `reason`) and is kept, never deleted.
   - That (`iss`, `sub`) is marked *blocked* for this account so it cannot bind again.
   - If the login email was wrong, it is corrected (uniqueness rules BR-AUTH-143–146 apply).
3. **Restore.** The administrator reactivates the account (PR-AUTH-05). The real student then signs in with their own Google account, and the normal binding rule applies.
4. **Review.** The administrator reviews the audit events the account produced between the wrong binding time and the reset (for example phone changes, and in Sprint 2 applications or payment uploads), reverts what is needed, and records an incident note.
5. **Audit.** Every step is audited with actor, time and reason (BR-AUTH-157, 161).

**Data model.** `ACCOUNT_IDENTITY` (`account_id`, `iss`, `sub`, `email_at_binding`, `bound_at`, `unbound_at`, `unbound_by`, `reason`, `status` ACTIVE / REVOKED / BLOCKED). A unique index on (`iss`, `sub`) covers ACTIVE rows, and each account has at most one ACTIVE row. ERD v1 includes this table (§4.6).

**Rule alignment.**

- BR-AUTH-155 forbids changing an identity binding "through normal DMS operations".
- BR-AUTH-156 sends replaced identities to "exceptional administrative handling outside normal DMS workflows".
- This proposal is that exceptional handling, as a restricted and audited operation. It is preferred over a database script run by a technical operator, which would leave no audit trail and is easy to get wrong.
- **Approved by the BA (BQ-16).**

**First-sign-in confirmation (adopted, BQ-16).** Before binding, DMS shows "This DMS account belongs to <name>, student ID <id>. Is this you?" Answering *No* signs the user out without binding. The flow is in §4.1. This catches honest mistakes, not deliberate misuse; the check-in procedure above covers the rest.

### 4.10 Password sign-in, registration and profile approval (proposal, round 6)

Built on BQ-25–BQ-30. Items marked *proposal* need confirmation; the rest restate decisions.

| Element | Design |
| --- | --- |
| Registration | Anyone may register with any email and a password (BQ-26, BQ-31). A duplicate email is reported plainly (BQ-35, AR-7), and registrations from one source address are rate-limited (*proposal:* 10 per hour, configurable). Someone else's email: AR-6 procedure (BQ-32); email verification in Sprint 2. The account is classified **Student**, holds the Student role and is Active (BR-AUTH-58, 61, 93). Email is trimmed and unique case-insensitively across all accounts, Active and Inactive (BR-AUTH-143–146). Registration does not open a session (*proposal*). Staff accounts are never self-registered. |
| Password storage | Only a salted, adaptive one-way hash is stored (WBS 1.06 "Passwords hashed"). The algorithm is an engineering choice made in the plan. Passwords never appear in logs, audit rows or responses. |
| Password policy | 8–64 characters; no composition rules; common passwords rejected (BQ-27a) |
| Sign-in | Email and password. Unknown email and wrong password give the same response (BQ-27d). The account must be Active and hold a valid role (BR-AUTH-03). A session is then created exactly as in §4.1. |
| Lockout | Five consecutive failures lock password sign-in for the account for 15 minutes on the injectable clock; a success resets the counter (BQ-27d). The failure count is updated atomically. During a lock the response is the same generic error (*proposal*). |
| Password change | Needs the current password; revokes all the account's other sessions and keeps the current one (BQ-27b) |
| Administrator reset | A System Administrator sets a generated temporary password, shown once. The account must change it at its next sign-in; until then only change-password and logout are allowed. All the account's sessions are revoked by the reset (*proposal*). |
| Initial administrator | `DMS_BOOTSTRAP_ADMIN_EMAIL` plus `DMS_BOOTSTRAP_ADMIN_PASSWORD`, read once; the password must be changed at first sign-in; without the password, or with one that breaks the policy, no administrator is created (**confirmed**, BQ-33) |
| Seeded staff | Passwords from the environment, development profiles only (BQ-23) |
| Profile approval state | A Student account's profile is NOT_SUBMITTED, PENDING, APPROVED or REJECTED. Until APPROVED the student may only view and edit their own profile, submit it, change the password and sign out (BQ-29c). Staff accounts have no approval state (BQ-29a). |
| Profile submission | Required: Student ID and full name. Optional: phone, faculty, academic program, enrollment status, gender (values per A-4). Student ID is unique across Student profiles that are PENDING or APPROVED (*proposal*; BR-AUTH-142). |
| Review | Only a Housing Manager approves or rejects (BQ-29b). A rejection needs a reason; the student may edit and resubmit without limit (BQ-29d). An approval applies only to the version the reviewer saw: a stale approval is refused (*proposal*). Approval takes effect on the student's next request; no new sign-in is needed (*proposal*). |
| After approval | The Student ID is immutable; name and email are corrected only by a System Administrator; the student edits only the phone number (BQ-29f; BR-AUTH-158, 159) |
| Google linking (Sprint 2) | A signed-in user links a personal Google account from the profile page. The Google email need not match. (`iss`, `sub`) is unique across accounts. Users cannot unlink (BQ-28). Google sign-in works only for linked identities and never creates an account (BR-AUTH-88). |
| Audit | Registration, sign-in lockout, password change, administrator reset, profile submission, approval and rejection, and (Sprint 2) linking are audited |

### 4.11 Student Profile Management processes (approved 2026-11-21, §2.10)

Requested by the BA in D-4 ("Hãy gợi ý cho chúng tôi quy trình cho các việc trên"). **Approved by the PO** (§2.10), with P-1 moved into Sprint 1 (P-4 B). It fills GAP-AUTH-07 without assigning text to the missing BR-AUTH-147–174.

**P-1 Correction request (student asks the administrator to correct a field).**

1. A student with an APPROVED profile opens "Request a correction" and chooses one or more fields that only a System Administrator may change: full name, email, faculty, academic program, enrollment status, gender. Student ID and phone are excluded (Student ID: exceptional handling, BR-AUTH-160; phone: the student edits it directly).
2. The student enters the proposed value for each field and a reason (required), and submits. At most one open request per student.
3. A System Administrator sees open requests, oldest first, and approves or rejects each one with a reason.
4. Approval applies the values through the normal correction operation, with all its checks (for example email uniqueness). If a check fails, the request stays open and the administrator sees why.
5. The student sees the request state (Open, Approved, Rejected) and the reason. Every step is audited.

**P-2 Own change history.**

- A student sees the changes to their own profile, newest first: time, field, old and new value, and who made the change **by role only** (the student, a Housing Manager, a System Administrator), never the staff member's name.
- It covers submission, approval or rejection (with reason), administrator corrections, phone updates and correction requests.
- It is read from the existing audit trail; credentials and security events are not shown.

**P-3 Notice of administrator changes.**

- Sprint 1: the student home shows "Your profile was changed by an administrator on <date>" until the student opens the change history.
- Sprint 2: in-app notifications (WBS 2.08) and, once an email service exists, an email.

**Sprint placement (P-4 B):** P-1, P-2 and the Sprint 1 part of P-3 in Sprint 1; in-app and email notices in Sprint 2.

## 5 Accepted risks and exceptions

| ID | Decision | Rule affected | Risk | Mitigation kept |
| --- | --- | --- | --- | --- |
| AR-1 | **Retired 2026-11-21 (BQ-28):** BQ-01: any Google account binds by email | R-5 (Google guidance) and BR-AUTH-05/42/92 ("verified" identity) | If Google is not authoritative for an address, for example a non-Gmail consumer account whose mailbox has changed hands, someone other than the student could bind first to a provisioned account. | `email_verified=true` is required; binding happens once and is audited; administrators can see binding status and time; identity is verified at check-in in Sprint 2 (BQ-15); the correction procedure in §4.9 is approved (BQ-16); the first-sign-in confirmation screen catches honest mistakes. |
| AR-2 | BQ-05: block transitions to Available | BR-RM-50, 51 | Any room moved to UnderMaintenance or Inactive in Sprint 1 stays there until the maintenance module exists. | Code marked `TODO(maintenance)`. Use disposable rooms in demos. |
| AR-3 | Q-05 and BQ-10: seed staff accounts | BR-AUTH-41 | Bypasses administrator provisioning. | Restricted to `local` and `shared-dev` profiles and audited as `SEED`. |
| AR-5 | **Retired 2026-11-21 (BQ-28):** BQ-19: no in-application recovery if the sole bootstrap administrator is wrongly bound in Sprint 1 | BR-AUTH-64, 156 | Nobody can remove a wrong holder of the only administrator account. | Sprint 1 runs on localhost only (BQ-14); recovery is recreating the database; an audited operator runbook is required before any shared deployment. |
| AR-6 | BQ-32: no email-ownership check in Sprint 1 | BR-AUTH-143, 144 (an email stays reserved even on an Inactive account) | Someone registers first with another person's email and blocks the real owner. | Profile approval stops the impostor using DMS; the documented recovery (§2.5 BQ-32) frees the email; every step audited; email verification in Sprint 2. |
| AR-7 | BQ-35: registration reveals that an email is in use | BQ-27d (sign-in hides it) | Outsiders can test whether an email has an account. | Rate limit on registration per source address; sign-in responses stay identical. |
| AR-4 | BQ-06a: buildings can be deleted | No prior BA rule; the general no-delete posture (BR-RM-13, BR-RT-27, BR-AUTH-68) | History loss if deletion is too permissive. | Soft delete, only for buildings that never had a room, with no restore (confirmed, BQ-12). Uses the platform filter (§4.8). |

### 5.1 Conflict CF-21: sign-in method (BQ-20), resolved 2026-11-21

**Resolved by BQ-25 (owner confirmation, round 6).** The rows below record what the decision replaces. Constitution Principle III needs an amendment (drafted as 2.0.0, pending owner approval by PR), and the BA must revise Auth v0.3. Until the BA revises it, the affected BR-AUTH rules are marked `disputed` in the trace registry.

Original analysis: the BQ-20 answer was not an exception that could be recorded as an accepted risk. It reversed the sign-in model, so it was recorded as a conflict and applied nowhere until the owner confirmed it.

| Item it contradicts | Source |
| --- | --- |
| BA's own round-1 answer "Có" to removing change-password and password hashing (DEC-01) | §1 Q-01 |
| Owner decision of 2026-11-11: "Google OpenID Connect is the identity provider/protocol choice … Provider selection is settled." | `backend/docs/ba/README.md` §Confirmed decisions |
| Auth v0.3 out of scope: "Local username/password authentication."; BR-AUTH-01, 46, 73, 78 ("University SSO is DMS's only supported normal authentication method"), 79 ("must not provide local-password fallback") | Auth v0.3 §1.2, §2.5, §10.2 |
| Account provisioning: students are created by a System Administrator with their profile data (PR-AUTH-08, BR-AUTH-138); BQ-20 introduces self-entered profiles approved by "người quản lý" | Auth v0.3 §9 |
| Decisions built on Google-only sign-in: Q-02 binding by email, BQ-01, BQ-16 first-sign-in confirmation, BQ-15 identity check at check-in, AR-1, the §4.9 correction procedure | §1, §2, §4.1, §4.9 |
| Constitution 1.0.0 Principle III: "There MUST be no local password, password-change or password-reset endpoint." | `.specify/memory/constitution.md` |

**What it agrees with.** WBS 1.06 ("Login, change password … Passwords hashed") and WBS 2.03 ("password change works") in the original Sprint CSV.

**Effect until resolved.**

- Session rules (BR-AUTH-12–31), authorization, classification and last-administrator rules are independent of the sign-in method and stay valid.
- Sign-in, first binding, password absence, outage behavior and student provisioning acceptance criteria are `blocked` by CF-21 in the trace registry.
- AR-1 and FND-35 would disappear if Google is linked only from an already signed-in session (BQ-28 option A).
- If confirmed, the constitution needs a governed amendment (MAJOR change to Principle III), and the BA must revise Auth v0.3 (PR-AUTH-01, 03, 07, 08 and the BRs above).

## 6 Remaining open questions for the BA

| ID | Question | Blocks |
| --- | --- | --- |
Rounds 1–7 are answered (§1–§2.5), except as listed. Still open:

| Item | Blocks |
| --- | --- |
| Texts of BR-AUTH-147–149, 151–153 and 162–174 (the BA is reviewing them). | Final wording of student-profile rules |
| Real domain and hosting (BQ-14, deferred) | Shared-dev and production only |
| BA reading of Auth v0.4 and a review reference for it (§2.8) | Moving the registry and source lock to v0.4 |

## 7 Current Sprint 1 scope

| Area | Sprint 1 | Notes |
| --- | --- | --- |
| Platform foundation (F-01–F-07), including CORS, CSRF and cookie configuration and the soft-delete filter | **IN** | §3.3, §4.1, §4.8. Local environment only (BQ-14). |
| ERD v1 (Mermaid) and migrations, including ROOM_ASSIGNMENT | **IN** | ERD drafted in `backend/docs/design/erd-v1.md`; migrations are next |
| Registration, password sign-in, password change, administrator reset, session and logout | **IN** (BQ-25–BQ-30) | §4.1 session rows, §4.10 |
| Student profile submission and Housing Manager approval | **IN** (BQ-29) | §4.10 |
| Google linking and Google sign-in; self-service password reset by email | OUT, Sprint 2 (BQ-30) | §4.10 |
| Initial administrator (PR-AUTH-07) and staff seed (dev only) | **IN**; administrator initial password BQ-33 | §4.5, §4.10 |
| Manual student creation by an administrator (PR-AUTH-08 A) | **REPLACED** by self-registration and profile approval (BQ-26, BQ-29e) | §4.10 |
| Student search and edit | **IN** | §4.3 |
| Student archive = deactivation (PR-AUTH-04) and reactivation (PR-AUTH-05) | **IN** | BQ-08 |
| Buildings: create, edit, deactivate, reactivate, soft delete | **IN** | §4.4. Delete rules confirmed (BQ-12). |
| Room types (PR-RT-02, 03, 04, 05) | **IN** | — |
| Rooms (PR-RM-01, 02, 03) | **IN** | Transitions to Available are blocked (AR-2) |
| Occupancy dashboard | **IN** | §4.7 |
| Read permissions | **IN** | §4.2 |
| Rent schedule and type reassignment (PR-RT-01, PR-RM-05) | OUT, Sprint 2 | Q-11 |
| Allocation, check-in, checkout (including the BQ-11 rule) | OUT, Sprint 2 | Q-15 |
| Staff provisioning and roles (PR-AUTH-03, 06) | OUT, Sprint 2 | Q-05, BQ-23 |
| Student CSV/XLSX import | **DROPPED** (BQ-34) | — |
| Email verification at registration | OUT, Sprint 2 (BQ-32) | AR-6 |
| Identity verification at check-in and the wrong-binding correction | **DROPPED** (BQ-29g) | §4.9 superseded |
| Shared-dev and production deployment (F-08) | OUT, deferred | BQ-14 |
