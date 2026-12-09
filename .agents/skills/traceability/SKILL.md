---
name: traceability
description: Keep DM-HUST requirements traceability correct. Use when changing specs/*/spec.md or tasks.md, backend controllers, handlers, domain code or tests, Liquibase changesets, frontend tests for an AC, or docs/traceability/registry.json, and before opening a PR.
---

# Traceability

The chain is: BA source (BR, WBS, decision) → user story (`US-S1-Fnn-NNN` or `US-S2-Fnn-NNN`) → acceptance criterion (`AC-S1-Fnn-NNN-NN` or `AC-S2-…`) → task → code, API or DB asset → test method → CI result. The rules are in `docs/traceability/TRACEABILITY_CONTRACT.md` and constitution Principle IX. This skill is the procedure; `tools/traceability/traceability/trace.py` does the checking. Do not reimplement its checks.

| What | Owned by |
| --- | --- |
| US and AC wording | `specs/<feature>/spec.md` |
| Links (code, test, db, design, delivery) and AC status | `docs/traceability/registry.json` |
| BR wording | original BA files under `backend/docs/` (never edited by agents) |
| Reviewed source hashes | `docs/traceability/source-lock.json` (never edited by agents) |

## Running the tool

Run from the repository root. Use `python` if `python3` is not on the path. The self-tests run with `python3 -m unittest discover -s tools/traceability/traceability/tests -p 'test_*.py'`.

```sh
# Structural check: the pre-PR gate
python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict

# What a change touches: by file, AC, user story, business rule or test
python3 tools/traceability/traceability/trace.py impact --file backend/src/main/java/.../SomeHandler.java
python3 tools/traceability/traceability/trace.py impact --ac AC-S1-F04-001-01
python3 tools/traceability/traceability/trace.py impact --br BR-RM-03
python3 tools/traceability/traceability/trace.py impact --test 'vn.edu.hust.dmhust.SomeIT#method'
```

`impact --file` only finds files already in the registry; an empty result for new code is normal. Search the spec and `tasks.md` for the AC instead.

CI also runs `evidence --source-prefix backend/docs/ --strict` against the JUnit XML from a clean `./mvnw verify`. It fails when a test linked to an `implemented` AC is missing, skipped or failing. You do not need to run it locally; if it fails in CI, fix the test or the link, never the report.

## Procedure

1. **Find the ACs.** Before changing code, find the ACs it serves: the feature's `spec.md` and `tasks.md` (tasks name `[US-…][AC-…][BR-…]`), and `impact` for files you edit. Read each AC's `status` in the registry.
2. **Stop on `draft` or `blocked`.** Do not implement against a `draft` AC or work around a `blocked` one. Tell the user which AC and why, and ask how to proceed.
3. **Backend code.** Put a `// TRACE: US-… AC-… BR-…` comment on the relevant use-case method. Add or update a `code_links` entry (`id`, `path`, `symbol`, `ac_ids`, `br_ids`), or a `db_links` entry for a changeset (`path`, `changeset`, `kind`).
4. **Backend tests.** Tag each test method, not the class, with `@Tag("AC-…")` and each applicable `@Tag("BR-…")`. Add a `test_links` entry (`id` like `TC-S1-F04-001-01`, `path`, `class_name`, `method`, `ac_ids`, `br_ids`). Copy the shape of a neighbouring entry for the same feature.
5. **Frontend tests.** Start the Vitest test name with the AC ID, and name the test file in the task line in `tasks.md`. `trace.py` does not read frontend code or tests yet (constitution Principle X, OPEN), so do not add `frontend/` paths to the registry, leave frontend ACs at their current status, and say in the PR that frontend ACs are not checked by `evidence`.
6. **Status.** Move a backend AC to `implemented` only when its code link exists and its linked tests run and pass. Leave `approval_ref` as it is.
7. **Check.** Run `validate --strict` (above). Fix every problem it reports; do not edit sources or remove links to silence it.
8. **PR.** Commit the registry change with the code and tests it links. List the ACs touched and any that remain `ready`, `blocked` or untested.

## Never

- Run `trace.py lock`, or edit `source-lock.json`.
- Edit BA sources under `backend/docs/`, or reword an AC in `spec.md` without the user's decision.
- Create, change or invent an `approval_ref`, review ID or approval. An agent never approves its own requirement.
- Invent a BR to give an AC a basis; an AC without a BR uses basis `WBS`, `TECHNICAL` or `DECISION` with a reason.
- Change a published US, AC or BR ID.
- Use a class-level `@Tag` to claim coverage, or skip or disable a test to pass a gate.
