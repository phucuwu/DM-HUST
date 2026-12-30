# Implementation Plan: S3-F22 system test, load test and UAT

**Branch** `docs/s3-f22-system-acceptance-test` | **Date** 2026-12-30 | **Spec** [spec.md](spec.md) revision 1 (23 ACs, all `draft`) | **Owner** A by delegation ([S3-01])

**Input**: the draft specification and its clarification session (draft assumptions pending A). Source keys are those of [spec.md](spec.md#source-keys).

## Summary

S3-F22 adds evidence, not behaviour:

- **system tests**: backend integration tests that walk journeys J1 (registration to payment) and J2 (departure and clearance) and a last-bed race through the real HTTP stack on Testcontainers PostgreSQL, in the default `./mvnw verify` (research R-01 to R-03);
- **execution report**: a Python helper that maps JUnit/Vitest XML, the registry and the step log to outcomes and a pass rate over system cases plus release-scope AC cases (R-06);
- **load test**: k6 scripts, a deterministic SQL seed generator, a resource-limited compose file and integrity checks, run on A's machine; staging gets a smoke run only (R-04, R-05, R-07);
- **UAT**: script, outcome sheet and sign-off templates; humans fill them (R-09).

No application code, schema, endpoint or permission changes. Design choices: [research.md](research.md); artefacts: [data-model.md](data-model.md); case list, load profile and report formats: [contracts/](contracts/).

## Technical Context

| Item | Value |
| --- | --- |
| **Language/Version** | Java 21 / Spring Boot 4 test code (existing); Python 3 standard library for `qa/report` and `qa/seed`; k6 JavaScript for `qa/load` |
| **Primary Dependencies** | None new in the build. k6 and `psql` are tools on the Tester's machine, not project dependencies |
| **Storage** | Test PostgreSQL (Testcontainers) for system tests; a throwaway `*_load` database for the load test |
| **Testing** | JUnit 5, `PostgresIT`, MockMvc, `TestSessions`, `MutableClock`, `Race`; Python `unittest` for the helpers; k6 thresholds |
| **Target Platform** | CI (system tests); A's machine, 4 CPUs / 8 GiB under Docker limits (load); staging from S3-F23 (smoke, UAT) |
| **Project Type** | Test and QA assets for the existing web application |
| **Performance Goals** | The thresholds of [contracts/load-profile.md](contracts/load-profile.md) (pending Q-2) |
| **Constraints** | No change to business behaviour or security settings; synthetic data only; no agent-filled UAT outcome or sign-off; `tools/` and `registry.json` untouched by this feature |
| **Scale/Scope** | 23 ACs; 15 system cases; about 560 AC-level cases at today's registry; 3,000 seeded students |

## Constitution Check

Pre-design and post-design results are the same.

| Principle or gate | Result |
| --- | --- |
| I Source provenance | PASS: every AC cites WBS row 3.04 or 2.09, or S3-01 / constitution; no BR invented; feature rules cited, not restated |
| II Diagram skepticism | Not applicable: no diagram, entity or schema is designed |
| III Security | PASS by design: full security in system tests; no security setting lowered under load (AC-003-06); synthetic data only (AC-003-05, 004-05); seeding is fixture data in a throwaway `*_load` database through a separate generator, as `IdentityFixtures` does in tests, not an account-creation or bootstrap path of the product (§III; R-07, pending Q-8); passwords from the environment |
| IV Modular monolith | PASS: test code only, in `src/test`; no module boundary changes |
| V Data integrity | PASS: the race case and integrity checks run on real PostgreSQL; no changeset |
| VI HTTP | PASS: uses existing routes only; a missing route is BLOCKED, never added here |
| VII Quality | PASS: no faked green; BLOCKED steps are skipped and reported, not passed (R-03, pending Q-7) |
| VIII Scope | PASS: no Sprint 2 workflow absorbed; 2.09 test evidence only, its review part excluded (pending Q-6) |
| IX Traceability | PARTIAL: registry entries proposed in `registry.proposed-delta.json`; S3 IDs need `chore/s3-kickoff` merged (OPEN-5); non-JUnit evidence for US-002 to 004 has no registry path yet (OPEN-8) |
| X Frontend | PASS: no frontend change; Vitest XML only read |
| G1 Sources | PASS: CSV rows on `main`; S3-01 on `chore/s3-kickoff` (cited by path) |
| G2 Design gate | Not applicable (no schema, diagram or irreversible choice) — to be confirmed by A (Q-13) |
| G3 Registry | NOT TESTED: delta only |
| G4 Spec accepted | BLOCKED: no approval |
| G5 Plan, checklist, tasks, analyze | IN PROGRESS in this folder |
| G6 Schema re-check | Not applicable |
| G7 to G9 | NOT TESTED: no code |

No violation needs justification.

## Project Structure

### Documentation (this feature)

```text
specs/022-s3-system-acceptance-test/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── system-test-catalogue.md
│   ├── load-profile.md
│   └── reports.md
├── checklists/requirements.md
├── tasks.md
├── analysis-report.md
├── registry.proposed-delta.json
└── reports/                     # templates now; filled reports after the runs
```

### Source code (repository root)

```text
backend/src/test/java/vn/edu/hust/dmhust/system/
├── JourneySupport.java              # step log, route check, BLOCKED handling, actors
├── RegistrationToPaymentJourneyIT.java   # J1, TC-001-01..08, 001-21..23
├── DepartureClearanceJourneyIT.java      # J2, TC-001-11..13
├── LastBedRaceIT.java                    # TC-001-24
└── JourneyBlockedStepIT.java             # TC-001-25

qa/                                   # new top-level folder (pending Q-9)
├── README.md
├── load/   compose.yaml, student-mix.js, intake-burst.js, smoke.js, lib/, integrity.sql
├── seed/   generate_seed.py, tests/
└── report/ pass_rate.py, tests/
```

**Structure decision:** system tests stay in the backend build so CI runs them and `trace.py` reads them; everything that runs outside the build goes in `qa/`.

## Phases

1. **Foundation** — journey support and step log; `qa/` skeleton; report templates.
2. **US-001** — J1 to J1.5 now; J1.6 onward written against the agreed routes once OPEN-2/OPEN-7 merge, BLOCKED until then; race; isolation; notices.
3. **US-002** — pass-rate helper and its tests; report template.
4. **US-003** — seed generator, compose, k6 scripts, integrity SQL; dry run at 100 VUs; run of record by A.
5. **US-004** — UAT script per role, forms; session and sign-off by humans.
6. **Polish** — registry delta, trace validation once S3 IDs are accepted, analyze.

Every phase except documentation waits for A's answers (S3-01: the loop stops at the ask sheet). The purely technical journey support (phase 1) changes no business behaviour and could start earlier if A allows it.

## Complexity Tracking

None.
