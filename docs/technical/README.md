# Technical documentation

Feature: S3-F21 (WBS 3.03) · Status: draft

The entry point for developers and operators of the HUST Dormitory Management System. This page links the documents that own each topic and copies none of them. Every relative link on it, and in the other documents under `docs/` outside `docs/traceability/`, is checked by `backend/src/test/java/vn/edu/hust/dmhust/docs/DocumentationLinksTest.java` (AC-S3-F21-007-02).

## Start here

| Need | Document |
| --- | --- |
| What the project is, prerequisites, the checks CI runs | [Repository README](../../README.md) |
| Rules for contributors and agents | [`AGENTS.md`](../../AGENTS.md), [constitution](../../.specify/memory/constitution.md) |
| Backend setup, build, operations (logs, metrics, timeouts, rate limits, email, Google, Finance switches) | [`backend/README.md`](../../backend/README.md), [`backend/AGENTS.md`](../../backend/AGENTS.md) |
| Backend module layout and naming | [`backend/docs/architecture.md`](../../backend/docs/architecture.md) |
| Database migrations | [`changelog/README.md`](../../backend/src/main/resources/db/changelog/README.md) |
| Deployment | [technical](../../backend/docs/deployment.technical.md), [business](../../backend/docs/deployment.business.md) |
| Frontend setup, mocks, checks | [`frontend/README.md`](../../frontend/README.md) |
| Frontend design | [`frontend/DESIGN.md`](../../frontend/DESIGN.md) |
| Every environment variable | [Configuration reference](configuration.md) |

## Reference documents (WBS 3.03)

| Document | Content | Kept true by |
| --- | --- | --- |
| [API reference](../api/openapi.json) | OpenAPI 3 document of all operations, opt-in Finance routes included (`x-dms-opt-in`), public operations marked `x-dms-public`, session requirement and error responses on the others | `OpenApiContentIT` compares it with the live document; Redocly lint |
| [ERD version 3](../design/erd-v3.md) | Every table of the migrated schema, per module | `ErdV3ConformanceIT` |
| [SRS version 3](../srs/srs-v3.md) | Every story and acceptance criterion with its status | `SrsV3ConsistencyTest` |
| [Student guide](../guides/huong-dan-sinh-vien.md), [staff guide](../guides/huong-dan-can-bo.md) | User guides in Vietnamese | Walkthrough records in `specs/021-s3-documentation/walkthroughs/` |

To browse the API interactively, run the backend under the `local` profile (or any deployment with `DMS_DOCS_PUBLIC=true`) and open `/swagger-ui.html`. To regenerate the published copy:

```sh
cd backend
./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test=OpenApiContentIT -Ddms.docs.write-published=true
```

## API test coverage

Every MockMvc request a backend test sends is recorded (test-only `ApiCallRecorder`) to `backend/target/api-coverage/`. After `./mvnw verify`, from the repository root:

```sh
python tools/docs/api_coverage.py            # report mode: writes backend/target/api-coverage/report.md and report.json
python tools/docs/api_coverage.py --mode enforce   # exit 1 when any operation has a gap
```

For each operation the report lists the passing tests that got a 2xx/3xx, a 401, a 403 and a 400 response, and the categories still missing. Only tests that passed in that run count. Format: [`api-coverage-report.schema.json`](../../specs/021-s3-documentation/contracts/api-coverage-report.schema.json).

## Requirements and traceability

| Need | Document |
| --- | --- |
| How requirements trace from BA sources to tests | [Traceability contract](../traceability/TRACEABILITY_CONTRACT.md), [overview](../traceability/TRACEABILITY.md) |
| One feature's stories, plan and tasks | `specs/<NNN-feature>/` |
| Original BA sources (source-locked) | [`backend/docs/ba/`](../../backend/docs/ba/README.md) |
