# Implementation Plan: S3-F20 Legacy defect fixing and UI polish

**Spec**: [spec.md](./spec.md) | **Date**: 2026-12-30 | **Status**: Accepted with the spec: G4 PASS by A (record S3-02). Clarifications confirmed.

## Summary

Close the 17 legacy items found at the cut-off (`main` at `dd1c2590`) and record the two WBS 3.02 deliverables: the defect register ([contracts/defect-register-format.md](./contracts/defect-register-format.md)) and the mobile and desktop UI test log ([contracts/ui-test-log-format.md](./contracts/ui-test-log-format.md)). Fixes are small and spread over two backend test classes, the frontend client, the message catalogues, one hint and one accessible name. Two defects are fixed by other features' open PRs and only tracked. Research: [research.md](./research.md).

## Technical context

- **Backend**: Java 21, Spring Boot 4, JUnit 5, Testcontainers PostgreSQL. Touches only test code (`DeliveryRetryIT`, its test configuration, `AccountStatusQueryIT`, `support/LockWaits`). No production class, route, schema or changeset.
- **Frontend**: React, TypeScript strict, Vite, TanStack Query, MSW, Vitest with jsdom. Touches `api/client.ts`, `api/csrf.ts`, `shared/messages.ts`, `messages.vi.ts` / `messages.en.ts`, `shared/ui/MobileNav.tsx`, the housing and application helpers, `features/profile/ProfileForm.tsx`, and tests. New dev dependency: `axe-core` (Q-7, confirmed S3-02).
- **Documents**: `defect-register.md`, `ui-test-log.md`, `evidence/` in this directory.
- **Budget**: WBS 3.02 is 2 points over weeks 14 to 15. The matrix in R-7 is reduced to fit.
- **Unknowns**: none blocking the plan; Q-1 to Q-10 in A's ask sheet can change classification and the browser matrix, not the design.

## Constitution Check

| Item | Result |
| --- | --- |
| I | PASS planned. No new behaviour; each fix cites the AC, contract or `DESIGN.md` rule it restores. `ROOM_TYPE_INVALID` is not mapped until the housing contract lists it (OPEN-F20-1). |
| II, IV, V, VI | Not applicable: no schema, module boundary, stored data or HTTP contract change. |
| III | PASS planned. The client still never reads a token; session end only on 401/403 from refresh (no weaker check). DEF-05 removes a cross-session text leak. |
| VII | PASS planned. Flaky tests are fixed at their cause; nothing is disabled, skipped or retried (AC-S3-F20-002-03). |
| VIII | PASS planned. Missing Sprint 2 screens stay out (Q-3). Every log result is PASS, FAIL, BLOCKED or NOT TESTED. |
| IX | Spec IDs `US-S3-F20-*`, `AC-S3-F20-*`. All ACs `ready` (record S3-02) except AC-S3-F20-004-04 `blocked`. Registry entries applied to `docs/traceability/registry.json` (T002). No approval ID is invented. |
| X | PASS planned. Every frontend AC (US-003 to US-005) gets a Vitest test named with its ID, AC-S3-F20-005-04 included (T035); every page keeps loading, empty and error states. US-001, US-002 and US-006 are not frontend ACs: their evidence is the register, the UI test log and the backend tests. |
| G1 | PASS: sources are the WBS 3.02 row and the inventory sources listed in the spec, checked 2026-12-30. |
| G2, G6 | Not applicable: confirmed by A for G2 (record S3-02); no schema change, so no G6. |
| G3 | NOT TESTED for S3-F20 entries (not in the registry yet). The unchanged registry must still validate. Code does not start until T002 puts the entries in `registry.json` (Principle VII). |
| G4 | PASS: A approved every AC, 2026-12-30 (record S3-02); AC-S3-F20-004-04 stays `blocked` on OPEN-F20-1. |
| G5 | This plan, [tasks.md](./tasks.md), the checklist and [analysis.md](./analysis.md) are complete. A accepted the sheet built on them (record S3-02) and asked for implementation; A confirms the artifacts on the PR (G9). |
| G7 | Backend `./mvnw verify`; frontend `npm ci`, `npm run lint`, `npm run build`, `npm run test:ci`; per PR. |
| G8 | NOT TESTED: S3 IDs not yet read by `trace.py`; frontend evidence not read (Principle X). |
| G9 | Review by A and the repository owner; the identity module owner reviews DEF-02. |

## Design decisions

1. **One clock in `DeliveryRetryIT`** (R-2): the test's `MutableClock` is the `Clock` bean for that test context, so every due time is written and read on the same clock.
2. **Lock wait on the condition** (R-3): poll `pg_locks` up to 30 s for the waiting session; the ordering assertion is unchanged.
3. **Adopt #188 and #183 if they meet the ACs** (R-4, Q-2); otherwise write the fix here and close them with a reference.
4. **Track, do not duplicate, #189 and #288**: the register shows them `tracked` until merged.
5. **Error catalogue coverage test** (R-5) with an explicit "handled elsewhere" list.
6. **Two-layer accessibility** (R-6): `axe-core` on rendered routes in Vitest (no contrast or target-size rules in jsdom), browser axe during the UI run.
7. **Hint text** (DEF-10): change only the existing `housing.capacityNote` strings in both languages; no new key.
8. **Register first**: the register file is created from the spec's inventory before any fix PR, so every PR can cite its `DEF-NN`.

## Project structure

```text
specs/020-s3-defects-ui-polish/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md, analysis.md
├── contracts/defect-register-format.md, contracts/ui-test-log-format.md
├── checklists/requirements.md
├── registry.proposed-delta.json
├── defect-register.md        (created by T003)
├── ui-test-log.md            (created by T004)
└── evidence/                 (FAIL screenshots only)
backend/src/test/java/vn/edu/hust/dmhust/
├── modules/notification/application/delivery/DeliveryRetryIT.java
├── modules/notification/support/NotificationTestConfig.java (or a test config for the clock)
├── modules/identity/application/AccountStatusQueryIT.java
└── support/LockWaits.java
frontend/src/
├── api/client.ts, api/csrf.ts
├── shared/messages.ts, shared/messages.vi.ts, shared/messages.en.ts
├── shared/ui/MobileNav.tsx
├── features/housing/helpers.ts, features/applications/helpers.ts, features/profile/ProfileForm.tsx
└── test/a11y.test.tsx, shared/errorCatalogue.test.ts (new tests)
```

Exact file names follow what exists when the work starts; the paths above are from `dd1c2590`.

## Delivery order

1. Register (US-001) and the first UI run on the cut-off commit (US-006), so polish defects found by the run enter the register early.
2. Flaky tests (US-002): highest value for every other PR.
3. Client resilience (US-003), via #188 and #183.
4. Messages and accessibility (US-004, US-005).
5. Closing UI run on the release-candidate commit and closure report.

## Risks

| Risk | Mitigation |
| --- | --- |
| #188 or #183 conflict with later frontend work | Rebase early (week 14); if the rebase is large, write a smaller fix in S3-F20 |
| The UI run finds more defects than 2 points allow | Register them with severity; A decides `wont_fix` or move to WBS 4.1 for low items (needs a recorded decision) |
| The flaky-test fix in identity needs its owner's review | Ask in week 14; DEF-02 stays `in_progress` until reviewed |
| Seed data does not reach some pages (for example an appeal) | Use mocks for that row and say so |
