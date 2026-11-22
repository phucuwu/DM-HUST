# S1-F05 design decisions and release conditions

**2026-11-21 · Draft for the BA, accommodation owner and security reviewer.** Source discovery used the [inventory](00-source-inventory.md). The [primary audit §12](01-diagram-audit.md) and [counter-review](02-independent-counter-review.md) identify two material findings. The dispositions below release the synthetic dashboard slice and track its live-source dependencies.

## Decisions already on record

| Decision | Effect on S1-F05 |
| --- | --- |
| Q-06, Q-07, BQ-07, Q-15 and Q-17 | Bed count comes from type capacity. The Sprint 1 dashboard reads business today on open and refresh, with building and room-status filters and per-building totals. The timezone is configurable, default `Asia/Ho_Chi_Minh`. Allocation, check-in and checkout move to Sprint 2. [BA decisions §§1, 2, 4.7, 7](01-ba-decisions.md) · [WBS 1.04, 1.08 and 2.05](../../DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv) |
| Q-13, Q-14 and A7 | The role table distinguishes dashboard and directory reads. The project permits a read-only assignment table in Sprint 1. The accommodation lifecycle and command contracts remain Sprint 2 dependencies. A PNG relationship adds no persistence requirement. [BA decisions §§4.2, 4.6](01-ba-decisions.md) · [PO record items 2–3](05-approval-record.md) |
| Historical and partial dependencies | C3 addresses use of D-04/D-05 as schema sources. FND-16/30/33 remain relevant to repeated stays, deactivation versus reporting, and the incomplete lifecycle. F04's own status-guard decisions apply to that operation. [Counter-review, Limits of prior approvals](02-independent-counter-review.md) · [Gate §§3–4](04-design-gate.md) |

## User-approved dashboard decisions · 2026-11-22

| Finding | Decision and release evidence | Affected work |
| --- | --- | --- |
| **F05-TIME · RESOLVED for the approved read slice** | User decision of 2026-11-22, items 1–3 and 6. Use effective event time once recorded. A departure at 09:00 posted at 11:00 releases both counts at 09:00 when reconstructed. Until recorded, the latest known CheckedIn state continues past the expected end. An open-ended Allocated stay reserves from its start to cancellation or check-in. CheckedIn reserves and counts physically until checkout. Use one reference per refresh. Missing precision/history makes the affected measure and dependent totals unavailable. | Release the synthetic read calculation and production unavailable response. Production facts depend on S1-F04 and Sprint 2. |
| **F05-SCOPE · RESOLVED for the dashboard** | User decision of 2026-11-22, item 4 amended: Housing Manager sees the whole campus. Accommodation Staff sees only assigned buildings. Require the dashboard operation. Combine actual grants for multi-role staff. Filter scope before detail, filters and totals. Missing building assignments give staff an empty visible set. | General directory deferred under item 5. Student self-service and accommodation writes retain their Sprint 2 dependencies. |

The user approved items 1, 2, 3, 5 and 6 and amended item 4 in the implementation request on 2026-11-22. The authorization covers the read-only dashboard, SYNTHETIC + DEV-ONLY PostgreSQL source, and explicit unavailable response for production. Source diagrams and BA texts retain their recorded provenance.

## T014 room history approval

On 2026-11-22 the user released both room-scoped history reads. Housing Manager sees rooms campus-wide. The assigned-building accommodation role is the existing ACCOMMODATION_STAFF. Use current assignments on every read. Finance alone receives neither room-history operation. The previously delegated type-level grants have separate scope. The existing synthetic-source boundary applies. T015 through T019 belong to Sprint 2.
