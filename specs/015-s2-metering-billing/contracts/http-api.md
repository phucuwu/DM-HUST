# S2-F15 concrete backend HTTP handoff — p08-selected-1

Current internal integration signatures/selected decisions: [integration-v1.md](integration-v1.md), [implementation-resolutions.md](../implementation-resolutions.md). No new HTTP endpoint or shared permission grant is created by these documentation offers.

The user delegates engineering choices in [engineering-resolutions.md](../engineering-resolutions.md). All below are **concrete C-offered contracts**, not shipped endpoints or invented affected-consumer approval. [openapi.proposed.json](openapi.proposed.json) is the exact schema, [validation-limits.json](validation-limits.json) the bounds. Existing P03/P05 artifacts are historical in Git; current Q01–Q11 actions are listed in [external-handoff.md](external-handoff.md).

## Authentication, permission, row and field scope

Candidate read refinement, 2026-12-17: retained cancelled tariff revisions expose `unitPrice:null`, distinct from explicit zero and previous effective fallback. ReadingHistory/TariffHistory items allow empty beyond-last pages (0..100 items). See reading-tariff-read-http-candidate.md. The proposed JSON reflects these technical candidate corrections; consumer review/production activation and original AC lifecycle remain unchanged.

Reuse access_token HttpOnly /api cookie, rotating refresh/session rules, XSRF-TOKEN/X-XSRF-TOKEN unsafe-method protection, existing CORS allowlist, activity/revocation/forced-password/profile gates. No bearer alternative, JWT role trust or Admin inheritance. All listed finance operations require Active Finance Staff, across buildings; role union preserved. Target permission is checked before validation/disclosure, then row/field scope. Not-found/scope-hidden resource uses safe existing denial; unauthorized operation uses 403. D uses trusted purpose-scoped published Java contract, not these HTTP routes. Student self-service/QR/receipt screens/APIs belong to F16, reports/CSV/notifications endpoints to A.

## Exact operations

| Method/path | Operation (A-coordinated catalog) | Request → response data | Success | Owning AC group |
| --- | --- | --- | --- | --- |
| POST `/api/finance/meters` | `FINANCE_METER_MANAGE` | MeterCreate → Meter | 201 | US002; US001 cross-cutting |
| GET `/api/finance/meters` | `FINANCE_METER_READ` | path/query only → MeterPage | 200 | US002; US001 cross-cutting |
| POST `/api/finance/meters/{meterId}/assignments` | `FINANCE_METER_MANAGE` | AssignmentCreate → Assignment | 200 | US002; US001 cross-cutting |
| GET `/api/finance/meters/{meterId}/assignments` | `FINANCE_METER_READ` | path/query only → AssignmentPage | 200 | US002; US001 cross-cutting |
| POST `/api/finance/meter-imports` | `FINANCE_READING_MANAGE` | ImportCreate → Import | 201 | US002; US001 cross-cutting |
| GET `/api/finance/meter-imports/{importId}` | `FINANCE_READING_READ` | path/query only → Import | 200 | US002; US001 cross-cutting |
| POST `/api/finance/meter-imports/{importId}/accept` | `FINANCE_READING_ACCEPT` | AcceptImport → Import | 200 | US002; US001 cross-cutting |
| POST `/api/finance/utility-tariffs` | `FINANCE_TARIFF_MANAGE` | TariffCreate → Tariff | 201 | US003; US001 cross-cutting |
| GET `/api/finance/utility-tariffs` | `FINANCE_TARIFF_READ` | path/query only → TariffPage | 200 | US003; US001 cross-cutting |
| POST `/api/finance/billing-batches` | `FINANCE_BILLING_PREPARE` | BatchCreate → Batch | 201 | US006; US001 cross-cutting |
| GET `/api/finance/billing-batches/{batchId}` | `FINANCE_BILLING_READ` | path/query only → Batch | 200 | US006; US001 cross-cutting |
| POST `/api/finance/billing-batches/{batchId}/issue` | `FINANCE_BILLING_ISSUE` | IssueBatch → IssueResult | 200 | US006; US001 cross-cutting |
| POST `/api/finance/invoices/{invoiceId}/adjustments` | `FINANCE_CHARGE_ADJUST` | AdjustmentCreate → Adjustment | 200 | US007; US001 cross-cutting |
| GET `/api/finance/invoices/{invoiceId}/adjustments` | `FINANCE_INVOICE_READ` | path/query only → AdjustmentPage | 200 | US007; US001 cross-cutting |
| POST `/api/finance/billing-results/{resultId}/reopen` | `FINANCE_CHARGE_ADJUST` | ReopenResult → Batch | 200 | US007; US001 cross-cutting |
| GET `/api/finance/invoices/{invoiceId}` | `FINANCE_INVOICE_READ` | path/query only → Invoice | 200 | US008; US001 cross-cutting |
| GET `/api/finance/invoices` | `FINANCE_INVOICE_READ` | path/query only → InvoicePage | 200 | US008; US001 cross-cutting |
| GET `/api/finance/meters/{meterId}` | `FINANCE_METER_READ` | path/query only → Meter | 200 | US002; US001 cross-cutting |
| POST `/api/finance/meter-replacements` | `FINANCE_METER_MANAGE` | ReplacementCreate → Assignment | 201 | US002; US001 cross-cutting |
| GET `/api/finance/readings` | `FINANCE_READING_READ` | path/query only → ReadingPage | 200 | US002; US001 cross-cutting |
| GET `/api/finance/readings/{readingId}/history` | `FINANCE_READING_READ` | path/query only → ReadingHistory | 200 | US002; US001 cross-cutting |
| POST `/api/finance/readings/{readingId}/corrections` | `FINANCE_READING_MANAGE` | ReadingCorrectionCreate → ReadingRevision | 201 | US002; US001 cross-cutting |
| POST `/api/finance/meter-imports/{importId}/resubmissions` | `FINANCE_READING_MANAGE` | ImportCreate → Import | 201 | US002; US001 cross-cutting |
| GET `/api/finance/utility-tariffs/{tariffId}` | `FINANCE_TARIFF_READ` | path/query only → Tariff | 200 | US003; US001 cross-cutting |
| GET `/api/finance/utility-tariffs/{tariffId}/history` | `FINANCE_TARIFF_READ` | path/query only → TariffHistory | 200 | US003; US001 cross-cutting |
| POST `/api/finance/utility-tariffs/{tariffId}/amendments` | `FINANCE_TARIFF_MANAGE` | TariffAmendmentCreate → Tariff | 201 | US003; US001 cross-cutting |
| POST `/api/finance/evidence` | `FINANCE_EVIDENCE_MANAGE` | raw UTF-8 stream + kind/requestId query → Evidence | 201 | US002; US001 cross-cutting |
| GET `/api/finance/evidence/{evidenceId}` | `FINANCE_EVIDENCE_READ` | path/query only → Evidence | 200 | US002; US001 cross-cutting |
| GET `/api/finance/evidence/{evidenceId}/content` | `FINANCE_EVIDENCE_READ` | path/query only → authorized attachment bytes | 200 | US002; US001 cross-cutting |
| GET `/api/finance/billing-results/{resultId}` | `FINANCE_BILLING_READ` | path/query only → MonthResult | 200 | US006/007/009; US001 cross-cutting |
| POST `/api/finance/balance-references` | `FINANCE_INVOICE_READ` | FinancialReferenceCreate → FinancialReference | 201 | US008; US001 cross-cutting |
| GET `/api/finance/meter-imports/{importId}/rows` | `FINANCE_READING_READ` | importId/page/size → ImportRowPage | 200 | US002; all rows reported, not partial acceptance |

| GET `/api/finance/billing-results/{resultId}/history` | `FINANCE_BILLING_READ` | resultId/page/size → MonthResultHistoryPage | 200 | US006/007/009 |

## Validation, idempotency, sorting and error/status

All mutations carry requestId UUID (raw upload query, JSON commands body). Scope actor+operation+resource+requestId, hash canonical payload; replay same payload returns original effect, conflict 409 IDEMPOTENCY_CONFLICT. Across actors natural uniqueness still protects student-month, meter identity and receipt. Expected revision rechecked after guards; stale→409 REVISION_CONFLICT, no silent refreshed issue. Selected batch max250; JSON rows max500, CSV max50000 and file5MiB. Text limits are Unicode code points, enforced in server in addition to schema hints. Decimal6/integer28 bounds and exact rational interpretation are fixed in validation-limits.

Collections use zero-based SQL pagination default20/max100, whitelisted sort in OpenAPI, unique unsigned UUID ascending appended tie-break (unless id itself is the chosen unique order); beyond-last empty with accurate count. Invoice list/reference captures permitted record set, snapshot/cut and asOf together. referenceId and free asOf mutually exclusive. Retained reference repeats same committed cut; time-only requests create a new reference, not a promise that wall-clock alone identifies an immutable commit snapshot. Details/totals/export all use same FinancialReference. See engineering-resolutions Q33–Q38 for explicit temporal semantics requiring E03 consumer acceptance.

400 VALIDATION_FAILED for shape/bounds/date/unknown fields and file limits; 401 AUTH_REQUIRED; 403 FORBIDDEN/CSRF_INVALID; 404 NOT_FOUND; 409 METER_ASSIGNMENT_OVERLAP/READING_CONFLICT/IMPORT_NOT_READY/TARIFF_CONFLICT/BILLING_BATCH_NOT_READY/REVISION_CONFLICT/CORRECTION_CONFLICT/NEGATIVE_ADJUSTED_CHARGE/IDEMPOTENCY_CONFLICT/CONCURRENT_RETRY/CLOCK_REGRESSION. Existing405/415/429 preserved. Do not add503 ErrorKind: readable missing source returns200 incomplete/reasons/null totals, issue fails409; genuine DB/storage outage uses existing500 INTERNAL_ERROR, no private message. No platform exception/status rewrite here.

## Calculation, corrections and incomplete amounts

Line.calculation and authorized sourceReferences expose service interval, unit/quantity/rate, nights/month length, full-room denominator, exact rational amount and allocated rounding/rule. No co-resident identities/raw evidence/URL. Integer final money; rational intermediates avoid 1/3 float or premature rounding. Tariff is per meter assignment; replacements combine segment costs into room cost before final rounding/sharing.

Invoice.complete=false sets authoritative net adjustments/receipts/outstanding/credit null, nonempty safe completenessReasons; knownAmounts is partial only, never debt-free proof. complete=true requires real totals and no incomplete reasons. Original due/charges/history preserved. Import invalid rows never partially accepted, identical duplicate once; corrected resubmission creates new immutable import linked to parent. Reading/used tariff correction append revision and linked charge delta; future unused tariff amendment also append-only. No generic ignore-anomaly override. Entire month vacant remains deferred, no implicit dormitory-cost activation.

## Storage/security and binary exception

Evidence POST accepts raw text/csv, text/plain or application/json bounded UTF-8 streams (no multipart/global parser change); kind/requestId query avoids new CORS custom headers. It returns opaque evidence UUID, SHA256 and metadata, never private database content or credentials. GET content returns attachment stream with nosniff/generated filename and fresh permission check, binary is envelope-exempt. Finance-owned private PostgreSQL BYTEA is stored transactionally with metadata; no S3 or student ProfileEvidence dependency. Structured replacement/rollover facts required even with attachment. F16 owns receipt images/PDF; not added to F15 by inference.

## Concrete examples (not executed HTTP evidence)

```json
{"requestId":"00000000-0000-0000-0000-000000000010","sourceReference":"00000000-0000-0000-0000-000000000011","rows":[{"meterId":"00000000-0000-0000-0000-000000000012","observedAt":"2026-12-01T00:00:00+07:00","registerValue":"125.125","unit":"kWh","evidenceReference":"00000000-0000-0000-0000-000000000011"}]}
```

Incomplete financial projection fragment (not full invoice envelope):

```json
{"complete":false,"netAdjustmentsVnd":null,"netReceiptsVnd":null,"outstandingVnd":null,"creditVnd":null,"knownAmounts":{"netAdjustmentsVnd":"0","netReceiptsVnd":null,"outstandingVnd":null,"creditVnd":null},"completenessReasons":["SOURCE_UNAVAILABLE"]}
```

## Version/compatibility handoff

p08-selected-1 is a design revision, not /api/v1 or shipped approval. No agreed Sprint1 route/status/session field changed. Earlier unshipped F15 draft consumers must adopt requestId, meterAssignmentId tariff, calculation/sourceRefs, FinancialReference and nullable incomplete totals. Exact proposed DTOs/files owned by C, shared Operation changes A-coordinated; affected consumers/lead freeze E03 before code, no frontend implementation/test modification. Runtime OpenAPI contains implemented/agreed routes only; this draft is not copied into springdoc as fake shipped endpoints.

## Whole-file and source consistency details

CSV import POST has sourceReference/requestId and no rows; parse/validate the entire staged file max50000. Manual JSON rows max500 must equal the complete staged JSON source; a subset of a CSV is not an authorized manual bypass. Import response contains summary counts and first100 rowResults; rows endpoint pages all reports sorted row ascending, no hidden exception. Missing monthly closing/opening coverage blocks billing, not acceptance of an otherwise valid baseline file; unsupported replacement/rollover or invalid/conflicting rows still block whole-file acceptance. No anomaly threshold invented. Distinguish financial input completeness from file structural validity.

sourceCorrectionReference in the original adjustment/reopen wire DTO is a UUID sourceCorrectionId. Same source correction may affect multiple student invoices: exactly once per (invoiceId,sourceCorrectionId), not a globally unique adjustment source key. Reading/tariff origin correction itself has a unique immutable sourceCorrectionId and preserved before/after evidence.

### Permission catalog handoff (exact chosen operation set)

- `FINANCE_AUDIT_READ`: Active Finance Staff; dormitory-wide, purpose-limited fields; no Admin-only inheritance.
- `FINANCE_BILLING_ISSUE`: Active Finance Staff; dormitory-wide, purpose-limited fields; no Admin-only inheritance.
- `FINANCE_BILLING_PREPARE`: Active Finance Staff; dormitory-wide, purpose-limited fields; no Admin-only inheritance.
- `FINANCE_BILLING_READ`: Active Finance Staff; dormitory-wide, purpose-limited fields; no Admin-only inheritance.
- `FINANCE_CHARGE_ADJUST`: Active Finance Staff; dormitory-wide, purpose-limited fields; no Admin-only inheritance.
- `FINANCE_EVIDENCE_MANAGE`: Active Finance Staff; dormitory-wide, purpose-limited fields; no Admin-only inheritance.
- `FINANCE_EVIDENCE_READ`: Active Finance Staff; dormitory-wide, purpose-limited fields; no Admin-only inheritance.
- `FINANCE_INVOICE_READ`: Active Finance Staff; dormitory-wide, purpose-limited fields; no Admin-only inheritance.
- `FINANCE_METER_MANAGE`: Active Finance Staff; dormitory-wide, purpose-limited fields; no Admin-only inheritance.
- `FINANCE_METER_READ`: Active Finance Staff; dormitory-wide, purpose-limited fields; no Admin-only inheritance.
- `FINANCE_READING_ACCEPT`: Active Finance Staff; dormitory-wide, purpose-limited fields; no Admin-only inheritance.
- `FINANCE_READING_MANAGE`: Active Finance Staff; dormitory-wide, purpose-limited fields; no Admin-only inheritance.
- `FINANCE_READING_READ`: Active Finance Staff; dormitory-wide, purpose-limited fields; no Admin-only inheritance.
- `FINANCE_TARIFF_MANAGE`: Active Finance Staff; dormitory-wide, purpose-limited fields; no Admin-only inheritance.
- `FINANCE_TARIFF_READ`: Active Finance Staff; dormitory-wide, purpose-limited fields; no Admin-only inheritance.

Reading/tariff/result histories are SQL-paginated default20/max100 with chronological revision ordering and UUID tie; no unbounded history arrays. MonthResult returns historyCount/current revision, history endpoint returns immutable child revisions. Import row index is zero-based logical data record (header excluded), first100 in summary then page all rows ascending. READing_SOURCE CSV must parse full staged file; manual JSON must match full staged JSON, never a selected CSV subset.

AdjustmentPage also returns its captured FinancialReference. Internal result/reopen changes publish a zero-amount result-state ledger event under the same fence so clearance completeness at a reference uses history, not today's projection; no collectible invoice or student notice is inferred from the internal event.
## Manual retained source encoding — technical v1

The complete retained manual source is the application/json array of the proposed request's rows, with exactly the five string reading fields and1..500 records; see [manual-source-v1.md](manual-source-v1.md). Submitted typed rows must match the full ordered source; a selected CSV/JSON subset is rejected. The internal worker uses the same semantic guards and atomic canonical mapping for both formats. This fixes the previously unspecified private evidence encoding under the user's technical delegation, not a shipped HTTP change or consumer approval. No request/response field, route, shared error kind, cookie/CSRF/session policy or frontend artifact is changed here; the existing consumer freeze remains required before exposing the entry route.

## P07 upstream alignment and ownership boundaries

Operation name is FINANCE_CHARGE_ADJUST exactly as pending PR61; it is not yet a local Operation constant. Use shared ContentionRetry/default DB timeout once PR61 merged; no C helper or SET LOCAL override. C's global audit viewer route/schema are removed from this unshipped draft: A owns GET /api/audit-history?domain=FINANCE with FINANCE_AUDIT_READ, plus report/CSV/failure queues. C emits platform.audit FINANCE context through PR59 and keeps resource-specific source/history endpoints, so the same audit read is not implemented twice.

Internal consumer balance/feed/reference reads are pure snapshots with no locks,writes,ack callbacks or reference insertion. C's POST /balance-references remains its own standalone HTTP command only; notification does not call it inside a last-tier transaction. Preserve existing current cookie/JWT/CSRF/CORS and all Sprint1 agreed routes; draft field refinements still need actual consumer freeze. D has no HTTP endpoint in C and receives no amount/invoice detail in readiness; stable stayId refers to D residency_stay.

File limit remains5MiB and input formats unchanged, but storage is C-owned BYTEA with CHECK(size=octet_length(content)), not student files or S3. Token expiry is not physical deletion. D/A feeds expose only committed,gapless stream positions and safe typed metadata; retention/cursor expiry are in external-handoff.md. A financial NoticeKind/wiring is absent from PR60 and must be delivered by A after C's real port, not declared integrated by this JSON file.
