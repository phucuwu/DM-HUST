# Feature Specification: S2-F24 Frontend room allocation and residency

**Feature Branch**: `docs/fe-s2-f14-spec`

**Created**: 2026-12-31

**Status**: Approved by the frontend lead (G4), 2026-12-31, the user's message "Duyệt spec". G5 passed 2026-12-31 ("Duyệt cả hai"). The open items below stay open until their owner answers.

**Input**: WBS 2.05 on the frontend (2.05 is "Fullstack"): Accommodation Staff allocate rooms, record check-in, transfer and checkout, and handle cancellations and clearances; students see their room and ask to cancel before arrival.

**Governing documents**:

- Constitution 2.4.0, Principle X.
- Contract consumed: `specs/014-s2-allocation-residency/contracts/http-api.md` and `accommodation-api.yaml`. S-1 to S-4 and T-1 to T-19 are marked FROZEN there; the frontend lead confirmed T-1 to T-19 on 2026-12-31 (OPEN-FE-1).
- Room picker: `GET /api/buildings` and `GET /api/rooms`, `specs/004-housing/contracts/housing-api.md`, AGREED.
- Backend: S2-F14 slices S1 to S6, on `main` on 2026-12-31 (`specs/014-s2-allocation-residency/spec.md`).
- Depends on S1-F06 (client, session, shell), the shared pieces of S1-F07 to S1-F09, S1-F11 (languages) and S2-F18 (application pages).

No new business rule. Each story names the backend story it shows.

The number F24 follows S3-F23, the last feature number in use; F19 to F23 belong to Sprint 3.

## Scope

**In**: own room assignments and cancellation requests (student); allocation by room, assignment list and detail, check-in, transfer, checkout, staff cancellation, request decisions, the three residency work lists, clearances and their review items, corrections and reversals (staff).

**Out**:

- assigning buildings to staff (S2-F12 S7, `/api/staff-building-access`), although staff need it first (OPEN-FE-2);
- the room state on the student's home page (OPEN-FE-3);
- the queue across all rooms, `GET /api/allocation-queue` (S2-F13 S5; S2-F18 OPEN-FE-2);
- notices (2.08), accommodation audit history (2.08), invoices and payments (2.06, 2.07).

## Access

| Page (working name) | Who | Operation |
| --- | --- | --- |
| "Phòng của tôi" | `STUDENT` with an approved profile | own records |
| "Xếp phòng" | Accommodation Staff | `ROOM_ALLOCATE` |
| "Lưu trú" (list and detail) | Accommodation Staff | `ASSIGNMENT_READ`; the actions use `CHECK_IN_RECORD`, `ROOM_TRANSFER`, `CHECK_OUT_RECORD`, `ASSIGNMENT_CANCEL`, `RESIDENCY_CORRECT` |
| "Yêu cầu hủy chỗ" | Accommodation Staff | `ASSIGNMENT_CANCELLATION_DECIDE` |
| "Cần xử lý" (no-show, overstay, enrollment) | Accommodation Staff | `NO_SHOW_LIST_READ`, `ASSIGNMENT_READ` |
| "Hoàn tất trả phòng" (clearances) | Accommodation Staff | `CLEARANCE_READ`, `CLEARANCE_REVIEW_RESOLVE` |

Accommodation Staff is the only role with these operations. Staff see and change only the buildings assigned to them. The backend enforces every permission; hiding a menu entry is a convenience only.

## User Scenarios & Testing

### US-S2-F24-001 See my room (P1)

Shows US-S2-F14-008.

##### AC-S2-F24-001-01 (positive)

**Given** a student with an approved profile, **When** they open "Phòng của tôi", **Then** `GET /api/me/room-assignments` lists their assignments, latest start first, with paging: building code, floor, room number, start date, expected end date, status, and the actual check-in, checkout or cancellation time when there is one. Without any assignment, the page says that no room has been allocated.

##### AC-S2-F24-001-02 (positive)

**Given** an assignment with `upcoming` true, **When** it is shown, **Then** it is marked as upcoming. An `ALLOCATED` assignment with `upcoming` false says that its arrival period has passed. A `REVERSED` assignment is shown as reversed, never as the current room.

##### AC-S2-F24-001-03 (negative)

**Given** an assignment address that is missing or belongs to another student, **When** the student opens it and `GET /api/me/room-assignments/{assignmentId}` answers `NOT_FOUND`, **Then** the page shows the same "not found" state for both.

### US-S2-F24-002 Ask to cancel before arrival (P1)

Shows US-S2-F14-004 (student side).

##### AC-S2-F24-002-01 (positive)

**Given** an own `ALLOCATED` assignment without a Pending request, **When** the student enters a reason (1 to 1000 characters after trimming) and confirms, **Then** `POST /api/me/room-assignments/{assignmentId}/cancellation-requests` is sent and the request shows Pending. The page says that the room is kept until staff decide.

##### AC-S2-F24-002-02 (positive)

**Given** a Pending request, **When** the student confirms its withdrawal, **Then** `POST /api/me/cancellation-requests/{requestId}/withdraw` is sent and the request shows Withdrawn. Earlier requests stay listed, newest first, with the decision, its time and the staff reason when there is one.

##### AC-S2-F24-002-03 (negative)

**Given** the request form, **When** the reason is blank or too long, **Then** the error shows at the field and nothing is sent. **When** the backend answers `CANCELLATION_REQUEST_PENDING`, `ASSIGNMENT_STATE_CONFLICT` or `CANCELLATION_REQUEST_STATE_CONFLICT`, **Then** the matching message shows and the assignment reloads.

##### AC-S2-F24-002-04 (negative)

**Given** an assignment that is not `ALLOCATED`, or one with a Pending request, **When** it is shown, **Then** no new request is offered.

### US-S2-F24-003 Allocate a room (P1)

Shows US-S2-F14-001.

##### AC-S2-F24-003-01 (positive)

**Given** Accommodation Staff on "Xếp phòng", **When** they choose a building and one of its Available rooms, **Then** `GET /api/allocation-candidates?roomId=` shows the ranked candidates in the server's order, with paging and the time of the snapshot: position, reference, score, Student ID, full name, application time, stay dates, preferences, allocation closing time in Vietnam time, and the result for this room. The page offers no way to reorder candidates.

##### AC-S2-F24-003-02 (positive)

**Given** a `SKIPPED` candidate, **When** it is listed, **Then** its reason shows in words: `NOT_STUDYING`, `ACCOUNT_INACTIVE`, `OVERLAPPING_ASSIGNMENT` or `NO_CAPACITY_FOR_STAY`. Preferences are labelled as advisory.

##### AC-S2-F24-003-03 (positive)

**Given** `firstQualifyingApplicationId`, **When** the list is shown, **Then** only that candidate can be allocated; when it is on another page, the page says so. After staff confirm the room, student and stay dates, `POST /api/room-assignments` is sent with `roomId`, `applicationId` and the shown `applicationRevision`, and the new assignment opens with the candidates skipped for it.

##### AC-S2-F24-003-04 (negative)

**Given** no qualifying candidate or an empty queue, **When** the list is shown, **Then** the page says which of the two it is and offers no allocation.

##### AC-S2-F24-003-05 (negative)

**Given** a refused allocation, **When** the backend answers `CANDIDATE_OUT_OF_ORDER`, `APPLICATION_REVISION_CHANGED`, `APPLICATION_NOT_APPROVED`, `APPLICATION_ALREADY_ALLOCATED`, `ALLOCATION_CLOSED`, `STUDENT_NOT_STUDYING`, `STUDENT_ACCOUNT_INACTIVE`, `ROOM_CAPACITY_EXCEEDED` or `STUDENT_ASSIGNMENT_OVERLAP`, **Then** the matching message shows and the candidates reload. Nothing is sent again without a new confirmation.

##### AC-S2-F24-003-06 (negative)

**Given** a chosen room, **When** the backend answers `ROOM_NOT_ALLOCATABLE`, `ALLOCATION_HELD` or `NOT_FOUND`, **Then** the page shows the matching message and keeps the room choice open. The message for `NOT_FOUND` says that the room does not exist or is not in the staff member's buildings, without saying which.

### US-S2-F24-004 Find and read an assignment (P1)

Shows US-S2-F14-009 (staff reads).

##### AC-S2-F24-004-01 (positive)

**Given** Accommodation Staff, **When** they open "Lưu trú", **Then** `GET /api/room-assignments` lists the assignments of their buildings with paging, filtered by building, room and status, and sorted by start date or creation time. Each row shows the student, room, dates and status.

##### AC-S2-F24-004-02 (positive)

**Given** an assignment, **When** staff open it, **Then** `GET /api/room-assignments/{assignmentId}` shows its facts, end reason or cancellation kind, skipped candidates, cancellation requests, and residency events with effective time, recorded time and reason. A link leads to the source application and to the previous assignment when there is one.

##### AC-S2-F24-004-03 (negative)

**Given** an assignment that is missing or outside the staff member's buildings, **When** its address is opened, **Then** the page shows the same "not found" state for both.

##### AC-S2-F24-004-04 (negative)

**Given** a `StudentLabel` with null `studentId` or `fullName`, **When** a staff page shows it, **Then** it says that the value is unknown.

### US-S2-F24-005 Record a check-in (P1)

Shows US-S2-F14-002.

##### AC-S2-F24-005-01 (positive)

**Given** an `ALLOCATED` assignment, **When** staff confirm the check-in, **Then** `POST /api/room-assignments/{assignmentId}/check-in` is sent, without `effectiveAt` for "now" or with the arrival time staff entered in Vietnam time, and the assignment shows Checked in.

##### AC-S2-F24-005-02 (positive)

**Given** an answer with `alreadyCompleted` true, **When** it arrives, **Then** the page says that this check-in was already recorded, not that it was recorded now.

##### AC-S2-F24-005-03 (positive)

**Given** a student who is Checked in elsewhere, **When** staff open the check-in dialog, **Then** `GET /api/room-assignments` with `studentAccountId` and status `CHECKED_IN` finds that stay, and the dialog says that it ends at the same moment. When that stay is outside the staff member's buildings, the list is empty and the backend's refusal shows (AC-S2-F24-005-04).

##### AC-S2-F24-005-04 (negative)

**Given** a refused check-in, **When** the backend answers `CHECK_IN_PENDING_CANCELLATION`, `CHECK_IN_TIME_CONFLICT`, `ARRIVAL_OUTSIDE_RESERVATION`, `ROOM_UNAVAILABLE_FOR_ARRIVAL`, `OVERSTAY_CONFLICT`, `STUDENT_ASSIGNMENT_OVERLAP`, `ASSIGNMENT_STATE_CONFLICT`, `EFFECTIVE_TIME_IN_FUTURE`, `EFFECTIVE_TIME_OUT_OF_ORDER` or `NOT_FOUND`, **Then** the matching message shows and the assignment reloads. For a pending cancellation the message links to the request.

### US-S2-F24-006 Record a checkout (P1)

Shows US-S2-F14-006 (departure).

##### AC-S2-F24-006-01 (positive)

**Given** a `CHECKED_IN` assignment, **When** staff confirm the departure time (now by default) and an optional reason, **Then** `POST /api/room-assignments/{assignmentId}/checkout` is sent, the assignment shows Checked out, and the page shows the new clearance as Pending.

##### AC-S2-F24-006-02 (positive)

**Given** the checkout dialog and its result, **When** they are shown, **Then** they say that checkout does not settle any debt.

##### AC-S2-F24-006-03 (negative)

**Given** a departure before the expected end date without a reason, **When** the backend answers `CHECKOUT_REASON_REQUIRED`, **Then** the message shows at the reason field and the input stays. **When** it answers `ASSIGNMENT_STATE_CONFLICT`, `EFFECTIVE_TIME_IN_FUTURE` or `EFFECTIVE_TIME_OUT_OF_ORDER`, **Then** the matching message shows; a state conflict also reloads the assignment.

### US-S2-F24-007 Decide cancellations (P1)

Shows US-S2-F14-004 (staff side) and US-S2-F14-005.

##### AC-S2-F24-007-01 (positive)

**Given** Accommodation Staff, **When** they open "Yêu cầu hủy chỗ", **Then** `GET /api/cancellation-requests` lists requests filtered by status (Pending first shown), oldest first, with student, room, stay dates and reason. They can approve (`POST /api/cancellation-requests/{requestId}/approve`) or reject (`POST /api/cancellation-requests/{requestId}/reject`) a Pending one with an optional reason (at most 1000 characters).

##### AC-S2-F24-007-02 (positive)

**Given** an approval, **When** staff confirm it, **Then** the dialog first says that the assignment will be cancelled and the application does not return to the queue. A rejection says that the assignment stays and the student may ask again before check-in.

##### AC-S2-F24-007-03 (positive)

**Given** an `ALLOCATED` assignment without a Pending request, **When** staff cancel it with a reason (1 to 1000 characters) and an optional effective time, **Then** `POST /api/room-assignments/{assignmentId}/cancel` is sent and the assignment shows Cancelled.

##### AC-S2-F24-007-04 (negative)

**Given** a refused decision or cancellation, **When** the backend answers `CANCELLATION_REQUEST_STATE_CONFLICT`, `ASSIGNMENT_STATE_CONFLICT`, `CANCELLATION_REQUEST_PENDING`, `EFFECTIVE_TIME_IN_FUTURE` or `EFFECTIVE_TIME_OUT_OF_ORDER`, **Then** the matching message shows and the record reloads. For a Pending request the message links to it.

### US-S2-F24-008 Transfer a resident (P2)

Shows US-S2-F14-003.

##### AC-S2-F24-008-01 (positive)

**Given** a `CHECKED_IN` assignment, **When** staff choose another Available room, a reason (1 to 1000 characters), an optional move time and an optional earlier end date, and confirm, **Then** `POST /api/room-assignments/{assignmentId}/transfer` is sent and the new assignment opens with a link to the closed one.

##### AC-S2-F24-008-02 (negative)

**Given** the transfer form, **When** the reason is blank or the new end date is after the current one, **Then** the error shows at the field and nothing is sent.

##### AC-S2-F24-008-03 (negative)

**Given** a refused transfer, **When** the backend answers `TRANSFER_TARGET_INVALID`, `ROOM_NOT_ALLOCATABLE`, `ROOM_CAPACITY_EXCEEDED`, `STUDENT_ASSIGNMENT_OVERLAP`, `REVISED_END_INVALID`, `ASSIGNMENT_STATE_CONFLICT`, `EFFECTIVE_TIME_IN_FUTURE`, `EFFECTIVE_TIME_OUT_OF_ORDER` or `NOT_FOUND`, **Then** the matching message shows, the input stays, and the page says that the resident is still in the current room.

### US-S2-F24-009 Work through residency exceptions (P2)

Shows US-S2-F14-002 (006), US-S2-F14-005 (001) and US-S2-F14-007 (003).

##### AC-S2-F24-009-01 (positive)

**Given** Accommodation Staff on "Cần xử lý", **When** they open the no-show list, **Then** `GET /api/no-show-review` lists reservations that passed without a check-in, oldest first, and each opens its assignment, where it can be cancelled with a reason.

##### AC-S2-F24-009-02 (positive)

**Given** the overstay list, **When** it opens, **Then** `GET /api/overstay-conflicts` shows, per room, the residents past their planned end and the later reservations they block. Each opens its assignment.

##### AC-S2-F24-009-03 (positive)

**Given** the enrollment list, **When** it opens, **Then** `GET /api/enrollment-review` shows Allocated assignments whose student is no longer studying, and says that check-in is still allowed.

### US-S2-F24-010 Follow clearances (P2)

Shows US-S2-F14-006 (clearance).

##### AC-S2-F24-010-01 (positive)

**Given** Accommodation Staff on "Hoàn tất trả phòng", **When** the page opens, **Then** `GET /api/clearances` lists clearances filtered by status (Pending, Final, Void), oldest first, with student, room, opening time, blocking categories in words, and reference time. Before the first evaluation it says that no finance result is available yet.

##### AC-S2-F24-010-02 (positive)

**Given** any clearance, **When** it is shown, **Then** the page shows no amount, invoice or payment, offers no "finalize" action, and says that a clearance becomes final by itself.

##### AC-S2-F24-010-03 (positive)

**Given** the open review items from `GET /api/clearance-review-items`, **When** staff mark one reviewed with an optional note (at most 1000 characters), **Then** `POST /api/clearance-review-items/{reviewItemId}/resolve` is sent and the item leaves the list. The dialog says that the clearance stays final.

##### AC-S2-F24-010-04 (negative)

**Given** an item resolved by someone else, **When** the backend answers `CLEARANCE_REVIEW_ITEM_RESOLVED`, **Then** the message shows and the list reloads.

### US-S2-F24-011 Correct a recorded event (P3)

Shows US-S2-F14-007.

##### AC-S2-F24-011-01 (positive)

**Given** a check-in, transfer, continuation or checkout event on an assignment, **When** staff enter the correct time and a reason (1 to 1000 characters) and confirm, **Then** `POST /api/residency-events/{eventId}/corrections` is sent, the assignment reloads, and the history shows the old and the new time.

##### AC-S2-F24-011-02 (positive)

**Given** one of these events or a cancellation recorded by mistake, **When** staff confirm its reversal with a reason, **Then** `POST /api/residency-events/{eventId}/reversal` is sent, the assignment reloads, and the original event stays in the history. For a transfer or continuation the dialog says that both rooms change.

##### AC-S2-F24-011-03 (negative)

**Given** a refused correction or reversal, **When** the backend answers `CORRECTION_UNCHANGED`, `RESIDENCY_EVENT_NOT_CORRECTABLE`, `REVERSAL_BLOCKED_BY_LATER_EVENT`, `ARRIVAL_OUTSIDE_RESERVATION`, `REVISED_END_INVALID`, `ROOM_CAPACITY_EXCEEDED`, `STUDENT_ASSIGNMENT_OVERLAP`, `EFFECTIVE_TIME_IN_FUTURE`, `EFFECTIVE_TIME_OUT_OF_ORDER` or `NOT_FOUND`, **Then** the matching message shows and nothing on the page changes. A reversal blocked by a later event says to reverse the later one first.

### Edge cases

- `NOT_FOUND` on a command: the record no longer exists or is no longer in the staff member's buildings; the page says so and returns to the list.
- `CONCURRENT_RETRY` on any command: nothing was written; the page says so and lets the user send again.
- A command whose answer is lost is never sent again by itself; the page reloads the record so staff can see whether it was written.
- Staff without any assigned building get empty lists. The empty state says to check their building assignment.
- `expectedEndDate` can be null on earlier data; the page says that there is no planned end date.
- An answer without items but with earlier pages (the last item was just decided) goes back to the last page that has items.
- Every page shows loading, empty and error states and works at phone and desktop widths.
- Times are shown and entered in Vietnam time, whatever the device's time zone; stay dates are shown as dates.
- All text is in `messages.vi.ts` and `messages.en.ts` (S1-F11).

## Requirements

- **FR-001** The frontend calls only the routes and fields listed above, as written in the contracts.
- **FR-002** Every command is confirmed once by the user, cannot be sent twice while it is running, and is followed by a reload of the record it changed.
- **FR-003** An action is offered only in the status the contract allows; the backend still decides, and its refusal is shown.
- **FR-004** Student pages show no other resident, no staff identity, and no capacity or rent.
- **FR-005** Mocks follow the contract exactly; each AC has a test named with its ID.

### Key Entities

- **Room assignment**: one student's reservation or stay in one room, from Allocated to Checked in, Checked out, Cancelled or Reversed.
- **Candidate**: an approved application in queue order, evaluated for one room.
- **Cancellation request**: a student's reasoned request before arrival; Pending, Withdrawn, Approved or Rejected.
- **Residency event**: one recorded change of an assignment, with effective and recorded time.
- **Clearance**: the financial closing of a stay after departure; Pending, Final or Void.

## Success Criteria

- **SC-001** Staff can take an approved application from the queue to a recorded check-in and checkout without leaving the application or using another tool.
- **SC-002** Staff can allocate the first qualifying candidate of a chosen room in at most three actions after choosing the room.
- **SC-003** A student can find their room and its dates within two actions after signing in.
- **SC-004** Every refusal listed above gives a message in both languages that says what to do next; none shows a bare error code.
- **SC-005** No student page shows another person's data, and no staff page shows an amount, invoice or payment.

## Delivery order

One small PR per row. tasks.md moves slice 1 behind the staff slices when OPEN-FE-3 is still open.

| Slice | Stories |
| --- | --- |
| 1 | 001, 002 (student) |
| 2 | 004 |
| 3 | 003 |
| 4 | 005, 006 |
| 5 | 007 |
| 6 | 008 |
| 7 | 009, 010 |
| 8 | 011 |

## Open items

| ID | Item | Proposal | Owner |
| --- | --- | --- | --- |
| OPEN-FE-1 | Closed 2026-12-31: the frontend lead confirmed the T-1 to T-19 shapes as written in the contract, in answer to "Duyệt G5 và xác nhận cấu trúc API T-1 đến T-19?": "Duyệt cả hai" | — | — |
| OPEN-FE-2 | No page assigns buildings to Accommodation Staff (S2-F12 S7), so staff without a building see empty lists. | Build that page first, in a small feature of its own; until then the buildings are assigned through the API | Lead, A |
| OPEN-FE-3 | `StudentHome.room` has only `UNASSIGNED` (S2-F14 OPEN-11), so the home page would tell a student with a room that they have none. | A delivers the new room states. Slice 1 is not released before that, or before the lead agrees to other wording on the home page | A, frontend lead |
| OPEN-FE-4 | `GET /api/rooms` lists rooms of every building, and no agreed route tells staff which buildings are theirs. | Show all buildings and explain `NOT_FOUND` (AC-S2-F24-003-06) | Frontend lead |
| OPEN-FE-5 | Who builds this feature. No record names a member. | — | Lead |
| OPEN-FE-6 | Closed 2026-12-31: the frontend lead chose layout A for the three wireframed pages ("A cả ba"); see plan.md decision 9 | — | — |

## Assumptions

- The clearance list has every field of a clearance, so `GET /api/clearances/{clearanceId}` is not used.
- Residency events carry only the account id of the actor, so the page shows no name for who recorded them.
- "Now" is the default for every effective time; an entered time is optional, as in the contract.
- The three work lists share one page with tabs, and clearances and review items share another.
- Audit history of an assignment stays with 2.08; the detail page shows only the residency events that the contract returns.
