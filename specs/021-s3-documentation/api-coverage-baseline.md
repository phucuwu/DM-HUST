# API test-coverage baseline (T024)

Full `./mvnw verify -Dit.test='*IT,!ContainerImageIT'` on 2026-12-31 at commit `ef559ed9` (local, Docker): **BUILD SUCCESS**, 786 unit tests and 1,522 integration tests passed, 0 failed, 0 skipped. Report generated with `python tools/docs/api_coverage.py`. The first full run (2026-12-30, commit `fd470590`) is superseded: the recorder could not yet attribute 427 filter refusals (401/403 answered before any handler matched), and three contract conformance ITs failed on the documentation customizer (fixed in `dcca32b8`).


Commit `ef559ed9dcba72f91d274ee38d8d54efd9731373` · run `local` · 2026-12-30T18:10:38+00:00 · mode `report`

**136 of 153 operations covered; 17 with gaps; result: not 100%.**

Only calls of tests that passed in this run count (AC-S3-F21-002-04).

| Missing category | Operations |
| --- | --- |
| positive | 1 |
| forbidden | 8 |
| invalidInput | 10 |

## Gaps

| Operation | Module | Missing |
| --- | --- | --- |
| `GET /api/auth/csrf` | auth-controller | positive, invalidInput |
| `GET /api/auth/google/callback` | google-sign-in-controller | invalidInput |
| `POST /api/auth/refresh` | auth-controller | invalidInput |
| `GET /api/correction-requests` | correction-request-controller | invalidInput |
| `GET /api/me/applications` | me-application-controller | invalidInput |
| `POST /api/me/cancellation-requests/{requestId}/withdraw` | me-cancellation-request-controller | forbidden |
| `GET /api/me/home` | student-home-controller | forbidden |
| `GET /api/me/notices` | notice-controller | invalidInput |
| `GET /api/me/profile/evidence-files` | student-evidence-controller | forbidden |
| `POST /api/me/profile/evidence-files/{slot}/remove` | student-evidence-controller | forbidden, invalidInput |
| `GET /api/me/room-assignments/{assignmentId}` | me-room-assignment-controller | forbidden |
| `GET /api/me/student-profile/correction-requests` | correction-request-controller | forbidden |
| `GET /api/me/student-profile/history` | student-history-controller | forbidden |
| `GET /api/occupancy/capacity-history` | room-history-controller | invalidInput |
| `GET /api/occupancy/rent-history` | room-history-controller | invalidInput |
| `GET /api/staff-accounts` | staff-account-controller | invalidInput |
| `PATCH /api/students/{accountId}` | admin-student-controller | forbidden |

## Follow-up (2026-12-31)

- **Recorder blind spot found and fixed.** `@WebMvcTest` slices do not load the test auto-configuration list, so their MockMvc calls (for example `CsrfCorsWebTest` on `GET /api/auth/csrf`) were not recorded in the baseline above. The recorder is now also listed in `META-INF/spring/org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc.imports`; the next full run counts them.
- **Gaps closed by `ApiCoverageGapsIT`** (4 tests, passing): the 8 `forbidden` gaps (staff refused the student-only own routes; only the System Administrator edits a student record) and 6 `invalidInput` gaps (`/api/correction-requests`, `/api/staff-accounts`, `/api/me/applications`, `/api/me/notices`, `/api/occupancy/capacity-history`, `/api/occupancy/rent-history`).
- **Reviewed exemptions** (no invalid-input test required; reasons in `tools/docs/api_coverage.py` `NO_INVALID_INPUT` and in the report): `GET /api/auth/csrf`, `POST /api/auth/refresh`, `GET /api/auth/google/callback`, `POST /api/me/profile/evidence-files/{slot}/remove`. Each was probed on the running service: injected token, 401 on a missing credential, 302 for every input, 404 for an unknown slot.
- **Expected result of the next full run: 153 of 153.** Not yet measured; the report must come from a full run (AC-S3-F21-002-04) before the CI step switches to `--mode enforce` (T033).
