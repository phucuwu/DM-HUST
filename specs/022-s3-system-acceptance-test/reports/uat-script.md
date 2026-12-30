# UAT script: S3-F22 release candidate (WBS 3.04)

**Purpose** AC-S3-F22-004-01 and 004-04. One script for each role. A participant runs the scenarios and writes the outcomes in [uat-outcomes.md](uat-outcomes.md). The PO decides in [uat-signoff.md](uat-signoff.md) (record S3-02, Q-5).

**Before the session (Tester, task T031)**

- **Environment:** the Render + Neon staging of S3-F23 (Q-12). Write its URL and the commit under test in the sign-off header.
- **Accounts:** one synthetic account for each participant and role, all on `example.invalid`. Students register themselves in UAT-STU-01. The Tester creates staff accounts through the administrator. No real student's data is entered, ever (AC-S3-F22-004-05).
- **Expected BLOCKED:** these flows have no screen on the reviewed commit (`frontend/src/features/` on `dd1c2590`): allocation and check-in, billing and invoices, payments, notices, staff account administration. Their scenarios carry `expected_blocked`. The participant confirms the screen is missing and writes BLOCKED. A participant never replaces a missing screen with an API call or Swagger (Q-11).
- **Updating the script:** if a screen appears before the session, the Tester removes the `expected_blocked` note for that scenario, here, before the session starts.

**Columns.**
- **AC** is the acceptance criterion the scenario exercises.
- **Crit.** marks a critical scenario. "Passed UAT" needs every critical scenario to be PASS (AC-S3-F22-004-03).

## Student (STU)

| ID | Scenario | Preconditions and data | Steps | Expected result | AC | Crit. | expected_blocked |
| --- | --- | --- | --- | --- | --- | --- | --- |
| UAT-STU-01 | Register and sign in | Unused e-mail `uat-stu-NN@example.invalid` | 1 Open the site. 2 Register with full name, e-mail, a 12-character password. 3 Sign in. | Account created. Home shows that the profile is not yet approved, and only the allowed actions are offered. | AC-S1-F02-010-01, AC-S1-F02-011-01 | yes | |
| UAT-STU-02 | Submit the profile | UAT-STU-01 done | 1 Open Profile. 2 Fill in every required field. 3 Submit. | Status Pending. The values are shown back unchanged. | AC-S1-F02-013-02 | yes | |
| UAT-STU-03 | Change password | Signed in | 1 Change password. 2 Sign out. 3 Sign in with the new password. | The old password is refused and the new one works. | AC-S1-F02-012-01 | no | |
| UAT-STU-04 | Upload evidence and apply to an open intake | Profile approved (UAT-ACC-01); intake published (UAT-ACC-02) | 1 Upload the priority documents. 2 Open Intakes. 3 Apply, accepting the declaration. | Application Submitted, with its reference. A second application to the same intake is refused. | AC-S2-F13-002-01, AC-S2-F13-002-05 | yes | |
| UAT-STU-05 | See my room | Allocated (UAT-ACC-04) | Open Home and then My room. | Building, room and dates are shown. | S2-F14 own assignment read | yes | screen missing: room assignment |
| UAT-STU-06 | See my invoice and pay by bank transfer | Invoice issued | Open Invoices, open one invoice, show the QR code, submit a payment claim. | Own invoices only. The claim stays Pending. | S2-F16 ACs | yes | screen and route missing: invoices, payments (S2-F16) |
| UAT-STU-07 | Read my notices | Outcomes from UAT-ACC-03 and 04 recorded | Open Notices and mark one as read. | One notice per outcome; the unread count goes down. | AC-S2-F17-002-01 | no | screen missing: notices |

## Accommodation Staff (ACC)

| ID | Scenario | Preconditions and data | Steps | Expected result | AC | Crit. | expected_blocked |
| --- | --- | --- | --- | --- | --- | --- | --- |
| UAT-ACC-01 | Approve a student profile | UAT-STU-02 | 1 Open the review queue. 2 Open the profile. 3 Approve it. | Status Approved, visible to the student. | S1-F03 / S2-F12 profile approval | yes | |
| UAT-ACC-02 | Create and publish an intake | Staff has building access | 1 Open Intakes admin. 2 Create an intake with window, stay range and points. 3 Publish it. | The intake is visible to students while its window is open. A published intake cannot be edited. | AC-S2-F13-001-01, AC-S2-F13-001-02 | yes | |
| UAT-ACC-03 | Review an application | UAT-STU-04 | 1 Open the review list. 2 Open the application and its evidence. 3 Approve it. | Status Approved. The student sees the outcome. | AC-S2-F13-005-01 | yes | |
| UAT-ACC-04 | Allocate a bed and check in | UAT-ACC-03; free bed | Open the allocation queue, allocate, then check in. | One assignment; capacity reduced. | AC-S2-F14-001-01, AC-S2-F14-002-01 | yes | screen missing: allocation, check-in |
| UAT-ACC-05 | Search students | Several synthetic students exist | Search by name and by Student ID, then open one. | Only students within the staff member's scope are found. | AC-S1-F03-003-02 | no | |

## Housing Manager (HSG)

| ID | Scenario | Preconditions and data | Steps | Expected result | AC | Crit. | expected_blocked |
| --- | --- | --- | --- | --- | --- | --- | --- |
| UAT-HSG-01 | Create a building, a room type and a room | Signed in as Housing Manager | 1 Create a building. 2 Create a room type with capacity and rent. 3 Create a room. | Each record is listed. The room shows the type's capacity and rent, which cannot be set on the room. | AC-S1-F04-001-01, AC-S1-F04-002-01 | yes | |
| UAT-HSG-02 | Schedule a rent change | Room type exists | Add a future rent with an effective date. | The history shows the current rent and the scheduled one. | AC-S1-F04-003-01 | no | |
| UAT-HSG-03 | View occupancy and room history | Rooms with assignments | Open Occupancy, then a room's history. | Reserved, physical and free counts are shown. | AC-S1-F09-005-01 | no | |

## Finance Staff (FIN)

| ID | Scenario | Preconditions and data | Steps | Expected result | AC | Crit. | expected_blocked |
| --- | --- | --- | --- | --- | --- | --- | --- |
| UAT-FIN-01 | Record meter readings and run billing | Meters assigned | Import readings, prepare the month, issue invoices. | One invoice per student-month. | S2-F15 ACs | yes | screen and route missing: billing batches (S2-F15), finance screens |
| UAT-FIN-02 | Confirm a bank receipt | UAT-STU-06 | Open the claim queue and confirm the receipt. | Invoice paid. A duplicate confirmation is harmless. | S2-F16 ACs | yes | screen and route missing: S2-F16 |
| UAT-FIN-03 | Read the debt report and export the CSV | Issued invoices | Open the debt report and export it as CSV. | The totals reconcile and the CSV has the same rows. | AC-S2-F17-006-01 | no | screen missing: debt report |

## System Administrator (ADM)

| ID | Scenario | Preconditions and data | Steps | Expected result | AC | Crit. | expected_blocked |
| --- | --- | --- | --- | --- | --- | --- | --- |
| UAT-ADM-01 | Create a staff account and assign roles | Signed in as administrator | Create a staff account and give it the Finance Staff role. | The account can sign in with only that role. | S2-F12 ACs | yes | screen missing: staff account administration |
| UAT-ADM-02 | Deactivate an account | A synthetic staff account | Deactivate it. | Its sessions end and it can no longer sign in. | AC-S1-F02-008-01 | no | screen missing: account administration |

The AC IDs above are the closest owning ACs at the time of writing. Before the session, the Tester checks each ID against `docs/traceability/registry.json` and corrects it if needed. Only the AC column changes, never the expected result.
