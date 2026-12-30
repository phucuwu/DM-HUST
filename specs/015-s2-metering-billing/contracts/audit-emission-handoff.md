# Finance audit emission handoff

Status: C preparation for T241, refreshed 2026-12-27 against main `3d1d109a`.
**Superseded for the catalog and emission (2026-12-30):** the event catalog was
agreed in record 29 and the producers are wired; see
[finance-audit-catalog-proposal.md](finance-audit-catalog-proposal.md) §8 and §9.
The constraints below still hold.

## Authority and available capability

`backend/docs/reviews/sprint2/11-approval-record-s2-f17.md`, X-5, records that
business owners write audit rows through `platform.audit` and provide their event
type lists to A. C agreed to provide its list later; that agreement does not name
the event types. Record 22 X-6 delegates the gap-marking catalog to A.
The [catalog section for Finance](../../017-s2-notifications-reports/contracts/audit-event-catalog.md#23-finance-owner-c-206-and-207-module-finance-and-208)
lists A's debt-report export and confirms that C emits no Finance audit rows yet.

`spec.md`, AC-S2-F15-010-01, requires actor, source identity, recorded time,
effective/service period where applicable, original/correcting values and the
required reason. Its registry status remains blocked by F15-P00-06. The user's
implementation authorization allows the selected C design work, but does not
create the missing consumer event-type agreement.

Available platform types are `AuditEntry`, `AuditContext`, `AuditRecorder`, and
`AuditedOperations`. `AuditContext` already accepts domain `FINANCE`.
`AuditRecorder.record` requires the caller's actual transaction and participates
in its rollback. A owns audit query/history, so C needs no duplicate viewer.

## Concrete producer integration map

| Existing C command | Stable source to retain | Effective value and immutable change | Replay boundary |
| --- | --- | --- | --- |
| `ReadingImportCommands.accept` | accepted import ID, source/evidence identity and retained reading revisions | observation periods/values from accepted sources, never file bytes | emit only for a newly accepted source, not cached request replay |
| `ManageTariffHandler.schedule` | tariff ID, assignment ID and returned revision | effective month, utility and exact price | after successful new write, inside request transaction |
| `ManageTariffHandler.amendFuture` | tariff ID, correction origin ID and old/new revision | effective month, cancellation/price change, retained reason/evidence link | after successful amendment; cached replay emits nothing |
| `ManageBillingIssueHandler.issue` | stable original invoice and month-result identities | service month, original issued amount and retained calculation/source identity | one successful source issuance; replay does not duplicate |
| `ManageAdjustmentHandler` | adjustment ID, invoice ID and source-correction origin | exact delta and corrected amount; original invoice remains immutable | no duplicate event for request replay or no-op correction |

The rows are source/transaction mappings, not proposed event-type strings. A
complete catalog must distinguish initial schedule from amendment/cancellation,
issuance from adjustment, and accepted imports from rejected inputs. Meter
installation/replacement and manual source correction need the same catalog
review if included in its final coverage.

## Payload, reason and transaction constraints

- Use the actor resolved by the actual fresh command authorization; role is
  `FINANCE_STAFF` only where that authorization establishes it. Do not trust
  client-supplied actor/role/context fields.
- Keep row identities and exact monetary/source revision values. Store no raw
  uploaded file, receipt copy, credentials, session token or profile payload.
  Evidence is referenced by its owner record and retrieved under owner access.
- Record success in the same transaction as domain changes, request completion
  and publication. Audit persistence failure must roll back the entire change.
  Do not swallow it or write success asynchronously after commit.
- `AuditEntry.MAX_REASON` is now 1000 code points following PR165, which matches
  the Finance amendment/correction limit. Verify the full reason is preserved
  at that limit.
- `AuditContext.correctsEventId` is an audit-event UUID, not a Finance correction
  origin UUID. Current recorder returns void. Do not pass a Finance UUID into
  that field. Agree how the original audit identity is retained/looked up before
  claiming correction-to-original audit linkage; source origin linkage remains
  in the Finance record.
- Rejected-event logging is a separate catalog decision. `AuditedOperations`
  refuses an existing transaction and writes a declared rejection after rollback.
  Do not wrap nested Finance commands in it or weaken that guard.

## Required proof after the handoff

1. Successful mutation commits exactly one source-linked FINANCE audit row;
   original replay returns the same business result without another audit row.
2. Failure of audit persistence rolls back business, request and publication
   effects; retry can complete once with exactly one audit row.
3. Fresh role revocation or malformed/unauthorized input cannot produce a false
   success audit row. Any rejected row follows the agreed rejection catalog.
4. Unicode reason boundaries preserve the full owner reason and agreed audit
   representation. Long valid input cannot fail unexpectedly at audit creation.
5. A's actual Finance audit-history reader sees the correct actor/context/source
   with authorized permissions and no raw evidence. Corrections link the original
   audit identity according to the accepted mechanism.

T241 remains open for emission pending these concrete catalog/representation
decisions. C has completed this producer mapping and can implement it once the
contract is established; A's delivered platform is no longer an infrastructure
blocker.
