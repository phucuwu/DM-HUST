# S1-F05 implementation plan

**Intake snapshot (superseded by the 22 November release below): BLOCKED at the pre-design gate** · 2026-11-21 · Git branch `main` · Spec Kit feature `005-occupancy-read-access`. [Canonical specification](spec.md)

## Summary

Sprint 1 WBS 1.04 and 1.08 cover read-only reporting. The source review establishes how to count explicit reservation and physical-presence facts. A live dashboard also needs effective housing and assignment facts and an authorized set of rooms for each reader. F05-TIME and F05-SCOPE are open P1 findings. The permitted work at this gate is specification, source review and review of expected examples. The gate records both owners and release conditions. [S1-F05 gate](../../backend/docs/reviews/sprint1/04-design-gate.md) · [Decision register](../../backend/docs/reviews/sprint1/03-design-decisions.md)

## Technical context

The backend is a Java 21 / Spring Boot 3.5.16 modular monolith with PostgreSQL, Liquibase and PostgreSQL integration tests using Testcontainers. The master changelog on this branch includes platform, identity and student changes. S1-F04 effective room/type associations and the Sprint 2 assignment lifecycle are dependencies for live reads. The current checkout supplies no production occupancy reader. [Backend build](../../backend/pom.xml) · [Master changelog](../../backend/src/main/resources/db/changelog/db.changelog-master.xml)

The platform business calendar supplies the configured zone and business date. For an Allocated stay with no check-in or cancellation, a date-only expected end of 21 November releases the bed at local midnight starting 22 November. The calendar alone cannot establish when an actual departure or cancellation happened. [BusinessCalendar](../../backend/src/main/java/vn/edu/hust/dmhust/platform/time/BusinessCalendar.java) · [Recorded clarification](spec.md#session-2026-11-21)

Identity already grants the dashboard operation to Housing Manager and Accommodation Staff. Its permissions API delegates record-level checks to the owning module. The directory has a separate operation. Role mappings alone cannot identify which buildings a reader may see or total. [OperationPermissions](../../backend/src/main/java/vn/edu/hust/dmhust/modules/identity/application/authorization/OperationPermissions.java) · [Permissions](../../backend/src/main/java/vn/edu/hust/dmhust/modules/identity/contract/Permissions.java) · [Permission matrix](../../backend/docs/ba/access-control-matrix.md)

## Constitution check

| Principles | Evidence and consequence |
| --- | --- |
| I–II · Source authority and diagram review | The inventory, audit §12 and counter-review identify the historical PNGs and partial ERD v1. Keep the production mapping blocked. Capacity derives from the applicable immutable type version. |
| III–IV · Access and module boundaries | Identity supplies operation checks. Housing scope and the assignment source need their owners. Student self-service depends on account-to-profile ownership. |
| V–VI · Data integrity and HTTP contracts | Adjacent effective intervals share no bed at the handover. Choosing a storage representation or exposing an endpoint depends on approved semantics and grants. |
| VII–IX · Verification, scope and traceability | Explicit examples support review. WBS 2.05 owns production writers. The canonical ACs and registry distinguish those future tests from actual evidence. |

| Gate | F05 disposition |
| --- | --- |
| G1 · Source inventory | PASS for the reviewed sources. [Inventory](../../backend/docs/reviews/sprint1/00-source-inventory.md) · [Audit §12](../../backend/docs/reviews/sprint1/01-diagram-audit.md) · [Counter-review](../../backend/docs/reviews/sprint1/02-independent-counter-review.md) |
| G2 · Design | BLOCKED by F05-TIME and F05-SCOPE. |
| G3 · Registry structure | PASS for strict structural validation. |
| G4 · Accepted specification | BLOCKED. Of 18 ACs, five are draft, six blocked and seven deferred. |
| G5 · Design and task artifacts | BLOCKED at plan intake. The Phase 1 design review follows release of the affected work. |
| G6 · Schema review | Pending any approved changeset proposal. |
| G7–G9 · Build, execution evidence and human review | F05 runtime outcomes are untested. Human sign-off is pending. |

## Project structure and verification scope

The feature directory holds the [spec](spec.md), [requirements checklist](checklists/requirements.md) and this gate record. The [registry](../../docs/traceability/registry.json) owns the AC-to-BR edges. The following groups reference AC suffixes under `AC-S1-F05-`. Each row describes evidence needed for its criteria.

| AC suffixes | Evidence to review or collect |
| --- | --- |
| 001-02, 001-04, 001-07 | With explicit facts, review zero, full, mixed and future reservations, physical check-in and eligibility for maintenance or inactive rooms/types. |
| 001-01, 001-05, 001-06, 001-09 | Reconcile the reference used for detail and totals. Check adjacent reservations, late events, and continuing reservations either side of a capacity-version switch. Distinguish missing source facts from a known zero. |
| 001-08 | Compare individual room counts and filtered totals with an independent tally of isolated **SYNTHETIC + DEV-ONLY** PostgreSQL records when approved. |
| 001-03, 002-01, 002-05 | Review denied roles and write-only grants. For positive access, apply the approved scope before filters and totals. Exercise a second building and a multi-role reader. |
| 002-02, 002-03, 002-04, 002-06 | Room history reads released under T014. Own-room lookup remains deferred. For the latter, verify the authenticated account, one approved profile and its effective assignment, including foreign and ambiguous ownership. |
| 003-01 through 003-03 | Sprint 2 WBS 2.05. Later writers require one transaction per command, the shared ROOM lock before all overlapping Allocated/CheckedIn checks, deterministic lock order for moves and real PostgreSQL contention evidence across writers. |

## Release conditions

1. **F05-TIME — BA and accommodation owner.** Decide report precision, treatment of late events and missing ends, and which source can reconstruct each reference. For a departure at 09:00 entered at 11:00, specify the expected counts at 10:00 once both facts are known. Review a cancellation, an overstay and a capacity switch against the same rule.
2. **F05-SCOPE — PO, security and housing owners.** Record the authorized operation, principals, room/building scope and aggregate visibility for the dashboard and separately for the directory. Show what a building-A reader can see when filtering for B.
3. Record the authorized dispositions and affected ACs in the decision register. Re-evaluate G2 and G4 for the released scope before designing its data model, read contracts and validation quickstart. Production allocation, check-in, checkout and payment work remain outside this plan.

## Released implementation ? 2026-11-22

GET /api/occupancy accepts optional building and roomStatus filters. The authenticated dashboard operation is required. Resolve scope from the current account on every call. The server samples one reference instant. A read source returns scoped room/type, capacity version and reservation evidence. One PostgreSQL snapshot supplies all fixture data. Return room and building counts with nullable unknown measures and explicit source provenance. The production default returns UNAVAILABLE. Use the synthetic source only with explicit local/test opt-in. No production changeset is authorized.

T005 through T014 implement and test the synthetic slice under modules/occupancy. Historical production acceptance and draft BA rules keep their outstanding statuses. AC-S1-F05-001-02, 001-03, 001-05 and 002-05 have human approval for this delivery. User decision 5 defers the directory. The independent arithmetic, HTTP scope and PostgreSQL reconciliation checks are specified in tasks.md.

## Current read path

[OccupancyController](../../backend/src/main/java/vn/edu/hust/dmhust/modules/occupancy/api/OccupancyController.java) accepts the two optional filters. [ReadOccupancyHandler](../../backend/src/main/java/vn/edu/hust/dmhust/modules/occupancy/application/occupancy/ReadOccupancyHandler.java) obtains the current role scope, samples the clock once, and aggregates only the rows supplied within that scope. [Occupancy](../../backend/src/main/java/vn/edu/hust/dmhust/modules/occupancy/domain/Occupancy.java) evaluates effective events in the configured business zone. A known inactive or maintenance status establishes ineligibility even when capacity is unknown.

[SyntheticOccupancyReadRepositoryAdapter](../../backend/src/main/java/vn/edu/hust/dmhust/modules/occupancy/infrastructure/persistence/adapter/SyntheticOccupancyReadRepositoryAdapter.java) selects the applicable immutable version and authorized rooms in one PostgreSQL statement. The optional fixture is isolated from application migrations. The production default returns UNAVAILABLE. The source includes independent coverage flags for reservation and physical-presence facts so either measure can be unknown. The same handler and read repository support the rent and capacity history endpoints, which apply their own operation permissions. [HTTP contract](contracts/occupancy-api.yaml) · [Running the fixture](quickstart.md)

**Live source (S2-F14 C-18, 2026-12-27).** [LiveOccupancyReadRepositoryAdapter](../../backend/src/main/java/vn/edu/hust/dmhust/modules/occupancy/infrastructure/persistence/adapter/LiveOccupancyReadRepositoryAdapter.java) reads the rooms from `housing.contract.RoomInventoryQuery` and the assignments from `accommodation.contract.ResidencyOccupancyQuery`, and is the default source in place of UNAVAILABLE. The counting rules are the same `Occupancy` class. Buildings of an Accommodation Staff member come from housing's `AccommodationScope`. The report runs in one `REPEATABLE READ` snapshot. The design is in [the 2.05 dependency contracts](../014-s2-allocation-residency/contracts/dependency-contracts.md); its reviews are open, and the AC statuses are unchanged.

Runtime evidence from the development slice can be attached to draft and blocked ACs. Full production criteria still depend on reviewed BA rules and live housing/assignment sources. The registry retains their distinct statuses until those dependencies and CI evidence exist.
