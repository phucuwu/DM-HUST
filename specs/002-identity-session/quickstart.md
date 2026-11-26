# Quickstart validation: S1-F02

Run the automated checks from a clean checkout. The manual walkthrough uses the local profile.

## Prerequisites

- JDK 21 and Docker. Use PostgreSQL via Compose for the manual walkthrough. [Backend setup](../../backend/README.md)
- `.env` (never committed) with at least `DMS_JWT_SIGNING_KEY`, `DMS_BOOTSTRAP_ADMIN_EMAIL`, `DMS_BOOTSTRAP_ADMIN_PASSWORD`, `DMS_BOOTSTRAP_ADMIN_FULL_NAME`, the database settings, and, under `local`, the seed variables (research B8, B9).

## Automated proof (primary)

```sh
cd backend
./mvnw verify
cd ..
python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict
python tools/traceability/traceability/trace.py evidence --source-prefix backend/docs/ --strict --reports backend/target/surefire-reports backend/target/failsafe-reports
```

The test classes and tags are listed in [research.md](research.md) B12. Expected: every in-scope S1-F02 AC has a method-level `@Tag` test that passed in the JUnit XML.

## Manual walkthrough (local profile)

The routes, codes and shapes are in [contracts/identity-api.yaml](contracts/identity-api.yaml). Use any HTTP client that keeps cookies, and send `X-XSRF-TOKEN` on every unsafe request after `GET /api/auth/csrf`.

| # | Step | Expected | ACs |
| --- | --- | --- | --- |
| 1 | Start with an empty database and the bootstrap variables | One System Administrator, BOOTSTRAP audit row, restart creates nothing | AC-S1-F02-001-01, 001-02 |
| 2 | Sign in as the administrator | 200, then every call except change-password and logout is 403 `PASSWORD_CHANGE_REQUIRED` | AC-S1-F02-011-07 |
| 3 | Change the administrator password | 204; other sessions revoked | AC-S1-F02-012-01 |
| 4 | Register `lan@example.com` | 201; no session; a second registration with `LAN@example.com` is 409 `EMAIL_ALREADY_USED` | AC-S1-F02-010-01, 010-02, 010-08, 010-09 |
| 5 | Sign in as Lan; call any non-profile route | 403 `PROFILE_NOT_APPROVED` | AC-S1-F02-013-01 |
| 6 | Submit the profile | 200, status PENDING | AC-S1-F02-013-02 |
| 7 | As the seeded Housing Manager, list and reject without a reason, then with one | 400, then REJECTED | AC-S1-F02-013-06, 013-11 |
| 8 | Lan resubmits; the manager approves with an old version, then the current one | 409 `PROFILE_VERSION_CONFLICT`, then APPROVED | AC-S1-F02-013-09, 013-05 |
| 9 | Lan repeats step 5's call | Allowed by profile state (the route's own permission still applies) | AC-S1-F02-013-05 |
| 10 | Lan edits the Student ID | Rejected; the phone edit is saved | AC-S1-F02-013-08 |
| 11 | Sign in with a wrong password five times, then the right one | 401 each time, identical bodies; locked until 15 minutes pass | AC-S1-F02-011-02, 011-04, 011-08 |
| 12 | Open two sessions, log out of one | The other still works; the logged-out credential gets 401 at once | AC-S1-F02-003-04, 003-09 |
| 13 | Administrator resets Lan's password with `POST /api/accounts/{accountId}/password-reset` | Temporary password shown once; Lan's sessions revoked | AC-S1-F02-012-04 |
| 14 | Start under `default` with the seed variables | No staff seeded | AC-S1-F02-004-02 |

Time-based checks (30-minute expiry, 15-minute lock) are proven in the automated suite with the injectable clock, not by waiting.

**SC-001.** Time steps 4–6 (register, sign in, submit a complete profile) by hand. The target is under 3 minutes; record the measured time.

## Evidence to keep

- JUnit XML and the CI run URL with commit SHA (S1-F01 AC-S1-F01-001-06).
- `trace.py evidence` output.
- A note of every step above that was NOT TESTED, with the reason.
