# S2-F15 backend HTTP handoff — p03-draft-1

**PROPOSED, NOT AGREED, NOT IMPLEMENTED.** Exact review candidate in [openapi.proposed.json](openapi.proposed.json), not runtime springdoc output. Lead and affected consumers, including the frontend contract reviewer, must freeze routes, DTOs and errors before code. No frontend implementation is assigned. Input numeric/file/resource bounds and error/freshness details remain blocked; no green API gate asserted.

## Authentication, authorization and compatibility

Reuse actual `identity.infrastructure.security.AuthCookies.ACCESS = access_token`, HttpOnly at /api; existing rotating refresh cookie/session and configured CORS remain unchanged. Every unsafe request requires existing XSRF-TOKEN / X-XSRF-TOKEN. Existing GET /api/auth/csrf handshake is unchanged. Unsafe methods require CSRF even with valid authentication. Account active/role/forced-password gates remain; do not infer Finance authority from client JSON or JWT roles.

All routes below require Active Finance Staff across dormitory buildings, explicit candidate operations listed in OpenAPI. These candidate names are not added to identity.contract.Operation in P03. Student, Housing Manager, Accommodation Staff, Maintenance and Admin-only accounts receive no Finance mutation/read grants by inheritance. D consumes its purpose-scoped intermodule contract, not these Finance endpoints. F16 owns /api/me invoice/payment/QR/claim endpoints separately; no F16 route introduced here.

Read/write handlers enforce operation first, then row/field scope. Finance may use minimum billing residency facts, not unrestricted profiles/evidence. Target existence hidden from unauthorized callers. Reference mismatches, units and numeric validation require exact approved error details; no SQL/internal evidence in responses. Safe messages and existing envelopes/pagination follow specs/001-platform-foundation/contracts/platform-http.md, not an invented wrapper.

## Candidate operations and exact schema references

Every referenced request/response schema is defined in openapi.proposed.json with required fields and additionalProperties=false. Instants are UTC ISO-8601; billingMonth/effectiveMonth are dates constrained by application to day 1; dueDate is a Vietnam business date. Monetary/register values are exact decimal strings, never JSON float; scale/maxima remain blocked and must be narrowed before acceptance. UUIDs identify existing accounts/rooms, not mutable Student ID. Expected revisions must be rechecked transactionally.

| Method / candidate path | Request -> data schema | Scope / success | Failure cases and AC coverage |
| --- | --- | --- | --- |
| POST /api/finance/meters | MeterCreate -> Meter | Finance meter manage; 201 | invalid utility-unit pair, duplicate register identity; US002 |
| POST /api/finance/meters/{meterId}/assignments | AssignmentCreate -> Assignment | Finance meter manage; 200 | unknown room/meter, temporal overlap, stale revision; US002, Q4 still proposal |
| POST /api/finance/meter-imports | ImportCreate -> Import | Finance reading manage; 201 validation resource, not acceptance | empty/malformed rows, invalid units/register/evidence; valid/duplicate/exception rows retained, zero accepted effect until accept; US002 |
| GET /api/finance/meter-imports/{importId} | path only -> Import | Finance reading read; 200 | missing target; no raw private evidence URL; US002 |
| POST /api/finance/meter-imports/{importId}/accept | AcceptImport -> Import | Finance reading accept; 200 | any exception rejects whole acceptance, conflict/stale revision, missing cutoff/replacement basis; US002 |
| POST /api/finance/utility-tariffs | TariffCreate -> Tariff | Finance tariff manage; 201 | non-future/day-1 date, inconsistent price/scope, stale revision; US003 |
| POST /api/finance/billing-batches | BatchCreate -> Batch | Finance prepare; 201 preview resource, not invoice | invalid month/duplicate student selections; missing facts yields explicit incomplete cases/ready=false rather than successful zero; US004/005/006 |
| GET /api/finance/billing-batches/{batchId} | path only -> Batch | Finance read; 200 | missing target; readiness is revision-bound, never authorization to issue stale data; US005/006 |
| POST /api/finance/billing-batches/{batchId}/issue | IssueBatch -> IssueResult | Finance issue; 200 | advance issuance, due before issue, stale preview, unready cases, concurrent duplicate; Q2 proposal atomic new results; US006 |
| POST /api/finance/invoices/{invoiceId}/adjustments | AdjustmentCreate -> Adjustment | Finance adjust; 200 | blank reason, negative adjusted total, stale basis or duplicate correction identity; repeated identical correction returns original effect, conflicting same identity rejected; US007 |
| POST /api/finance/billing-results/{resultId}/reopen | ReopenResult -> Batch | Finance adjust; 200 controlled new preview under same student-month key | ordinary rerun does not reopen, missing authorized correction or already-issued original conflict; US007 |
| GET /api/finance/invoices/{invoiceId} | asOf optional -> Invoice | Finance invoice read; 200 | missing/unauthorized target, incomplete financial source, reference coverage; US008 |
| GET /api/finance/invoices | filters/pagination -> InvoicePage | Finance invoice read; 200 | invalid pagination/sort/month/reference; same row scope and reference before count/page; US008 |

Invoice list query: page >=0 default 0, size 1..100 default 20, sort only issuedAt or id ascending/descending, default issuedAt descending with id ascending tie-break. studentAccountId, billingMonth and asOf optional. Beyond-last page returns empty items with correct counts. All rows/counts use one reference/snapshot; incomplete totals are not interpreted as zero. Stable row ordering does not alone freeze a changing report/export snapshot. Invoice response is finance-scoped; D's smaller projection is defined separately.

## Error/status candidate mapping

Inherited agreed mappings: 400 VALIDATION_FAILED; 401 AUTH_REQUIRED; 403 FORBIDDEN/CSRF_INVALID; 404 NOT_FOUND. Existing 405/415/429 behavior is preserved rather than suppressed. New candidate 409 codes: METER_ASSIGNMENT_OVERLAP, READING_CONFLICT, IMPORT_NOT_READY, TARIFF_CONFLICT, BILLING_BATCH_NOT_READY, REVISION_CONFLICT, CORRECTION_CONFLICT and NEGATIVE_ADJUSTED_CHARGE. These module codes need approval; they are not runtime declarations. Invalid date/shape remains 400, meaningful business conflicts 409. Repeated completed originals are reused, never blindly reported duplicate-failure after successfully creating a second effect.

503 SOURCE_UNAVAILABLE is an explicit unapproved mapping proposal; agree with platform/consumers or choose an existing safe mapping before implementation. A normal known-incomplete preview can return 200 with complete=false/ready=false; a transport/producer outage cannot impersonate a complete no-charge result. Do not implement the proposed 503 by silently changing platform behavior.

## Examples (candidate payloads, not executed responses)

Preview request, POST /api/finance/billing-batches:

```json
{"billingMonth":"2026-11-01","studentAccountIds":["00000000-0000-0000-0000-000000000001"]}
```

Issue request, POST /api/finance/billing-batches/{batchId}/issue:

```json
{"expectedRevision":"opaque-preview-revision","dueDate":"2026-12-15"}
```

Successful zero-case output uses a noChargeResultIds entry rather than a zero collectible invoice:

```json
{"success":true,"data":{"batchId":"00000000-0000-0000-0000-000000000002","revision":"opaque-committed-revision","invoiceIds":[],"noChargeResultIds":["00000000-0000-0000-0000-000000000003"]},"message":null}
```

Conflict example:

```json
{"success":false,"data":null,"error":{"code":"BILLING_BATCH_NOT_READY","message":"Selected cases are not ready for issuance.","details":[]}}
```

Manual readings and decoded imports use the same ImportCreate row validation. A production multipart/file upload/attachment retrieval contract is still BLOCKED: encoding, MIME/type/size/row limits, durable private storage and evidence authorization must be accepted. The JSON sourceReference is an opaque authorized server reference, not a client-selected filesystem path or arbitrary URL to fetch. Never expose a raw public storage URL. Import validation/source staging does not accept readings. Email belongs to A, outside financial transactions.

## Version and handoff acceptance

p03-draft-1 is a review label, not a shipped API version; /api remains unversioned. New paths are additive candidates, no existing path/field/status renamed. Required reviewers: lead, C, A for permissions/outcomes/platform mappings, D/housing for fact guards and authorized input fields, affected frontend consumer for wire contract. No review signature exists. Freeze exact schema constraints and all remaining limits before real code-first OpenAPI export and backend contract tests. The 13-operation file is a bounded candidate surface, not a claim to cover every history/tariff/evidence endpoint needed for full product delivery; those unresolved reads require owner refinement before tasks can claim complete AC coverage.
