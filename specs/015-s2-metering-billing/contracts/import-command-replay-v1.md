# Import command replay v1

Sources: `http-api.md`, literal `## Validation, idempotency, sorting and error/status`; `engineering-resolutions.md`, Q53 and whole-source/manual clarification; `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.1 Capture, import and validate meter readings`, steps1–6 and `BIL-Q01`. Applicable ACs: AC-S2-F15-002-02/03/07. Canonical encoding and cache namespaces are TECHNICAL choices realizing the selected contract under the user's recorded implementation delegation, not new BRs or shared permissions.

`ReadingImportCommands` composes the existing request persistence and complete-source processor inside the caller's mandatory read-write transaction. The caller must perform real fresh actor/session/operation/row-scope authorization and early identity locks first, on **every attempt including replays**. These methods are internal C code, not HTTP entry handlers or authorization adapters. No boolean authorization flag, default grant or unavailable A producer is substituted.

## Exact namespaces and canonical payload

The persisted key remains actor + operation + resource + request UUID. CSV and manual staging deliberately share operation `READING_IMPORT_STAGE_V1` and resource `imports`: changing mode/source/parent under one request is a payload conflict, not a second namespace. Acceptance uses `READING_IMPORT_ACCEPT_V1` and the canonical import UUID as resource. These are private replay identifiers, not new Operation catalog entries or HTTP paths. Preserve their compatibility; a version change requires an explicit replay/migration review.

`ReadingImportRequestIdentity` SHA256-hashes a sequence of UTF-8 fields, each prefixed with its 4-byte big-endian byte length. The first field is `F15-IMPORT-REQUEST:v1`.

| Command | Following canonical fields |
| --- | --- |
| CSV stage | `CSV`, source UUID, parent UUID or reserved `-`, `0` |
| Manual stage | `MANUAL`, source UUID, parent UUID or `-`, row count; then each ordered row's meter UUID, observed Instant, register decimal, unit, evidence UUID |
| Accept | `ACCEPT`, import UUID, nonnegative expected revision |

UUIDs use canonical lowercase text. Instants use UTC Instant text at microsecond precision. Register values use exact BigDecimal with trailing zeroes removed and plain decimal text; `1` and `1.000` are the same typed payload. Unit and evidence/order changes remain distinct. Parent absence cannot collide with a UUID, and length prefixes prevent delimiter collisions. Actor, request UUID and server creation time are excluded from payload because the first two belong to the key and time changes on retry. No binary float, JSON property order or arbitrary whitespace is used as an identity basis.

## Transaction and response semantics

Claim the request at the existing early finance_request tier **before** the processor acquires meter guards. The winning attempt creates its import UUID only after the claim. It stores the actual typed command result as an object response in the same transaction as staged/import/canonical/revision/acceptance changes. Finance013's deferred completion and immutable-result checks remain in force. The cache version is fixed by the operation namespace; strict typed readers reject unknown/ambiguous/malformed snapshots rather than manufacturing a response.

A replay with the same payload restores the original result and does not call the processor again. This deliberately returns the original staging snapshot even if the import has since been accepted; a separate authorized read supplies its current state. Acceptance replay works after the parent revision advanced because it restores the committed original result before attempting a new acceptance. Changed source, mode, parent, ordered manual facts or expected revision fails with the existing internal IDEMPOTENCY_CONFLICT condition. Concurrent identical attempts wait at the request key and return one effect. Failure after processor completion, cache serialization or response storage rolls back the entire command, including the request claim; a later retry can safely perform it once.

Real PostgreSQL tests cover lost-response replay, exact original snapshot, changed payload, CSV/manual mode collision, equivalent manual decimal scale, failure after cache completion with full rollback, rerun and concurrent request retry. Unit tests also prove missing/read-only caller transaction and malformed cache do not run another effect. Test fixtures supply real synthetic owned sources; their staff metadata does not stand in for HTTP authorization proof.

No migration, shared enum/config, frontend or public HTTP contract is added. A-protected entry handlers, cookie/CSRF/error-envelope mapping and actual audit/consumer integration remain separate. Other Finance mutations still need their own canonical payloads and command integration; this source-command slice does not complete issuance or the full F15 feature.
