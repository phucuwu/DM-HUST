# Private rollover evidence document v1

This is C's technical representation for the selected F15 implementation, not a new BA rule, endpoint, producer approval or permission grant. Source: `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.1 Capture, import and validate meter readings`, steps 2–6, and `BIL-Q01`. Applicable ACs: AC-S2-F15-002-02/05/06. The BA requires actual observations, documented register limit and retained evidence; the exact structured encoding below is TECHNICAL under the user's recorded implementation delegation.

The existing proposed private evidence upload contract still accepts bounded UTF-8 `application/json`, `text/csv` and `text/plain`; no image/PDF parser or public content route is added. Existing 5 MiB limit, actor authorization, private retrieval and generated filenames in `http-api.md` remain applicable. A successful upload alone does not verify a rollover. `RolloverEvidenceDecoder#decode` requires kind `ROLLOVER` and the exact document below. Missing, malformed, ambiguous or unsupported evidence keeps the affected import unready.

```json
{
  "version": "v1",
  "meterId": "00000000-0000-0000-0000-000000000001",
  "registerLimit": "100",
  "cycleCount": 1,
  "observations": [
    {"observedAt": "2026-12-01T00:00:00Z", "registerValue": "99"},
    {"observedAt": "2026-12-01T01:00:00Z", "registerValue": "2"}
  ],
  "reason": "Observed crossing"
}
```

JSON has exactly these six root fields and exactly the two observation fields. Duplicate keys, unknown/missing keys, trailing documents and type coercion are rejected. Quantities are decimal strings, never JSON floating point. `cycleCount` is the integer 1: this version represents exactly one documented full cycle; unsupported multiple cycles require explicit refinement and are not guessed from a decreased register. The limit is the rollover modulus. Values are nonnegative, strictly below the positive limit, with at most 12 integer and 6 fractional digits and no exponent. Both observation times include an explicit offset and at most microsecond precision; closing is strictly after opening. The reason has 1–1000 Unicode code points and cannot be whitespace only.

CSV has exactly this header and one data row, using the same RFC4180 scanner as the reading source. Quoted commas/newlines are permitted in the reason. An optional UTF-8 BOM is supported. `text/plain` uses JSON when its first non-whitespace character is `{`, otherwise the exact CSV schema.

```csv
version,meterId,registerLimit,openingObservedAt,openingRegisterValue,closingObservedAt,closingRegisterValue,cycleCount,reason
v1,00000000-0000-0000-0000-000000000001,100,2026-12-01T00:00:00Z,99,2026-12-01T01:00:00Z,2,1,Observed crossing
```

The evidence UUID comes from retained server metadata, not document content. Snapshot loading verifies actual bytes against stored SHA256 and size, validates UTF-8/purpose, and decodes the proof. ReadingBatchPolicy additionally matches meter ID, configured modulus, both actual observations and the exact row evidence UUID before using `limit - opening + closing`. Closing greater than opening still includes the documented full cycle. Attachment presence never supplies a limit, observation or assumed cycle.

## Snapshot and transaction handoff

`MeterWriteRepository#lock` acquires existing Finance meter rows in PostgreSQL UUID ascending order inside the caller's read-write transaction. Missing meters are returned as missing; no guard or synthetic meter is created. Parent actor/room locks must already follow the agreed global order. The source coordinator must hold every applicable meter guard through source validation, canonical inserts and import acceptance; the read repository alone cannot authorize or acquire those locks.

`ReadingSnapshotReadRepository#readFor` requires that caller transaction. It reads only Finance-owned tables: meter definitions; exact assignment IDs plus competing room/utility intervals; the preceding/equal and following accepted reading for each requested observation; the latest accepted reading for each meter; and actual referenced evidence. Requested history is marked complete only after every database query succeeds, including a known absence for a first baseline. PostgreSQL/transport failures propagate and are never converted to empty successful history, verified evidence or zero consumption. At most 1000 input points/IDs are sent in one query, and evidence bodies use a transactional fetch-size-one cursor. The reader reuses the meter/period and room/utility/period indexes already delivered in Finance002. No duplicate indexes or production-master edits are needed.

No HTTP, A authorization producer, D residency adapter, F16 posting behavior or cross-owner acceptance is delivered by this internal reader. The full command coordinator and integrated authorization tests remain separate tasks.
