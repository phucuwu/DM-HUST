# Quickstart: validating S1-F04

**Runnable** since the implementation on branch `feat/s1-f04-housing` (2026-11-21). The §4 manual check is also automated by `HousingAuthenticationContractIT`, which signs in through the real S1-F02 flow.

## Prerequisites

- JDK 21 and Docker (Testcontainers starts PostgreSQL 17).
- S1-F01 merged into the base branch.
- S1-F02's identity and student changesets on the base branch (research R12, DEP-2). Before that, only domain and web-slice tests can run.

## 1 Full verification (gate G7)

From `backend/`:

```sh
./mvnw -B -ntp clean verify
```

Expected: every `*Test` and `*IT` passes; zero skipped housing tests.

## 2 Run one acceptance criterion

Tests carry method-level `@Tag("AC-…")`, so a single AC can be run on its own:

```sh
./mvnw -B -ntp verify -Dgroups="AC-S1-F04-006-06"
```

Verified on 2026-11-21: 10 unit tests and 3 integration tests ran, all passed. Both test plugins set `failIfNoTests`, so the AC must have at least one `*Test` **and** one `*IT`. For an AC with integration tests only (for example AC-S1-F04-006-02), add the unit tests of another AC to the group, such as `-Dgroups="AC-S1-F04-006-02,AC-S1-F04-006-06"`.

| Scenario | ACs | Expected |
| --- | --- | --- |
| Same room number in one building vs another | AC-S1-F04-006-02, 006-03 | 409 `ROOM_NUMBER_TAKEN` in B1; 201 in B2 |
| Floor ownership | AC-S1-F04-006-06 | Floor "8" in a 3-floor building gives 400 `FLOOR_OUT_OF_RANGE` |
| Override fields refused and absent | AC-S1-F04-006-04, 006-08 | 400 `FIELD_NOT_EDITABLE`; `information_schema` shows no capacity or rent column on `room` |
| Inactive type | AC-S1-F04-006-05 | 409 `ROOM_TYPE_INACTIVE` |
| Version preservation | AC-S1-F04-004-01 | Version 2 exists, version 1 unchanged |
| Future reservation blocks Inactive; past no-show does not; overstay does | AC-S1-F04-008-02, 008-10, 008-11 | 409, 200, 409 |
| Type deactivated, old reservation survives | AC-S1-F04-005-01 | Association, status and reservation unchanged |
| Pending incoming association | AC-S1-F04-005-02 | 409, plus one REJECTED audit row after rollback |
| Unauthorized roles | AC-S1-F04-001-05, 002-04, 003-03, 004-05, 005-06, 006-07, 007-04, 008-06 | 403 for System Administrator, Accommodation Staff, Finance Staff, Maintenance Staff and Student; success for System Administrator + Housing Manager |
| Races | AC-S1-F04-001-06, 004-04, 008-04 | 20 repetitions; never a room on a superseded version, in a deleted or Inactive building, or above the floor count |

## 3 Traceability evidence (gate G8)

From the repository root:

```sh
python tools/traceability/traceability/trace.py validate --strict --source-prefix backend/docs/
python tools/traceability/traceability/trace.py evidence --strict --source-prefix backend/docs/ --reports backend/target/surefire-reports backend/target/failsafe-reports
python tools/traceability/traceability/trace.py impact --br BR-RM-03
```

Expected: every `ready` S1-F04 AC has a linked test that passed in a real CI run before it is marked `implemented`. The Sprint 2 ACs stay `deferred` and are never reported as passed.

## 4 Manual check (after S1-F02 is implemented)

1. Start Compose PostgreSQL and the service with the `local` profile.
2. Sign in as the seeded Housing Manager.
3. Through the [contract](contracts/housing-api.md), create a building, a room type and a room.
4. Expect the room to be Available, with the type's capacity and rent.
5. Repeat one creation as the seeded Accommodation Staff and expect 403.
