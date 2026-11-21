# S1-F05 tasks — Read-only room occupancy and free-capacity reporting

**Historical planning baseline (2026-11-21).** Five ACs are draft, six are blocked and seven are deferred. A checkbox records work on a task. AC approval and runtime evidence are recorded separately in the [registry](../../docs/traceability/registry.json). G2 and G4 currently block dependent design and implementation. [Specification](spec.md) · [Plan and release conditions](plan.md) · [Feature gate](../../backend/docs/reviews/sprint1/04-design-gate.md)

Current release (2026-11-22): T005?T013 apply to the approved synthetic read slice. T010 connects the DEV-ONLY PostgreSQL source and an unavailable production adapter. T012?T013 deliver dashboard security only. Real housing data, the directory, history, student lookup and writers await their respective dependencies.

## Phase 1 — Verify the starting point

- [x] T001 Verify the feature pointer, mandatory reviews, 3 stories and 18 ACs in `docs/traceability/registry.json`. Compare spec and registry statuses, check each task’s AC/BR links and run strict validation, matrix consistency and reverse lookup from this file. Record the baseline here. [WBS 1.04][WBS 1.08]

**T001 evidence (2026-11-21).** The feature pointer and all five source/review files resolved. Spec and registry agreed on all 18 AC statuses. All 20 task lines passed format checks, and the task AC/BR links matched the registry. `trace.py impact --file` on this task list returned all three stories and 18 ACs. Strict validation and the generated matrix check passed. F05-TIME and F05-SCOPE both remain P1 OPEN.
## Phase 2 — Resolve prerequisites for the affected scope

T002 and T003 require decisions from the named owners. A recorded answer about a date-only Allocated stay covers only that case.

- [x] T002 BA and accommodation owner to record effective versus entry time, precision, cancellation, overstays, open ends and supported history in `backend/docs/reviews/sprint1/03-design-decisions.md`. Use the 09:00 departure entered at 11:00 and the capacity change example to state the expected results and available source facts. [US-S1-F05-001][AC-S1-F05-001-05][AC-S1-F05-001-06][AC-S1-F05-001-09][BR-RM-01][BR-RM-40][BR-RM-39][BR-RM-43][BR-RM-56][BR-RT-11][BR-RT-19]
- [x] T003 PO, security and housing owners to record dashboard and directory grants separately in `backend/docs/reviews/sprint1/03-design-decisions.md`. Specify principals, building/room filters, aggregate visibility and outcomes for multi-role, write-only and foreign-building requests. [US-S1-F05-001][US-S1-F05-002][AC-S1-F05-001-01][AC-S1-F05-002-01][AC-S1-F05-002-05][BR-RM-40][BR-RM-52][BR-RM-56][BR-AUTH-04][BR-AUTH-49]
- [x] T004 For each released slice, record the authorized dispositions in `backend/docs/reviews/sprint1/04-design-gate.md` and approved AC references in `docs/traceability/registry.json`. Complete the applicable design and validation sections of `specs/005-occupancy-read-access/plan.md`, identify concrete source and test files here, and run Spec Kit analysis before implementation. Perform G6 before any approved migration. [WBS 1.04][WBS 1.08]
## Phase 3 — US1 · Staff occupancy dashboard (P1)

**MVP after approval.** A reader with explicit scope opens or refreshes a snapshot. In a fully reserved two-bed Available room, one Allocated and one CheckedIn stay yield two reserved, one occupied, zero free and no allocation eligibility. A reader without the operation receives 403. Proposed test paths below identify test responsibilities pending T004.

- [x] T005 [P] [US1] Write failing count and eligibility cases in `backend/src/test/java/vn/edu/hust/dmhust/occupancy/OccupancyMeasuresTest.java`. Cover empty, full and over-capacity inputs, a future allocation, maintenance, inactive room/type, and retention of prior reservations. [US-S1-F05-001][AC-S1-F05-001-02][AC-S1-F05-001-04][AC-S1-F05-001-07][BR-RM-40][BR-RM-01][BR-RM-52][BR-RM-56][BR-RM-05][BR-RM-09][BR-RM-15][BR-RM-53][BR-RT-22]
- [x] T006 [P] [US1] Write failing time and data-coverage cases in `backend/src/test/java/vn/edu/hust/dmhust/occupancy/OccupancyBoundaryTest.java`. Cover equal end/start, effective cancellation and checkout, CheckedIn presence, a type switch during a stay, and missing history versus a confirmed zero. [US-S1-F05-001][AC-S1-F05-001-05][AC-S1-F05-001-06][AC-S1-F05-001-09][BR-RM-01][BR-RM-40][BR-RM-39][BR-RM-43][BR-RM-56][BR-RT-11][BR-RT-19]
- [x] T007 [P] [US1] Write the four denied-role cases in `backend/src/test/java/vn/edu/hust/dmhust/occupancy/DashboardDenialIT.java`. Assert 403 and absence of room detail and totals through the authorized design’s HTTP entry point. [US-S1-F05-001][AC-S1-F05-001-03][BR-AUTH-04][BR-AUTH-49]
- [x] T008 [P] [US1] Write a failing **SYNTHETIC + DEV-ONLY** PostgreSQL reconciliation in `backend/src/test/java/vn/edu/hust/dmhust/occupancy/OccupancyReconciliationIT.java`. Independently tally source rows at a shared reference and scope, compare filtered room/building counts on open and refresh, and verify that both reads leave records intact. [US-S1-F05-001][AC-S1-F05-001-01][AC-S1-F05-001-08][BR-RM-40][BR-RM-52][BR-RM-56]
- [x] T009 [US1] Implement the approved read calculation in the owning backend module identified by `specs/005-occupancy-read-access/plan.md`. Select capacity from the effective association and immutable type version, count effective reservations and physical presence separately, clamp free capacity and apply room/type status to eligibility. Verify T005–T006. [US-S1-F05-001][AC-S1-F05-001-02][AC-S1-F05-001-04][AC-S1-F05-001-05][AC-S1-F05-001-06][AC-S1-F05-001-07][BR-RM-40][BR-RM-01][BR-RM-52][BR-RM-56][BR-RM-39][BR-RM-43][BR-RT-11][BR-RT-19][BR-RM-05][BR-RM-09][BR-RM-15][BR-RM-53][BR-RT-22]
- [x] T010 [US1] Connect the read calculation to the approved S1-F04 housing and accommodation facts documented in `specs/005-occupancy-read-access/plan.md`. Propagate unavailable inputs to the affected outputs and keep fixture data isolated. Verify the corresponding T006 and T008 cases. [US-S1-F05-001][AC-S1-F05-001-08][AC-S1-F05-001-09][BR-RM-40][BR-RM-56]
- [x] T011 [US1] Expose the approved read-only snapshot from `specs/005-occupancy-read-access/plan.md` using the scope check from T013. Apply scope before filtering and aggregating, use one reference for all counts, and verify T007–T008 with refresh and building totals. [US-S1-F05-001][AC-S1-F05-001-01][AC-S1-F05-001-03][AC-S1-F05-001-08][BR-RM-40][BR-RM-52][BR-RM-56][BR-AUTH-04][BR-AUTH-49]
## Phase 4 — US2 · Scoped reads and student ownership (P1)

**Independent check.** A staff member scoped to building A sees only A in detail and totals. A directory-only reader does not inherit the dashboard grant. Deferred student lookup uses two student accounts to exercise ownership.

- [x] T012 [P] [US2] Write failing staff authorization cases in `backend/src/test/java/vn/edu/hust/dmhust/occupancy/StaffReadScopeIT.java`. Exercise separate dashboard/directory grants, an unauthenticated caller, a write-only grant, multiple roles, and a foreign building whose existence and totals must stay hidden. [US-S1-F05-002][AC-S1-F05-002-01][AC-S1-F05-002-05][BR-AUTH-04][BR-AUTH-49]
- [x] T013 [US2] Implement the approved operation and record-scope checks from `specs/005-occupancy-read-access/plan.md` for each released read, verifying T012. Apply the dashboard scope to detail and aggregates. Deliver the directory only when its separate grant and record scope are approved. [US-S1-F05-002][AC-S1-F05-002-01][AC-S1-F05-002-05][BR-AUTH-04][BR-AUTH-49]
- [ ] T014 [US2] Deferred until each history operation is approved. Add separate allow/deny tests for rent history and capacity-version history, then implement their authorized readers under the owning modules identified in `specs/005-occupancy-read-access/plan.md`. Verify that a dashboard grant alone exposes neither history. [US-S1-F05-002][AC-S1-F05-002-02][AC-S1-F05-002-03][BR-AUTH-04][BR-AUTH-49]
- [ ] T015 [P] [US2] Deferred to Sprint 2. Write failing two-account cases in `backend/src/test/java/vn/edu/hust/dmhust/occupancy/StudentOwnRoomIT.java` covering foreign identifiers, missing or ambiguous profiles/assignments, a future-only stay and an effective own stay. [US-S1-F05-002][AC-S1-F05-002-04][AC-S1-F05-002-06][BR-AUTH-04][BR-AUTH-195][BR-RM-40][BR-RT-09]
- [ ] T016 [US2] Deferred to Sprint 2. Implement the ownership lookup specified in `specs/005-occupancy-read-access/spec.md` through the authenticated account, its single approved profile and valid assignment. Return applicable current rent with the authorized room and verify T015. [US-S1-F05-002][AC-S1-F05-002-04][AC-S1-F05-002-06][BR-AUTH-04][BR-AUTH-195][BR-RM-40][BR-RT-09]
## Phase 5 — US3 · Future accommodation writers (P2, Sprint 2 WBS 2.05)

**Independent check.** Two real allocation commands in separate PostgreSQL transactions contend for the last bed. Exactly one commits. The final records must also demonstrate atomicity for moves and eligibility checks at each effective boundary.

- [ ] T017 [US3] Deferred. Once the Sprint 2 owner approves the assignment lifecycle, record the command-specific preconditions and effective facts in the Sprint 2 design linked from `specs/005-occupancy-read-access/plan.md`. Keep Sprint 1 read-only and treat the ERD assignment relationship as conceptual. [US-S1-F05-003][AC-S1-F05-003-01][BR-RM-39][BR-RM-40][BR-RT-11]
- [ ] T018 [US3] Deferred. Define failing real PostgreSQL contention tests in the approved writer module, tracking their location in `specs/005-occupancy-read-access/plan.md`. Use independent transactions for last-bed allocation, opposite-direction moves, checkout versus allocation, and scheduling versus overlapping reservations. Check the committed state and rollback. [US-S1-F05-003][AC-S1-F05-003-02][AC-S1-F05-003-03][BR-RM-01][BR-RM-40][BR-RM-43][BR-RM-52][BR-RM-56]
- [ ] T019 [US3] Deferred. Implement the approved writers under the protocol in `backend/docs/architecture.md`. Use one transaction per command, lock ROOM before checking every overlapping Allocated/CheckedIn stay, take two room locks in deterministic order, and recheck each capacity interval. Execute T018 against real writing paths. [US-S1-F05-003][AC-S1-F05-003-02][AC-S1-F05-003-03][BR-RM-01][BR-RM-40][BR-RM-43][BR-RM-52][BR-RM-56]
## Phase 6 — Record evidence for each released increment

- [ ] T020 For each delivered slice, register actual symbols, changesets if any, and method-level test IDs in `docs/traceability/registry.json`. Run clean Maven verification and strict trace validation/evidence against the real CI JUnit reports. Check reverse lookup from changed ACs and BRs. Record CI references and submit the results for human review. [WBS 1.08]

T020 is partially complete. The registry contains the real dashboard symbols, fixture and contract paths, and method-level tests. Full CI evidence and human review are outstanding.
## Dependencies and parallel work

| Work | Order and opportunities |
| --- | --- |
| Intake and decisions | T001 precedes the decision checks. The TIME and SCOPE owners can review in parallel. Serialize their edits to the same register. T004 applies separately to each affected slice. |
| Dashboard MVP | After T004, T005–T008 target distinct test files. T009 follows T005–T006. T010 follows T009 and T008 with approved data sources. T011 follows T007, T008, T010 and the dashboard portion of T013. |
| Scoped reads | T012 can run alongside dashboard test preparation. T013 follows its failing scope tests. T014 has separate history-grant dependencies. After Sprint 2 approves the assignment source, T015 and the history work can proceed independently. T016 follows T015. |
| Sprint 2 writers | T017 precedes T018, which precedes T019. Last-bed and opposite-move cases can be prepared independently once the commands are agreed. Their execution requires real writers. |
| Evidence | T020 applies to each released increment. A read-fixture run measures reporting only. |

Commit and push each completed task on the feature branch. Include the task ID and the files that deliver it. Record runtime results only for checks actually executed.
