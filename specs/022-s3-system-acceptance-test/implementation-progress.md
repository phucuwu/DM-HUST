# S3-F22 implementation progress

Branch `feat/s3-f22-system-tests`, from the spec branch at `6202cf90` (record S3-02 applied). Shared machine with other agents: targeted runs only, no full `./mvnw verify` (coordinator's instruction); CI runs the full build on the PR.

## Results of the targeted runs (2026-12-30, local, Docker on A's machine with other builds running)

Command, from `backend/`: `./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test='JourneyBlockedStepIT,RegistrationToPaymentJourneyIT,DepartureClearanceJourneyIT,LastBedRaceIT,LoadSeedSchemaIT'`. Result: BUILD SUCCESS, 17 tests, 0 failures, 0 errors, 8 skipped.

| Case | Outcome | Note |
| --- | --- | --- |
| TC-S3-F22-001-01 to 001-05 (J1.1 to J1.5) | PASS | registration, sign-in with real cookies and CSRF, profile, approval, evidence, intake, application, approval, ranking job, allocation, check-in, all through routes |
| TC-S3-F22-001-06, 001-07, 001-08, 001-23 | BLOCKED (JUnit SKIPPED) | missing `POST /api/finance/billing-batches`, `GET …/{batchId}`, `POST …/{batchId}/issue` (OPEN-7); S2-F16 routes (OPEN-2) |
| TC-S3-F22-001-11 to 001-13 (J2) | BLOCKED | same billing routes |
| TC-S3-F22-001-21 (notices) | BLOCKED | its other checks passed (one `APPLICATION_APPROVED` notice for S, none for T); missing `AccommodationOutcomeFeed` implementation (OPEN-9) |
| TC-S3-F22-001-22 (isolation) | PASS | |
| TC-S3-F22-001-24 (last bed race) | PASS | |
| TC-S3-F22-001-25 (BLOCKED handling) | PASS | |
| TC-S3-F22-003-05 (seed schema IT) | PASS | 40 students seeded into the test schema; all sign in |

Other checks:
- `python -m unittest discover -s qa/report/tests -p 'test_*.py'`: 13 tests OK (TC-S3-F22-002-01 to 002-05).
- `python -m unittest discover -s qa/seed/tests -p 'test_*.py'`: 7 tests OK (TC-S3-F22-003-05).
- `./mvnw test -Dtest='*Arch*'`: 31 tests OK (ArchUnit does not scan test packages).
- `k6 inspect` (grafana/k6:0.57.0) parses `student-mix.js`, `intake-burst.js` and `smoke.js`.
- `trace.py validate --strict`: PASS with 17 test links and 9 delivery links.
- `pass_rate.py --draft` on the local system-test XML: part (a) gives 7 PASS and 8 BLOCKED. This is a tool check, not the release report: only the system XML was given, so the AC-level cases are NOT RUN.

When the billing or payment routes appear, the BLOCKED stubs log "journey step not written yet (Txxx)" and stay SKIPPED, never PASS. This keeps the producers' own PRs green and shows the gap in the report.

## Not done here

- T016 full `./mvnw verify` (CI does it); T020, T021 release-candidate report and benchmarks (on the release-candidate commit, reference machine); T028 dry run and T029 run of record (A's quiet 4 vCPU / 8 GiB machine); T031 to T033 UAT (humans); T036, T037.
- T009 to T011, T014: blocked by S2-F15 billing-batch routes and S2-F16; T012's allocation notice blocked by OPEN-9.

## Recheck after merging `origin/main` at `86ea81b5` (2026-12-31)

`main` now includes records S3-02 (#295), the S2-F15 correction routes (#286) and the S2-F14 current-room adapter (#308). The billing-batch routes (#285), S2-F16 and an `AccommodationOutcomeFeed` bean are still not on `main`.

- `RegistrationToPaymentJourneyIT` after the merge: 11 tests, 0 failures, 5 skipped. The other system classes passed on the same tree just before (one Maven run at a time).
- Still BLOCKED, unchanged: TC-001-06, 07, 08, 23 (billing-batch routes, #285; S2-F16), TC-001-11 to 13 (same), TC-001-21 (OPEN-9).
- OPEN-10: `CurrentRoomProviderAdapter` exists but is off by default (`dms.accommodation.current-room.enabled`). A home-room assertion in J1.5 failed on the default configuration and was removed again. It is added once the property is on in the release candidate.
- Registry conflict on merge resolved by id: `main`'s registry plus the S3-F22 entries (1 feature, 4 stories, 23 ACs, 17 test links, 9 delivery links); `trace.py validate --strict` PASS.

## Load-kit smoke (2026-12-30)

See [reports/load-smoke-20261230.md](reports/load-smoke-20261230.md). The k6 cookie reset and the integrity double count were found and fixed. `smoke.js` at 50 VUs had 0 errors and a read p95 of 1,387 ms on a shared 2-CPU VM. This is not a result of record. The stack was taken down with `down -v`.

## PR #312 review fixes and BLOCKED recheck (2026-12-31)

Codex findings 1 to 6 are fixed in `4f7d1a0b`. Each new test fails on the previous code:
- 7 of the 21 report tests;
- the registry check, which finds 17 backslash paths in the old registry;
- `IntegritySqlIT`'s Jan 1-2 / Jan 2-3 case, run with the old exclusive end date.

After merging `origin/main` (`684d020f`), the run `RegistrationToPaymentJourneyIT,DepartureClearanceJourneyIT` gives 14 tests, 0 failures, 7 skipped, and each skipped test has a BLOCKED entry.

| Case | Outcome | Why |
| --- | --- | --- |
| TC-001-01 to 05, 22 | PASS | as before |
| TC-001-21 | PASS | `AccommodationOutcomeFeedAdapter` (#293): S has exactly APPLICATION_APPROVED (to the application) and ROOM_ALLOCATED (to the ROOM_ASSIGNMENT); check-in sends none; a second poll adds nothing; T has none |
| TC-001-06 (J1.6) | BLOCKED | `POST /api/finance/billing-batches` gives 201 and `GET …/{batchId}` gives 200 with the production admission. S's February case is incomplete: rent line present, but ELECTRICITY and WATER report `ROOM_UTILITY_SOURCES` MISSING. The routes that would create meters, readings and tariffs are off by default. Not issued; no invoice asserted |
| TC-001-07, 08, 23 | BLOCKED | depend on TC-001-06; S2-F16 student invoice and claim routes are also still unmapped |
| TC-001-11 to 13 (J2) | BLOCKED | start from an issued invoice (TC-001-06); 12 and 13 also need S2-F16 |

When the utility source routes are switched on by default (S2-F15 owner's decision), the same J1.6 method issues the batch and asserts one original invoice. No test-only property or bean substitution is used.

## Billing, payment and departure steps (2026-12-31, after #318)

T009, T010, T011 and T014 are written: every step goes through the S2-F15 and S2-F16 routes in the default configuration. No step is simulated by SQL or a handler call. This section replaces the BLOCKED rows above.

Command, from `backend/`: `./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test='RegistrationToPaymentJourneyIT,DepartureClearanceJourneyIT,JourneyBlockedStepIT,LastBedRaceIT,LoadSeedSchemaIT,IntegritySqlIT'`. Result: 22 tests, 0 failures, 0 errors, 0 skipped.

| Case | Outcome | What is checked |
| --- | --- | --- |
| TC-001-01 to 05, 24, 25 | PASS | as before; S now arrives on 4 February and a roommate on 15 February, so rent and utilities are really shared |
| TC-001-06 | PASS | meters, assignments and tariffs in January; readings, prepare and issue on 1 March; one original invoice |
| TC-001-07 | PASS | S reads the own invoice and sends a claim with a PDF; the claim alone posts nothing |
| TC-001-08 | PASS | Finance confirms with a bank extract; outstanding is 0 for Finance and for S |
| TC-001-23 | PASS | hand table in the test source: rent 535,714 + electricity 163,942 + water 38,462 = 738,118 VND |
| TC-001-11 | PASS | a transfer into the one-bed room is refused before the checkout and accepted after it |
| TC-001-12 | PASS | clearance PENDING with `POSITIVE_POSTED_BALANCE` only, evaluated again after the claim |
| TC-001-13 | PASS | clearance FINAL after the receipt |
| TC-001-21 | PASS | also one INVOICE_ISSUED and one PAYMENT_CLAIM_CONFIRMED for S, in J1 and J2; none for T |
| TC-001-22 | PASS | T is also refused on S's invoice, claim, claim evidence, withdrawal and a claim on S's invoice |

In J2 the departure is recorded on 1 March, effective at the end of February, so the stay touches February only. A checkout later in March would also wait for March's own month result.

Still open: T016 (full `./mvnw verify`, CI), T020, T021, T028, T029, T031 to T033, T036, T037.
