# S1-F05 design decisions and release conditions

**2026-11-21 · Draft for the BA, accommodation owner and security reviewer.** Source discovery used the [inventory](00-source-inventory.md). The [primary audit §12](01-diagram-audit.md) and [counter-review](02-independent-counter-review.md) identify two material findings. Human approval of the affected ACs is outstanding.

## Decisions already on record

| Decision | Effect on S1-F05 |
| --- | --- |
| Q-06, Q-07, BQ-07, Q-15 and Q-17 | Bed count comes from type capacity. The Sprint 1 dashboard reads business today on open and refresh, with building and room-status filters and per-building totals. The timezone is configurable, default `Asia/Ho_Chi_Minh`. Allocation, check-in and checkout move to Sprint 2. [BA decisions §§1, 2, 4.7, 7](01-ba-decisions.md) · [WBS 1.04, 1.08 and 2.05](../../DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv) |
| Q-13, Q-14 and A7 | The role table distinguishes dashboard and directory reads. The project permits a read-only assignment table in Sprint 1. The accommodation lifecycle and command contracts remain Sprint 2 dependencies. A PNG relationship adds no persistence requirement. [BA decisions §§4.2, 4.6](01-ba-decisions.md) · [PO record items 2–3](05-approval-record.md) |
| Historical and partial dependencies | C3 addresses use of D-04/D-05 as schema sources. FND-16/30/33 remain relevant to repeated stays, deactivation versus reporting, and the incomplete lifecycle. F04's own status-guard decisions apply to that operation. [Counter-review, Limits of prior approvals](02-independent-counter-review.md) · [Gate §§3–4](04-design-gate.md) |

## Findings awaiting human disposition

| Finding | Decision and release evidence | Affected work |
| --- | --- | --- |
| **F05-TIME · P1 OPEN** | On 2026-11-21 the user selected option A for a date-only expected end on an Allocated stay with no check-in or cancellation. It reserves through that day and stops at local midnight starting the next calendar day. [Clarification and example](../../../../specs/005-occupancy-read-access/spec.md#session-2026-11-21). Still open for BA and accommodation review: report precision, actual check-in/checkout/cancellation times and history, open ends and overstays. Demonstrate end=start handover, one continuing reservation across a capacity switch, and occupancy on both sides of checkout. | **BLOCKED** for the live report, historical/period readings and production data mapping. An example with explicit effective facts can still have a determinate expected answer. |
| **F05-SCOPE · P1 OPEN** | PO/security and housing owners to record each read operation, authorized principals, resource filter and treatment of aggregates. Show an in-scope and an out-of-scope building, a multi-role reader, and a staff member with only a write grant. Dashboard and general room-list grants must be considered separately. | **BLOCKED** for positive staff exposure and dependent design. The owner-only student lookup has a separate Sprint 2 dependency. |

The existing BA wording and diagrams remain the source evidence. Record the approving human, decision and affected ACs here or in a linked approval record before marking either finding APPROVED or RESOLVED. Recheck the [gate](04-design-gate.md), [spec](../../../../specs/005-occupancy-read-access/spec.md) and [machine-readable links](../../../../docs/traceability/registry.json) against that decision. F05 currently authorizes specification and review only. Any future nonzero demo fixture is **SYNTHETIC + DEV-ONLY**.
