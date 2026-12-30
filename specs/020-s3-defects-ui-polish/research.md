# Research: S3-F20 Legacy defect fixing and UI polish

**Date**: 2026-12-30 | **Spec**: [spec.md](./spec.md)

Each decision was proposed by the agent. Those that depended on a clarification are marked with the ask-sheet question; A accepted every recommended option (record S3-02).

## R-1 Defect inventory method

- **Decision**: build the inventory from six sources checked on 2026-12-30 against `main` at `dd1c2590`: GitHub issues, open PR descriptions, recorded flaky tests and `@Disabled`/`.skip` in code, `TODO`/`FIXME`, blocked or deferred ACs, and a review of the frontend (error-code mapping against the agreed contracts, hints, accessibility, responsiveness against `DESIGN.md`).
- **Rationale**: GitHub issues are not used for defects in this team (0 open, 0 labelled bug), so issue count alone would make "100%" trivially true and meaningless. Defects are recorded in PRs, spec task notes and code.
- **Alternatives**: issues only (rejected, empty); every `fix(...)` commit (rejected: 113 are already merged and closed before the cut-off).

## R-2 DEF-01 `DeliveryRetryIT` clock

- **Finding**: the test builds `ManageDeliveryHandler` with a `MutableClock` that starts at real time + 1 s, while Spring beans (`ManageNoticeHandler`, the staff retry route through `DeliveryWriteRepositoryAdapter`) use `Clock.systemUTC()` from `TimeConfig`. The claim query compares `next_attempt_at <= :now` with `:now` from the test clock.
- **Decision**: make the test the single owner of time. Provide the same `MutableClock` as the `Clock` bean for this test class (a test configuration override of the `Clock` bean, scoped to the notification test context), or start the test clock far enough ahead and advance it explicitly before each `deliverDue`. The first is preferred: one clock, no margin to tune.
- **Rationale**: a margin (for example + 60 s) hides the problem; a shared clock removes it. No production code changes.
- **Proof**: add a test-only delay (for example `Thread.sleep(3000)` in a temporary local run, not committed) and show the class still passes; then 20 repeated runs of the class pass.
- **Alternatives**: `@RepeatedTest` or retries (forbidden by Principle VII).

## R-3 DEF-02 `AccountStatusQueryIT` lock wait

- **Finding**: the test waits up to `PT2S` for one session to appear in `pg_locks` as waiting. Under the full suite with parallel containers, the second transaction can start later than 2 s.
- **Decision**: wait on the observable condition with a longer bound (for example up to 30 s, polling `pg_locks` through the existing `support/LockWaits` helper) and keep the assertion that the deactivation does not complete while the share lock is held. The assertion is unchanged; only the time budget for setup grows.
- **Rationale**: the behaviour under test is ordering, not speed. A longer bound does not weaken it.
- **Owner**: the identity module owner reviews the change (S1-F02 ownership).

## R-4 DEF-04 and DEF-05: adopt PR #188 and PR #183

- **Finding**: `frontend/src/api/client.ts` calls `navigator.locks.request('dms-refresh', task)` without a signal and no request has a time limit. `shared/messages.ts` keeps `produced` as an unbounded `Map`.
- **Decision (Q-2, confirmed S3-02)**: review PR #188 and PR #183 against AC-S3-F20-003-01 to 003-05. If they meet them, rebase, add the missing AC-named Vitest tests and merge them as the fixes. If not, write the fix in an S3-F20 PR and close them with a reference.
- **Rationale**: the PRs already analysed the defects; redoing them wastes the 2-point budget. Their code is still reviewed, not trusted.
- **Limits**: 15 s for data requests, 10 s for CSRF and refresh, taken from #188. They are client limits, not business rules.

## R-5 Error-message coverage test

- **Decision**: one Vitest test reads the error-code tables of the contracts the frontend calls (a list kept in the test, with the contract path for each code) and checks that each code is in `errorText`, `housingErrorText`, or an explicit "handled elsewhere" list (`AUTH_REQUIRED`, `PASSWORD_CHANGE_REQUIRED`, `PROFILE_NOT_APPROVED`, `VALIDATION_FAILED`, `UNKNOWN`). Both language files are checked.
- **Rationale**: stops new codes from silently falling to the generic message (DEF-12 to DEF-15).
- **Alternative**: parse the contract Markdown at test time (rejected: brittle; contracts are not uniform).

## R-6 Accessibility checks (Q-7, confirmed S3-02)

- **Decision**: two layers.
  1. In CI: add `axe-core` (dev dependency) and run it on each route rendered by the existing `renderApp` test helper with MSW. jsdom has no layout, so the colour-contrast and target-size rules are disabled at this layer; names, roles, labels, landmarks and ARIA rules run. Zero serious or critical violations.
  2. In the UI test run: the axe browser extension (or the axe tab of Chrome DevTools) at 360 px and 1280 px for every route, full WCAG 2.1 AA ruleset including contrast. The result count is written in the log row.
- **Rationale**: layer 1 prevents regressions on every PR at low cost; layer 2 covers what jsdom cannot.
- **Alternatives**: a Playwright JS suite with `@axe-core/playwright` (rejected for Sprint 3: new browser tooling in CI is a CI change needing the lead; can follow later); manual only (rejected: not repeatable).

## R-7 UI test log matrix (Q-6, Q-8, confirmed S3-02)

- **Viewports**: 360×800 (small Android), 390×844 (common phone), 768×1024 (the shell's breakpoint, `DESIGN.md` ≥768px), 1280×800 (laptop), 1920×1080 (desktop).
- **Browsers**: Chrome, Edge, Firefox on Windows at desktop sizes; Chrome device emulation at phone sizes; one real Android phone in Chrome at 360 or 390; Safari on iOS only if a device is available.
- **Load control**: to keep the run inside 2 points, the full checklist runs in Chrome at all five viewports; Edge and Firefox run at 1280×800 and Chrome emulation 360×800 only, and the real phone runs the student routes. Rows not run are NOT TESTED with this reason.
- **Mode**: real backend (`docker compose up -d`, local profile with seed data) by default; mocks only for a route the backend cannot reach, stated in the row.
- **Evidence**: Markdown log `ui-test-log.md`; PNG screenshots for FAIL rows only, at most 300 KB each, in `evidence/`.

## R-8 Closure arithmetic

- **Decision**: in-scope = items classified defect, test defect, doc defect or contract defect. Percentage = `fixed / (in-scope − wont_fix)`. `tracked` items count as fixed only when their PR is merged and its tests pass in CI.
- **Rationale**: matches "100% legacy bugs fixed" without hiding items owned by others.
