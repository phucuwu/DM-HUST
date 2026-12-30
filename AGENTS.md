# Agent guide

HUST Dormitory Management System (DMS): a Spring Boot 4 backend (`backend/`) and a React + TypeScript frontend (`frontend/`), with requirements traced from BA sources to tests.

This file is a map. Read the linked documents for the rules themselves; `backend/AGENTS.md` and `frontend/AGENTS.md` hold the commands for each part.

## Where things are

| Need | Read |
| --- | --- |
| Project rules (authority, security, architecture, traceability, frontend) | `.specify/memory/constitution.md` |
| A feature's user stories, acceptance criteria, plan and tasks | `specs/<NNN-feature>/` (`spec.md`, `plan.md`, `tasks.md`, `contracts/`, `data-model.md`) |
| Backend module layout and naming | `backend/docs/architecture.md` |
| Backend setup, build, operations | `backend/README.md` |
| Database migrations | `backend/src/main/resources/db/changelog/README.md` |
| Original BA sources (business rules, decisions) | `backend/docs/` |
| Frontend setup, mocks, checks | `frontend/README.md` |
| Frontend design | `frontend/DESIGN.md` |
| Project documentation: API reference, ERD v3, SRS v3, user guides, configuration | `docs/technical/README.md` |
| Traceability rules and registry | `docs/traceability/TRACEABILITY_CONTRACT.md`, `docs/traceability/registry.json` |
| CI | `.github/workflows/` |

Specs 001 to 005 are backend features; 006 to 009 are frontend features. AC IDs look like `AC-S1-F09-001-01`, where `F09` is the feature number.

## Rules

1. Never commit `backend/.env`, `frontend/.env.local` or any secret value. Settings come from the environment.
2. Backend `./mvnw verify` needs Docker for the Testcontainers integration tests. Without Docker it fails rather than skipping.
3. Run `./mvnw spotless:apply` in `backend/` before `./mvnw verify`; the format check fails the build.
4. Never edit or delete an applied Liquibase changeset. Fix a mistake with a new changeset.
5. Never run `trace.py lock`, never weaken a CI gate, and never add a CVE exception or SpotBugs exclusion without a documented review. Do not edit BA sources under `backend/docs/` to make a test or check pass.
6. Update `docs/traceability/registry.json` in the same PR as the code and tests it links.
7. Before opening a PR, check traceability from the repository root:

   ```sh
   python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict
   ```

   Use the `traceability` skill (`.agents/skills/traceability/SKILL.md`) for what to update when it fails or when you change requirements, code or tests. After changing `tools/traceability/`, also run its self-tests: `python3 -m unittest discover -s tools/traceability/traceability/tests -p 'test_*.py'`.

Every check CI runs, with run times, is listed in `README.md` under "Check your work".

An agent never approves its own requirement and never invents an approval or review ID (constitution, Principle IX).
