# Quickstart validation: S1-F03

**Status (2026-11-21): automated proof runnable; manual walkthrough run, 12 of 12 PASS ([record](walkthrough-2026-11-21.md)).** S1-F03 is implemented on `feat/s1-f03-student-profiles`. The automated proof below runs locally; the strict gates need the source lock renewed with a PO review reference first. Nothing here may be reported as PASS until it has run (Constitution VIII).

## Prerequisites

- S1-F01 and S1-F02 implemented and green.
- Local profile with the development seed: one Housing Manager and one Accommodation Staff account. Test fixtures add one Finance Staff, one Maintenance Staff and one System Administrator besides the bootstrap administrator, plus three students: A approved, B approved, C pending.

## Automated proof (primary)

```text
./mvnw verify
python tools/traceability/traceability/trace.py --source-prefix backend/docs/ --strict validate
python tools/traceability/traceability/trace.py --source-prefix backend/docs/ --strict evidence --reports backend/target/surefire-reports backend/target/failsafe-reports
```

Test layers and tags: [research.md](research.md) R12. Expected: every `ready` S1-F03 AC has a passing method-level tagged test.

## Manual walkthrough

Routes and shapes: [contracts/student-api.yaml](contracts/student-api.yaml). Send `X-XSRF-TOKEN` on every unsafe request.

| # | Step | Expected | ACs |
| --- | --- | --- | --- |
| 1 | A reads `/api/me/home` | Own summary; room `UNASSIGNED`; no notice | 006-01 |
| 2 | A calls `/api/students/{B}`, `/api/students/{A}`, `/api/students/{random}` | Three identical 403 bodies | 002-01, 005-04 |
| 3 | Finance reads B | Only studentId, fullName, email | 005-02 |
| 4 | Finance searches with `phone=09` | 403 | 003-06 |
| 5 | Accommodation Staff reads C (pending) | 404, same body as a random id | 005-05, 005-06 |
| 6 | Staff searches `name=nguyen van duc`, then a name that matches nothing | Accent-free match; then an empty page | 003-04, 003-05 |
| 7 | Administrator corrects A's email to B's in another case | 409 `EMAIL_ALREADY_USED`; nothing changed | 002-06 |
| 8 | Administrator corrects A's name and faculty | 200; audit row with old and new values | 002-03 |
| 9 | A opens home, then history | Notice shown with the date; history lists the correction with role "System Administrator" and no name; notice gone afterwards | 010-01, 010-02, 009-01, 009-02 |
| 10 | A submits a correction request for the email; submits a second | 201, then 409 `CORRECTION_REQUEST_ALREADY_OPEN` | 008-01, 008-03 |
| 11 | Administrator rejects it without a reason, then with one | 400, then REJECTED; A sees the reason | 008-08 |
| 12 | Administrator archives A, then reactivates | A's session gets 401 at once; re-registration with A's email fails; after reactivation the profile is unchanged | 004-01, 004-03, 004-07 |

Concurrency cases (002-07, 002-10, 008-03, 008-10) are proven only by the automated latch tests.

## Evidence to keep

JUnit XML with the commit SHA, `trace.py evidence` output, and a note of every step NOT TESTED with its reason.
