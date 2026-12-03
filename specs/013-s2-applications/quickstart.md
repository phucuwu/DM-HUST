# S2-F13 quickstart (draft)

For checking the feature once it is implemented. Commands run from `backend/` with Docker running (see `backend/AGENTS.md`).

```sh
./mvnw spotless:apply
./mvnw test -Dtest='*Application*Test,*Intake*Test,*Appeal*Test,*QueueOrder*Test'
./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test='*Application*IT,*Intake*IT,*Appeal*IT,*AllocationQueue*IT'
./mvnw verify
```

From the repository root before a PR:

```sh
python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict
python3 tools/traceability/traceability/trace.py check-lock
git diff --name-only origin/main...HEAD -- frontend/
```

The last command must print nothing.

## Manual walk-through (local profile)

1. Sign in as Accommodation Staff, `POST /api/intakes` with all fields, then `POST /api/intakes/{id}/publish`.
2. Try `PATCH /api/intakes/{id}`: expect `409 INTAKE_PUBLISHED`.
3. Sign in as an approved, STUDYING student: `GET /api/me/intakes`, then `POST /api/me/applications` with dates inside the intake.
4. Submit again for the same intake: expect `409 APPLICATION_ACTIVE_EXISTS`.
5. As staff, `POST /api/applications/{id}/approve` with the shown `revision`; `GET /api/allocation-queue` lists the student.
6. As the student, `PATCH` the application: it returns to `UNDER_REVIEW` and leaves the queue.
