# Implementation Plan: S1-F10 Frontend room rent and capacity history

**Spec**: [spec.md](./spec.md) | **Date**: 2026-11-26

## Constitution Check

| Item | Result |
| --- | --- |
| I, VI, X | PASS planned. Two `AGREED` operations of `occupancy-api.yaml`. |
| III | PASS. Read-only; grants from `OperationPermissions`; `FINANCE_STAFF` excluded per T014. |
| IX | Waits on OPEN-F10-1. G8 NOT TESTED. |
| G4 | BLOCKED until the PO approves. |
| G5 | Plan, tasks, checklist; analyze before code. |

## Design

1. `HISTORY_ROLES = ['HOUSING_MANAGER', 'ACCOMMODATION_STAFF']` in `permissions.ts`; route
   `/lich-su-phong`; menu entry.
2. Two queries in `features/housing/api.ts`: `useRentHistory(building)`,
   `useCapacityHistory(building)`; each also runs unfiltered for the building choices.
3. One page with two tabs (`?tab=rent|capacity`), reusing `Table`, `SelectField`, `StatusBadge`,
   `rent()` and `formatDate()`.
4. "Sắp áp dụng" when `effectiveFrom` is after now.
5. Mock handlers with a few entries per building, one future entry, and an override for
   `UNAVAILABLE`.
