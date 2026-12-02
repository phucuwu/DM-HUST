# Dormitory Management for HUST

> Source precedence, 2026-12-02: the [approved Sprint 2 BSPs](Business%20Process%20Specification/Sprint_2_Business_Process_Specifications.md) refine application ranking, immediate allocation, physical departure versus financial clearance, billing, verified Finance payments and notices. Their [reconciliation report](../reviews/sprint2/00-source-reconciliation.md) names the resolved conflicts. Original charter wording remains historical where superseded; no new delivery is implied.

**Project Charter and Business Context**

Group 6  

Version 0.4 | Draft (decisions 1–8 reconciled 09/11/2026)  

Created 05/11/2026

## Document information
| Field | Value |
| --- | --- |
| Project name | Dormitory Management for HUST |
| Version | 0.4 |
| Group number | 6 |
| Status | Draft |
| Created date | 05/11/2026 |
| Last updated | 21/11/2026 (identity and sign-in update; see below) |

## Table of contents

- 1 Introduction
  - 1.1 Purpose
  - 1.2 Project overview
  - 1.3 Abbreviations
- 2 Business context
  - 2.1 Organization overview
  - 2.2 Current business situation
  - 2.3 Proposed solution
- 3 Business objectives
- 4 Stakeholders
- 5 Project scope
  - 5.1 In scope
  - 5.2 Out of scope
- 6 Business overview
  - 6.1 Organizational structure
  - 6.2 Dormitory structure and resources
  - 6.3 Main business processes
  - 6.3.1 Accommodation application
  - 6.3.2 Application review and room allocation
  - 6.3.3 Student check-in and checkout
  - 6.3.4 Accommodation fee and payment management
  - 6.3.5 Maintenance request handling

**Version 0.4 reconciliation (09/11/2026):** Consolidates DMS Decisions 1–8 and Room Type decisions RT-01–RT-27. Room types define capacity through immutable versions and monthly rent through separate effective-dated prices; a type can receive a new capacity version only when no current room or pending incoming reassignment references it. Room type deactivation blocks new associations and allocations without cancelling existing reservations. Scheduled rent changes and room-type reassignments are immutable and must preserve all already-generated future bills. Staff and SSO scope remain unchanged. Detailed rules appear in Room Management v0.4; the original creation date is unchanged.

**Update 21/11/2026 (identity and sign-in):**

- Users sign in with email and password. A personal Google account may be linked later. University SSO is not used.
- Students register themselves, and a Housing Manager approves each student profile before the student can use student services. That approval is the student identity verification; there is no separate identity check at check-in.
- Bulk import of student accounts is removed.
- The authoritative Auth source is Auth v0.4. Decisions: `backend/docs/reviews/sprint1/01-ba-decisions.md` §2.3–§2.8.
- The wording changed by this update is in §4 (ST-01), §5.1 "Student services" and "System administration", §5.2 and §6.3.3.

## 1 Introduction

### 1.1 Purpose

This document establishes the business context, objectives, scope, stakeholders and operational assumptions for this project. It provides a common reference for the development team before detailed requirements analysis and system design begin.

### 1.2 Project overview

The project aims to develop a web-based system for managing HUST’s dormitory operations. The system will support students in applying for accommodation, viewing their room and payment information, and submitting maintenance requests. It will also help university staff manage accommodation applications, room allocation, payments, and maintenance activities.

### 1.3 Abbreviations

| Term | Definition |
| --- | --- |
| BA | Business Analyst |
| FR | Functional Requirement |
| NFR | Non-functional Requirement |
| BO | Business Objective |
| BP | Business problem |

## 2 Business context

### 2.1 Organization overview

| Field | Value |
| --- | --- |
| Organization name | Hanoi University of Science and Technology |
| Organization type | University |
| Location | 1st Đại Cồ Việt street, Hai Bà Trưng district, Hanoi, Vietnam |
| Relevant organizational units | Bách Khoa Services and Support Center |

### 2.2 Current business situation

**Assumption**

The following business situation and problems are hypothetical assumptions established for this academic project. They do not represent verified information about HUST’s current dormitory operations.

| ID | Business problem | Business impact |
| --- | --- | --- |
| BP-01 | A large number of students may submit accommodation applications during a short registration period. | The application process may become unreliable, preventing students from submitting applications on time. |
| BP-02 | Room information is maintained in spreadsheets. | Staff may work with outdated or inconsistent room availability and occupancy records. |
| BP-03 | Accommodation fees and payments are tracked separately from student and room records. | Staff have difficulty reconciling payments and identifying outstanding balances. |
| BP-04 | Maintenance requests are submitted through different channels, such as email and direct communication. | Staff have difficulty tracking request status, assigning work, and confirming resolution. |

### 2.3 Proposed solution

The proposed system will provide a centralized platform for dormitory administration and student services. It will manage accommodation applications, room allocation, resident records, accommodation fees, payment records, and maintenance requests. The system will also provide authorized staff with operational reports and students with access to their own accommodation information.

## 3 Business objectives

| ID | Business objective | Success indicator |
| --- | --- | --- |
| BO-01 | Centralize accommodation management. | Accommodation applications, room assignments, and resident records are managed in one system. |
| BO-02 | Improve application reliability during registration periods. | Students can submit applications during peak periods without losing submitted information. |
| BO-03 | Improve payment tracking and reconciliation. | Staff can view payment records and outstanding accommodation fees by student and accommodation period. |
| BO-04 | Improve maintenance request management. | Every submitted maintenance request has a recorded status, assigned handler, and resolution record when completed. |

## 4 Stakeholders

| ID | Stakeholder | Responsibilities | Main interests |
| --- | --- | --- | --- |
| ST-01 | Housing Manager | Oversees dormitory operations and accommodation policies; administers room records and statuses, room types, their capacity definitions, and rent prices; approves or rejects student profiles. | Operational efficiency, occupancy, policy compliance |
| ST-02 | System Administrator | Manages user accounts, roles, and technical configuration. | Secure access control, system stability, correct role configuration |
| ST-03 | Accommodation Staff | Reviews applications, allocates accommodation, and manages resident check-in, checkout, and assignment records; does not administer room records or pricing. | Accurate records, efficient application processing |
| ST-04 | Finance Staff | Manages accommodation fees and verifies payments. | Accurate billing, payment reconciliation |
| ST-05 | Maintenance Staff | Handles maintenance requests and repairs. | Clear assignments, request tracking |
| ST-06 | Students | Apply for accommodation and use dormitory services. | Fair allocation, convenient services, payment transparency |

## 5 Project scope

### 5.1 In scope

#### Student services

- Register an account and submit a student profile for approval.
- View and manage personal student information relevant to dormitory services.
- Submit accommodation applications.
- View application status and results.
- View assigned room and accommodation period.
- View accommodation fees, payment history, and outstanding balances.
- Submit and track maintenance requests.

#### Accommodation management

- Housing Managers administer dormitory buildings, floors, room records, room types, capacity versions, and effective-dated rents. Individual rooms cannot override type capacity or price. Room types may be Active or Inactive, independently of room operational status.
- Review, approve, and reject accommodation applications.
- Accommodation Staff allocate students to available rooms; an allocation reserves a bed over its effective period, including before check-in. Overlapping assignments cannot exceed the capacity defined by the room type.
- Record student check-in, checkout, and room changes.
- Track current residents and room occupancy.

#### Financial management

- Calculate accommodation fees from the effective monthly rent of the assigned room type and the accommodation period; individual rooms have no separate rent price. Future-effective changes must preserve already-generated payment obligations.
- Record payment transactions.
- Verify payments and track outstanding balances.
- Generate basic payment reports.

#### Maintenance management

- Receive and review maintenance requests.
- Assign requests to maintenance staff.
- Update request status.
- Record repair results and close completed requests.

#### System administration

- Provision staff accounts; students register themselves and their profiles are approved by a Housing Manager.
- Manage account activation, deactivation, roles, and authorized access to system functions.
- Authenticate users with email and password; allow a personal Google account to be linked as an alternative sign-in method.
- Maintain account, credential, profile-approval, and important-operation audit records.

### 5.2 Out of scope

- Integration with HUST’s existing student information system or a university SSO service. A personal Google account used for sign-in is in scope.
- Direct integration with banks or payment gateways.
- Automated bank transaction verification.
- Staff management.
- Physical access control.
- Automatic room allocation.

## 6 Business overview

### 6.1 Organizational structure

The dormitory operation is assumed to be managed by the Housing Management Office, which oversees accommodation services and coordinates the activities of several operational teams.

The following organizational structure is assumed for this project:

| Organizational unit | Responsibilities |
| --- | --- |
| Housing Management | Oversees operations and accommodation policies; administers room information, operational status, room types, capacity versions, and effective-dated room-type prices; supervises staff. |
| Accommodation Department | Handles student accommodation applications, room allocation, resident assignment records, check-in, and checkout; does not administer room records or pricing. |
| Finance Department | Manages accommodation fees, verifies payments, tracks outstanding balances, and prepares financial reports. |
| Maintenance Department | Handles facility maintenance requests, assigns repair tasks, and monitors their completion. |
| IT Administration | Maintains the system, manages user accounts and permissions, and handles technical issues. |

#### Relationship between organizational units

- Housing Management supervises the operational departments and makes decisions regarding dormitory policies.
- Accommodation staff coordinate with Finance when student accommodation records affect fee calculation.
- Accommodation staff coordinate with Maintenance when rooms become unavailable due to repair work.
- Maintenance staff report the progress and completion of repair tasks.
- IT Administration supports the system but does not automatically have authority over business operations.

### 6.2 Dormitory structure and resources

| Resource | Description | Example attributes |
| --- | --- | --- |
| Building | A physical dormitory building. | Building ID, name, address, number of floors |
| Floor | A floor belonging to a building. | Floor number, building ID |
| Room | An accommodation unit on a floor. Its effective room-type capacity version supplies bed count, and the logical room type supplies the applicable rent; neither is a room-level override. | Room number, effective type and capacity-version association, room operational status |
| Room type | Defines a fixed bed capacity and the authoritative effective-dated monthly rent per student. Capacity edits create a new immutable version only when no current room or pending incoming reassignment references the type. Price is separately effective-dated and may be changed prospectively. | Stable type ID, status, name, capacity versions, monthly rent price history and effective dates |
| Student | A university student who may apply for accommodation. | Student ID, name, contact information, enrollment status |
| Room assignment | Records a student’s reserved bed and residence for a specific period. Allocated and CheckedIn assignments reserve capacity during overlapping effective periods. | Student, room, start date, expected end date, status (Allocated, CheckedIn, CheckedOut, or Cancelled) |

### 6.3 Main business processes

The dormitory operation consists of several interconnected business processes. Each process has different participants, inputs, activities, and outcomes.

#### 6.3.1 Accommodation application

**Purpose**

Allow students to request accommodation for a specific academic period.

**Participants**

Student   |   Accommodation Staff

**Process overview**

1. The university announces an accommodation application period.
2. A student accesses the system and submits an accommodation application.
3. The student provides the required information and may specify room preferences.
4. The system records the application and assigns it a reference number.
5. The student can view the application’s current status.
6. Accommodation staff receive the submitted application for review.

**Business rules**

- Only eligible students may submit applications.
- A student may have only one active application for a given application period.
- Required information must be provided before submission.
- Submitting an application does not guarantee accommodation.

**Outcome**

An application is recorded and awaits staff review.

#### 6.3.2 Application review and room allocation

**Purpose**

Evaluate accommodation applications and assign eligible students to available rooms.

**Participants**

Accommodation Staff   |   Housing Manager   |   Student

**Process overview**

1. Accommodation staff review submitted applications.
2. Staff check student eligibility and application completeness.
3. Staff approve or reject the application.
4. If approved, the student becomes eligible for room allocation.
5. Staff identify suitable rooms based on operational availability, the room type’s capacity over all overlapping assignment periods, and applicable restrictions.
6. Staff assign the student to a room. The assignment becomes Allocated and reserves one bed before check-in.
7. The system records the assignment and notifies the student of the result.

**Business rules**

- Only approved applications can proceed to room allocation.
- For any overlapping allocation period, the count of Allocated and CheckedIn assignments must never exceed the bed capacity defined by the effective room type. An Allocated assignment reserves a bed even before check-in.
- Rooms under maintenance or marked inactive cannot receive new assignments. A room also cannot receive new allocations while its effective room type is Inactive; existing pre-deactivation allocations remain valid. A room under maintenance may become Inactive when no capacity-reserving assignments remain; it cannot return to Available while blocking maintenance issues remain unresolved.
- A student cannot have overlapping Allocated or CheckedIn room assignments for the same period.
- Room allocation must comply with applicable eligibility restrictions.

**Outcome**

The student either receives an allocated room or remains without an assignment.

#### 6.3.3 Student check-in and checkout

**Purpose**

Record when students begin and end their actual residence in the dormitory.

**Participants**

Student   |   Accommodation Staff

**Process overview**

Check-in

1. The student arrives at the dormitory after receiving a room assignment.
2. Accommodation staff verify the student’s assignment. The student’s identity was verified when the Housing Manager approved the profile.
3. Staff record the check-in date.
4. The student’s assignment changes from Allocated to CheckedIn; its bed reservation remains in place.
5. The student becomes a current resident.

Checkout

1. A student requests checkout or reaches the end of the accommodation period.
2. Accommodation staff verify the student’s departure.
3. Staff record the checkout date.
4. The assignment changes from CheckedIn to CheckedOut and no longer reserves capacity.
5. The room’s occupied-bed count and reserved-bed count are updated.
6. Any remaining accommodation fees or financial obligations are handled according to university policy.

**Business rules**

- Only students with an Allocated room assignment can check in.
- A student cannot check in to a room that is no longer Available.
- Allocated and CheckedIn assignments reserve capacity during their effective periods; CheckedOut and Cancelled assignments no longer reserve capacity after their effective end dates.
- Checkout must be recorded before the assignment is considered terminated.
- Early checkout may require staff approval.
- Checkout does not automatically mean that all outstanding fees have been paid.

**Outcome**

The student’s residency status and room occupancy records are updated.

#### 6.3.4 Accommodation fee and payment management

**Purpose**

Calculate accommodation charges, record payments, and monitor outstanding balances.

**Participants**

Finance Staff   |   Student   |   Accommodation Staff

**Process overview**

1. The system determines the student’s accommodation period and assigned room type.
2. Accommodation fees are calculated based on the applicable fee policy.
3. The system records the student’s payment obligations.
4. The student views their outstanding balance and payment information.
5. The student makes a payment through an accepted payment channel.
6. Finance staff verify the payment and record the transaction.
7. The system updates the outstanding balance and payment status.
8. Finance staff can generate payment summaries and reports.

**Business rules**

- Accommodation fees use the effective monthly rent price of the assigned room type and the accommodation period. Individual rooms do not maintain prices. Room type price changes apply to all existing and future residents from the applicable effective month.
- Scheduled room-type price changes and room reassignments are immutable and must not change already-generated payment obligations. To avoid conflicts with future bills, new changes take effect after the latest already-generated affected billing month. Advance billing uses the type and price applicable to the billed month, including valid scheduled changes.
- Every payment must be associated with a valid payment obligation.
- Only authorized finance staff can confirm payments.
- A payment obligation may be settled through multiple transactions.
- Outstanding balances must reflect confirmed payments, not merely reported payments.

**Outcome**

The system maintains payment obligations, transaction history, and outstanding balances for each student.

#### 6.3.5 Maintenance request handling

**Purpose**

Allow students and staff to report facility problems and track their resolution.

**Participants**

Student   |   Accommodation Staff   |   Maintenance Staff

**Process overview**

1. A student reports a problem with a room or dormitory facility.
2. The system records the request, including its description and relevant location.
3. Accommodation staff review the request.
4. Staff assign the request to an appropriate maintenance worker.
5. The maintenance worker investigates and performs the required repair.
6. The worker updates the request with its progress and resolution details.
7. The request is reviewed and marked as completed.
8. The student can view the final status.

**Business rules**

- Every maintenance request must have a description and a location.
- Requests must be reviewed before assignment.
- Every assigned request must have a responsible maintenance worker.
- Completed requests must include resolution information.
- Request status changes should be recorded for tracking purposes.
