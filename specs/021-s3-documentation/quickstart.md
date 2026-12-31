# Quickstart: validating S3-F21

Validation guide for after implementation. Nothing here is implemented yet. Paths follow D-02 (pending).

## Prerequisites

JDK 21, Docker (Testcontainers), Node 20 for `npx @redocly/cli`, and a local run as in `backend/README.md` for screenshots and walkthroughs.

## 1 API reference (US-001)

```sh
cd backend
./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test='OpenApiContentIT,OpenApiPublishedCopyIT'
npx --yes @redocly/cli@1.34.3 lint ../docs/api/openapi.json --extends=minimal
```

Expected: both ITs pass; the inventory holds 153 operations at the baseline; lint reports no error. `./mvnw test -Dtest=OpenApiSecretScanTest` passes.

## 2 Coverage report (US-002)

```sh
cd backend
./mvnw verify            # records calls under target/api-coverage/
<generator per P-01> --mode report target/api-coverage target/surefire-reports target/failsafe-reports
```

Expected: `target/api-coverage/report.md` lists every operation; `totals.result` is `100%` once the gaps are closed. To see the gate work, disable one test locally (do not commit): the report lists that operation's missing category and, in `enforce` mode, exits non-zero.

## 3 ERD v3 (US-003)

```sh
./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test=ErdV3ConformanceIT
git diff --stat origin/main -- backend/docs      # expected: empty
```

## 4 SRS v3 (US-004)

```sh
./mvnw test -Dtest=SrsV3ConsistencyTest
```

Expected: pass; every registry story and AC appears once with its status.

## 5 Guides (US-005, US-006)

1. Start the backend (`local` profile) and frontend with the fictitious demo data.
2. A non-author follows each task of `docs/guides/huong-dan-sinh-vien.md` and `huong-dan-can-bo.md` and fills a record per `contracts/walkthrough-record.md`.
3. Expected: every row `pass`; no screenshot shows real data.

## 6 Technical index (US-007)

```sh
./mvnw test -Dtest='ConfigurationReferenceTest,DocumentationLinksTest'
```

## 7 Traceability

```sh
python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict
```

Runs only after `chore/s3-kickoff` is merged and the lead applies `registry.proposed-delta.json`.
