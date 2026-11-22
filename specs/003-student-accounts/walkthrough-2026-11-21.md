# S1-F03 quickstart walkthrough record (T062)

- **Date:** 2026-11-21.
- **Code:** commit `52596af` on `feat/s1-f03-student-profiles` (implementation `49adde7`), packaged as `dms-backend-0.1.0-SNAPSHOT.jar`.
- **Environment:** developer workstation; `local` profile; a throwaway `postgres:17` container on a private port, migrated from empty by Liquibase at start-up; bootstrap administrator and the development seed (Housing Manager, Accommodation Staff) set through environment variables.
- **Client:** a script driving the HTTP API as the frontend does: cookies, the `XSRF-TOKEN` cookie echoed in `X-XSRF-TOKEN` on every unsafe request.

## Setup

- Students A ("Nguyễn Văn Đức"), B and C registered through `POST /api/auth/register` and submitted their profiles; the Housing Manager approved A and B; C stayed PENDING.
- **Finance and Maintenance Staff accounts were inserted with SQL**, reusing the seeded Housing Manager's password hash, because no operation creates staff accounts (BR-AUTH-85). The test fixtures do the same.

## Steps

| # | Step | Expected | Result | Observed | ACs |
| --- | --- | --- | --- | --- | --- |
| 1 | A reads `/api/me/home` | Own summary; room `UNASSIGNED`; no notice | PASS | 200; own summary, `UNASSIGNED`, notice null | 006-01 |
| 2 | A calls `/api/students/{B}`, `/{A}`, `/{random}` | Three identical 403 bodies | PASS | 403 × 3, identical bodies | 002-01, 005-04 |
| 3 | Finance reads B | Only studentId, fullName, email | PASS | keys `accountId`, `studentId`, `fullName`, `email` | 005-02 |
| 4 | Finance searches with `phone=09` | 403 | PASS | 403 `FORBIDDEN` | 003-06 |
| 5 | Accommodation Staff reads C (pending) | 404, same body as a random id | PASS | 404 and 404, identical bodies | 005-05, 005-06 |
| 6 | Search `name=nguyen van duc`, then a name that matches nothing | Accent-free match; then an empty page | PASS | A found; then 200 with no items, total 0 | 003-04, 003-05 |
| 7 | Administrator corrects A's email to B's in another case | 409 `EMAIL_ALREADY_USED`; nothing changed | PASS | 409 `EMAIL_ALREADY_USED`; A's email unchanged | 002-06 |
| 8 | Administrator corrects A's name and faculty | 200; audit row with old and new values | PASS | 200; `{"faculty":"ICT","fullName":"Nguyễn Văn Đức"}` → `{"faculty":"Physics","fullName":"Nguyễn Văn Đức Anh","actorRole":"SYSTEM_ADMINISTRATOR"}` | 002-03 |
| 9 | A opens home, then history, then home | Notice with the date; history lists the correction by role only; notice gone | PASS | notice `changedAt` set; first entry `PROFILE_CORRECTED` by `SYSTEM_ADMINISTRATOR`, no name, email or id; notice null afterwards | 010-01, 010-02, 009-01, 009-02 |
| 10 | A submits a correction request for the email; submits a second | 201, then 409 `CORRECTION_REQUEST_ALREADY_OPEN` | PASS | 201, then 409 `CORRECTION_REQUEST_ALREADY_OPEN` | 008-01, 008-03 |
| 11 | Administrator rejects it without a reason, then with one | 400, then REJECTED; A sees the reason | PASS | 400; 200 `REJECTED`; A's list shows the reason | 008-08 |
| 12 | Administrator archives A, then reactivates | A's session 401 at once; re-registration with A's email fails; profile unchanged after reactivation | PASS | deactivate 200; A's next call 401; register 409 `EMAIL_ALREADY_USED`; reactivate 200; profile row identical | 004-01, 004-03, 004-07 |

**12 of 12 PASS.** The concurrency cases (002-07, 002-10, 008-03, 008-10) are proven only by the automated latch tests, as the quickstart states.
