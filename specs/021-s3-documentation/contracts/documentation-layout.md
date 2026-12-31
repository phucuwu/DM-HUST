# Contract: documentation layout and conventions (PROPOSED)

Status: PROPOSED, pending A's answers (D-02, D-03, D-04, D-12) and the owner's agreement to the root `docs/` layout (constitution scope paragraph, TRC-LAYOUT option B).

## Paths

| Path | Content | Language | Generated? |
| --- | --- | --- | --- |
| `docs/api/openapi.json` | Exported OpenAPI 3 document, every opt-in route on | English | yes, checked by `OpenApiPublishedCopyIT` |
| `docs/design/erd-v3.md` | ERD version 3 | English | skeleton generated, prose by hand; checked by `ErdV3ConformanceIT` |
| `docs/srs/srs-v3.md` | SRS version 3 | English | sections 3, 5 and appendix generated; checked by `SrsV3ConsistencyTest` |
| `docs/guides/huong-dan-sinh-vien.md` | Student guide | Vietnamese | no |
| `docs/guides/huong-dan-can-bo.md` | Staff guide, one section per role | Vietnamese | no |
| `docs/guides/images/<taskId>-<width>.png` | Screenshots, fictitious data only | n/a | captured |
| `docs/technical/README.md` | Technical index (links only) | English | no |
| `docs/technical/configuration.md` | Configuration reference | English | no; checked by `ConfigurationReferenceTest` |
| `docs/traceability/` | unchanged | | |

Fallback if the owner refuses root `docs/`: the same tree under `documentation/`.

## Every deliverable starts with

```text
Baseline: <commit sha> (<yyyy-mm-dd>) · Feature: S3-F21 · Status: <draft|reviewed>
```

## Rules

- No file under `backend/docs/` is edited (AC-S3-F21-003-03).
- No secret value, real personal data, cookie or token anywhere (AC-S3-F21-001-04, 005-03).
- Business-rule wording is linked by ID and locator, never copied (AC-S3-F21-004-02).
- Links are relative; every link and anchor resolves (AC-S3-F21-007-02).
- Screen wording in the guides is copied from `frontend/src/shared/messages.ts` (Vietnamese side) so the guide matches the screen.
