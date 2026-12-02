# S2-F15 candidate ERD delta

## P05 current refinement baseline

The user has now explicitly confirmed the DOCX proposed directions and all five P02 choices; see [refinement-decisions.md](refinement-decisions.md) for the verbatim instruction, exact directions and residual R01–R10. This supersedes earlier “user selection only, awaiting selection” wording as to the user's own choice, while retaining historical records. Use the selected directions for refinement, do not ask Q1–Q5 again. Missing concrete inputs and other-owner/global/canonical approvals remain named blockers, not silently supplied. No ready/implemented status, code delivery or A/D/lead acceptance is asserted by this note.

**PROPOSAL / G6 BLOCKED**. Sources: BIL 2.1-2.4, Room BR-RM-39/54/55 and BR-RT-03/04/15/16/32, PAY receipt rules and NOT-Q04; exact paths/locators are retained in spec.md. No DDL/changesets generated.

```mermaid
erDiagram
    STUDENT ||--o{ FINANCE_MONTH_RESULT : owns
    FINANCE_MONTH_RESULT ||--o| FINANCE_INVOICE : issues
    FINANCE_INVOICE ||--|{ FINANCE_INVOICE_LINE : itemizes
    FINANCE_INVOICE ||--o{ FINANCE_ADJUSTMENT : corrects
    FINANCE_INVOICE ||--o{ FINANCE_RECEIPT_EFFECT : settles
    FINANCE_RECEIPT ||--o{ FINANCE_RECEIPT_EFFECT : history
    FINANCE_METER ||--o{ FINANCE_METER_ASSIGNMENT : serves
    ROOM ||--o{ FINANCE_METER_ASSIGNMENT : metered
    FINANCE_METER ||--o{ FINANCE_READING : observed
```

Actual existing student key is account_id UUID. ROOM, room_type_rent_price, room_type_association, room_assignment and platform audit_event remain their owners' structures. Cross-module FK allowed after review; foreign table/repository queries by C forbidden. ERD cardinality is conceptual; transactional initial-line/row requirements cannot all be expressed by FK alone.

| Candidate relation | Fields/constraints and unresolved choices |
| --- | --- |
| finance_meter | UUID PK; utility ELECTRICITY/WATER, unit kWh/m3, stable register identity, versioned register limit/evidence for rollover. Numeric limits OPEN. |
| finance_meter_assignment | UUID PK, meter FK, existing room FK, effective UTC interval, evidence; nonempty interval, no meter serving two rooms simultaneously. Q4 reverse room+utility nonoverlap proposed. A cross-table CHECK cannot enforce utility identity: review composite key/copied immutable utility consistency or serialized guard. |
| finance_import / finance_reading | Import id/source digest/object/ref, actor/outcome/revision/times; reading id/meter/observed/accepted times, exact decimal value/unit, optional import id for manual entry. Duplicate meter+observed instant counts once, conflict held; preserve reading correction revisions and billed basis. First reading is baseline only. |
| finance_tariff | id, utility/assignment applicability, exact decimal price, effective month, actor/time; one applicable monthly price, immutable history. Scope/precision OPEN. |
| finance_month_result | id, student_account_id FK, billing_month day 1, UNIQUE(student,billing_month), current revision and immutable result history. Completed no-charge correction reopens same identity, preserving previous result; exact lifecycle OPEN. |
| finance_invoice / line | Invoice id, month-result UNIQUE FK, reference UNIQUE, issue instant/due date, immutable original total/basis revision. Lines have invoice FK, room/type/month attribution and source assignment/rent/reading/tariff revisions, nights/days/quantity/exact basis/rounded amount/rule version. Retain reproducible minimum snapshots, no profile/evidence dump. Due >= business issue date application invariant. |
| finance_adjustment | id/invoice FK, signed amount, nonblank reason, actor/posted instant/service period, source correction identity UNIQUE. No overwriting prior events. Adjusted-charge >=0 enforced under invoice guard, not a single-row CHECK. |
| finance_receipt / effect | F16-owned in candidate finance module. Trusted receiving-account-scoped receipt identity UNIQUE; multiple effect history entries, at most one active invoice effect per receipt via reviewed constraint. Not UNIQUE invoice_id: installments permitted. Eligible reverse/repost atomic across two invoices. |
| finance_outcome | Candidate stable event/source id+revision, owner/recipient, type/posted time. Originating outcome atomic with source, delivery separate. Coordinate with A: an accepted transactional outcome port may replace this new table. Never clone audit_event. |

The user confirmed unsigned canonical-byte UUID ordering for the selected money rule, as recorded in refinement-decisions.md. No numeric(p,s), length/size/provider or physical temporal exclusion strategy has been supplied or claimed G6-approved. Derived debt/credit/overdue/settlement are not independent authoritative persisted balances. UTC timestamps; business dates use injected Clock/BusinessCalendar.

## Conditional append-only migration sequence

1. Accepted schema/lock/source/API decisions and G6 before any new changeset. Lead coordinates master include after referenced identity/student/housing/accommodation migrations.
2. New finance files in dependency order: meter, assignments, imports/readings, tariffs, month-result/history, invoice/lines, adjustments, outcomes; F16 receipt/claims have separate admission. One logical change per changeset (separate tables, indexes, FKs and checks). Never edit applied Sprint 1 files.
3. PostgreSQL range exclusion/btree_gist versus guarded writes needs extension availability and owner review. Optimistic version alone cannot prevent temporal overlaps.
4. Test fresh empty DB and upgrade from applied Sprint 1 baseline populated with synthetic accounts/stays/prices/history/audit; compare old identities and amounts. No fabricated readings/debt backfill. Discover existing future obligations explicitly before any import/reconciliation.
5. Failed new changeset rolls back that change. Applied mistakes get later corrective changesets, no production down migration/data deletion. Concurrent startup cannot double-apply; Hibernate validates after both upgrade paths.
6. Private evidence storage retains dependencies for issued invoices/unresolved disputes; orphan cleanup must not delete linked evidence. Storage/archive/disposal remains review-blocked.

## Candidate field locator index (P04 trace anchors)

This index gives exact Entity.field citations for the candidate constraints in the relation table above. It adds no approved storage constraint. Snake-case labels normalize the table prose for task references; column spelling remains a proposal. Nullability/scale/limits not settled above remain BLOCKED, not inferred here. finance_receipt/effect remain F16-owned dependency references, not F15 migration delivery. Rejected candidate fields must be reconciled by reviewed updates to this index and dependent tasks, never silently implemented.

- `finance_meter.id`, `finance_meter.utility`, `finance_meter.unit`, `finance_meter.register_identity`, `finance_meter.register_limit`, `finance_meter.evidence_revision`: constraints and open choices are those of the corresponding candidate relation row above.
- `finance_meter_assignment.id`, `finance_meter_assignment.meter_id`, `finance_meter_assignment.room_id`, `finance_meter_assignment.effective_from`, `finance_meter_assignment.effective_to`, `finance_meter_assignment.evidence_reference`, `finance_meter_assignment.utility`: constraints and open choices are those of the corresponding candidate relation row above.
- `finance_import.id`, `finance_import.source_digest`, `finance_import.source_reference`, `finance_import.actor`, `finance_import.outcome`, `finance_import.revision`, `finance_import.recorded_at`: constraints and open choices are those of the corresponding candidate relation row above.
- `finance_reading.id`, `finance_reading.meter_id`, `finance_reading.observed_at`, `finance_reading.accepted_at`, `finance_reading.register_value`, `finance_reading.unit`, `finance_reading.import_id`, `finance_reading.source_revision`: constraints and open choices are those of the corresponding candidate relation row above.
- `finance_tariff.id`, `finance_tariff.utility`, `finance_tariff.assignment_scope`, `finance_tariff.unit_price`, `finance_tariff.effective_month`, `finance_tariff.actor`, `finance_tariff.recorded_at`: constraints and open choices are those of the corresponding candidate relation row above.
- `finance_month_result.id`, `finance_month_result.student_account_id`, `finance_month_result.billing_month`, `finance_month_result.revision`, `finance_month_result.result_history`: constraints and open choices are those of the corresponding candidate relation row above.
- `finance_invoice.id`, `finance_invoice.month_result_id`, `finance_invoice.reference`, `finance_invoice.issued_at`, `finance_invoice.due_date`, `finance_invoice.original_total`, `finance_invoice.basis_revision`: constraints and open choices are those of the corresponding candidate relation row above.
- `finance_invoice_line.id`, `finance_invoice_line.invoice_id`, `finance_invoice_line.room_id`, `finance_invoice_line.room_type_id`, `finance_invoice_line.service_month`, `finance_invoice_line.assignment_revision`, `finance_invoice_line.rent_revision`, `finance_invoice_line.reading_revision`, `finance_invoice_line.tariff_revision`, `finance_invoice_line.nights`, `finance_invoice_line.month_days`, `finance_invoice_line.quantity`, `finance_invoice_line.exact_basis`, `finance_invoice_line.rounded_amount`, `finance_invoice_line.rounding_rule_version`: constraints and open choices are those of the corresponding candidate relation row above.
- `finance_adjustment.id`, `finance_adjustment.invoice_id`, `finance_adjustment.amount`, `finance_adjustment.reason`, `finance_adjustment.actor`, `finance_adjustment.posted_at`, `finance_adjustment.service_period`, `finance_adjustment.source_correction_identity`: constraints and open choices are those of the corresponding candidate relation row above.
- `finance_outcome.event_id`, `finance_outcome.source_id`, `finance_outcome.source_revision`, `finance_outcome.owner`, `finance_outcome.recipient`, `finance_outcome.type`, `finance_outcome.posted_at`: constraints and open choices are those of the corresponding candidate relation row above.
- `finance_receipt.receiving_account_scope`, `finance_receipt.receipt_identity`: constraints and open choices are those of the corresponding candidate relation row above.
- `finance_receipt_effect.receipt_id`, `finance_receipt_effect.invoice_id`, `finance_receipt_effect.active_effect`, `finance_receipt_effect.reversal_identity`: constraints and open choices are those of the corresponding candidate relation row above.
