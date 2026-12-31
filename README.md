# DM-HUST

HUST Dormitory Management System (DMS): a Spring Boot 4 backend on Java 21 with PostgreSQL, and a React + TypeScript frontend. Requirements are traced from the BA sources to code and tests.

Current business requirements include the [approved Sprint 2 BSPs](backend/docs/ba/Business%20Process%20Specification/Sprint_2_Business_Process_Specifications.md). The [source reconciliation](backend/docs/reviews/sprint2/00-source-reconciliation.md) records their precedence, source-lock coverage and pending changes to Sprint 1 contracts and screens. Business approval and source registration do not establish delivery.

| Folder | What it holds |
| --- | --- |
| [`backend/`](backend/README.md) | API service, database migrations, backend tests |
| [`frontend/`](frontend/README.md) | Web client; runs against the backend or against built-in mocks |
| `specs/` | One folder per feature: user stories, acceptance criteria, contracts, tasks |
| `docs/traceability/` | Requirement-to-test registry and its rules |
| `tools/traceability/` | `trace.py`, the registry checker CI runs |
| `.specify/memory/constitution.md` | Project rules |

## Prerequisites

JDK 21 or newer, Docker, Node.js 22 or newer, Python 3. Maven comes with the wrapper (`backend/mvnw`).

## Try it

- **Frontend only, no backend:** in `frontend/`, copy `.env.example` to `.env.local`, set `VITE_USE_MOCKS=true`, then `npm ci` and `npm run dev`. Mock accounts are listed in [`frontend/README.md`](frontend/README.md).
- **Full stack:** follow [Run locally](backend/README.md#run-locally) in the backend guide, then run `npm run dev` in `frontend/` and open http://localhost:5173.

## Check your work

What CI runs, from the folder shown:

| Folder | Command | Time | Needs |
| --- | --- | --- | --- |
| `frontend/` | `npm run lint && npm run build && npm test` | about 30 s | |
| `backend/` | `./mvnw spotless:apply`, then `./mvnw test` | about 1.5 min | |
| `backend/` | `./mvnw verify` (adds integration tests and SpotBugs) | about 7 min | Docker |
| root | `python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict` | a few s | |

After changing `docs/traceability/registry.json` (an AC status, a story or an AC), regenerate SRS version 3 with `python tools/docs/srs.py` from the root and commit it: `SrsV3ConsistencyTest` (part of `./mvnw test`) fails while `docs/srs/srs-v3.md` shows an old status. After a schema change, regenerate ERD version 3 as described in [`docs/design/erd-v3.md`](docs/design/erd-v3.md#regenerating). After an HTTP change, refresh `docs/api/openapi.json` (see [`docs/technical/README.md`](docs/technical/README.md#reference-documents-wbs-303)). The API test-coverage report is `python tools/docs/api_coverage.py` after `./mvnw verify`.

Faster loops for one test or one file are in [`backend/AGENTS.md`](backend/AGENTS.md) and [`frontend/AGENTS.md`](frontend/AGENTS.md).

## Contributing

Work on a branch and open a pull request against `main`. CI (`.github/workflows/`) must pass. A change to requirements, backend code or backend tests also updates `docs/traceability/registry.json` in the same pull request; see [`AGENTS.md`](AGENTS.md) for the rules agents and people both follow.

Merging to `main` deploys. `heroku-deploy.yml` ships the image built from the root `Dockerfile` (backend plus the built frontend), skipping a commit that is no longer the tip of `main`.
