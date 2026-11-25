# FE housing read dependencies ? owner decision and delivery

Date: 2026-11-25. Scope: DEP-F09-1 through DEP-F09-4, WBS 1.08.

## Owner authorization

The owner requested implementation of all four items, commits and a pull request in this session.
This releases the general housing directory previously deferred under AC-S1-F05-002-01.
FE-04 also approved these reads; its record exists on `docs/fe-s1-f09-housing-pending`
at `backend/docs/reviews/sprint1/14-approval-record.md`.
The existing DEC section 4.2 operation matrix applies; no grants are added.
Directory reads expose housing metadata across buildings; occupancy retains its existing building scope.

## Nullable dashboard identifier

Owner answer: "??ng ?: th?m roomId nullable, demo tr? null".
The demo source has separate integer identifiers, not real housing UUIDs. Each dashboard room
therefore returns roomId=null. FE enables detail navigation only for a non-null UUID.
No synthetic identifier is presented as a real room identifier.

## Delivery

- DEP-F09-1: building list/detail, status filter, version, soft-delete exclusion.
- DEP-F09-2: room-type list/detail, status filter, current capacity/rent, rent permission.
- DEP-F09-3: room list/detail, building/floor/status filters, version and rent redaction.
- DEP-F09-4: AGREED occupancy contract, Available/UnderMaintenance/Inactive validation,
  explicit nullable roomId and matching HTTP tests.
- Paging follows the platform envelope; count and rows use a repeatable-read transaction.
- No schema migration. Existing effective-date SQL rules are reused; no source diagram changes.

## Verification

198 existing unit/architecture tests passed locally; three added directory unit tests also passed.
Strict traceability validation passed. PostgreSQL HTTP tests are included in HousingDirectoryIT
and OccupancyHttpIT. Local execution is blocked by missing Docker; PR CI must run them.
