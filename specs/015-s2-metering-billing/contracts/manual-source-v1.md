# Manual reading source v1

Business source: `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.1 Capture, import and validate meter readings`, steps1–6 and `BIL-Q01`. Selected technical sources: `engineering-resolutions.md`, Q05/Q06/Q07 and the final manual-subset clarification; `http-api.md`, literal `CSV import POST`. Applicable criteria: AC-S2-F15-002-02/03/04/07. Exact JSON evidence encoding is TECHNICAL under the user's recorded delegation; it is not a new BR, human approval or agreed shipped HTTP change.

The retained READING_SOURCE document for manual input has media type `application/json` and is the complete JSON array of the request's `rows`. No requestId, sourceReference or parent wrapper is stored inside that array. The existing proposed import request still carries those outer fields. Each source row has exactly these five case-sensitive string fields, with no unknown or missing fields:

```json
[
  {
    "meterId": "00000000-0000-0000-0000-000000000001",
    "observedAt": "2026-12-01T00:00:00+07:00",
    "registerValue": "125.125",
    "unit": "m3",
    "evidenceReference": "00000000-0000-0000-0000-000000000002"
  }
]
```

Existing private evidence size/UTF-8/SHA256 rules apply, including optional leading BOM. Manual arrays contain1..500 logical rows. Empty/non-array sources, duplicate JSON keys, trailing documents and invalid syntax are rejected. Unknown/missing row fields or non-string values are recorded as row exceptions. Numeric JSON values are never coerced into decimal strings. UUID, decimal, unit and offset/microsecond timestamp rules reuse the same row parser as CSV; future/assignment/evidence/history checks remain in the guarded semantic policy. No binary float, estimated meter value or synthetic monthly cutoff is introduced.

`ManualReadingSourceValidation` retains complete diagnostics for every source row. A bad final row or canonical/file conflict withholds all accepted effects. Structurally invalid sources with no reportable rows fail staging rather than receiving a made-up row. For a valid source, submitted typed rows must match the complete ordered source by meter UUID, actual UTC instant, exact decimal value, unit and evidence UUID. Decimal scale and equivalent explicit offsets do not change the factual value. Missing rows, reordered different observations, changed values or evidence references fail matching. A row-error source also requires the full submitted row count and remains EXCEPTION, never an accepted valid subset.

`ReadingImportProcessor#stageManual` requires actual retained JSON evidence; CSV/text sources cannot be relabeled as manual. Its existing CSV `stage` entry rejects JSON without supplied manual rows. Staging and acceptance reuse the same complete report, source digest, meter guards, post-wait revision check, canonical deduplication and immutable exact-revision acceptance mapping as the CSV path. Acceptance re-parses the entire retained JSON source; it never accepts a caller-selected list instead. Creator/acceptor and atomic rollback semantics are unchanged.

No new endpoint, shared permission, frontend code or client test is delivered. Existing agreed Sprint1 HTTP/cookie/CSRF/CORS behavior stays intact. Consumer review of this unshipped evidence format remains part of the existing lead/entry contract handoff. Source request replay/canonical hashing is the separate internal candidate in import-command-replay-v1.md. Actual A authorization, correction flows and HTTP integration remain separate tasks, not fabricated by this validator.
