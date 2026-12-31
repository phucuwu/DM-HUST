# Data model: S3-F21

S3-F21 adds no database table. The entities below are documentation and test-report records, held in files.

## Operation

| Field | Type | Rule |
| --- | --- | --- |
| `method` | GET, POST, PUT, PATCH, DELETE | |
| `path` | route pattern, e.g. `/api/rooms/{roomId}` | unique with `method` |
| `module` | identity, student, housing, occupancy, application, accommodation, finance, notification | from the controller package |
| `security` | `public` or `protected` | from the OpenAPI security requirement |
| `permissionGated` | boolean | true when some signed-in role is refused (403 expected) |
| `takesInput` | boolean | true when the operation has a path variable, query parameter or body (400 expected) |
| `optInProperty` | string or null | e.g. `dms.finance.tariff-read-api.enabled` |
| `requestMediaTypes` | list | the appeal POST has `application/json` and `multipart/form-data` |

Source of truth: the exported OpenAPI document with every opt-in property on. 153 operations at the baseline.

## Recorded call (one JSON line per MockMvc request)

| Field | Rule |
| --- | --- |
| `testId` | JUnit unique ID of the running test method |
| `method`, `pattern` | `pattern` = matched route pattern, or `UNMATCHED` |
| `status` | HTTP status returned |
| `contentType` | request content type or null |

## Coverage record (per operation, per CI run)

| Field | Rule |
| --- | --- |
| `operation` | `method` + `path` |
| `positive`, `unauthenticated`, `forbidden`, `invalidInput` | lists of passing test IDs with a 2xx/3xx, 401, 403, 400 response |
| `required` | categories required by AC-002-01 to 002-03 from `security`, `permissionGated`, `takesInput` |
| `gaps` | `required` categories with an empty list |

State: an operation is **covered** when `gaps` is empty. The run is **100%** when every operation is covered. Schema: `contracts/api-coverage-report.schema.json`.

## Schema object (ERD v3 check)

Table, column (name, type, nullable), primary key, foreign key (columns, target table and columns), unique constraint; each with its owning module (Liquibase changelog folder). Liquibase's own tables are excluded. 69 tables at the baseline.

## Guide task

| Field | Rule |
| --- | --- |
| `taskId` | `SV-nn` (student) or `CB-<role>-nn` (staff) |
| `route` | frontend route from `permissions.ts`, or `none` |
| `roles` | roles allowed by `permissions.ts` and the access-control matrix |
| `status` | `on-screen` or `not-yet-available` |

Inventory: `contracts/guide-task-inventory.md`.

## Walkthrough record

Walker (team role letter, not the author), date, commit, guide, per task: result `pass` / `fail` with the step that failed and the fix. Format: `contracts/walkthrough-record.md`.
