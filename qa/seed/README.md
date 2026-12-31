# Load-test seed (S3-F22, research R-07)

`generate_seed.py` writes one SQL file that fills a throwaway `*_load` database with the dataset of
[`specs/022-s3-system-acceptance-test/contracts/load-profile.md`](../../specs/022-s3-system-acceptance-test/contracts/load-profile.md)
("Dataset"), so that k6 has 3,000 signed-in students without going through the rate-limited
registration route. It is fixture data, as `IdentityFixtures` writes in the integration tests: never
a product path, never run against staging or production (constitution §III; Q-8).

Python 3 standard library only. The same arguments give byte-identical output.

## What it seeds

At the defaults (`--seed 20261230 --students 3000 --staff-finance 10 --staff-accommodation 10`):

| Item | Count |
| --- | --- |
| Buildings `LOAD01` to `LOAD06`, 5 floors each | 6 |
| Room type, 4 beds, with its capacity version and a rent of 600,000 VND from a year ago | 1 |
| Rooms (`AVAILABLE`), 125 per building | 750 (3,000 beds) |
| Student accounts `load-student-00001@example.invalid` to `-03000`, Active, role STUDENT, approved profile, enrollment STUDYING, synthetic ASCII names | 3,000 |
| Staff `load-finance-01..10@example.invalid` (FINANCE_STAFF) and `load-accommodation-01..10@example.invalid` (ACCOMMODATION_STAFF), every seeded building in each accommodation staff member's scope | 20 |
| `staff_scope` rows, one per accommodation staff member, at revision 1 as after one building change in the application | 10 |
| One CheckedIn room assignment per student, with its open residency stay; stay from 30 days ago to 150 days ahead; at most 4 students per room | 3,000 |
| Notices, 10 per student (6 read, 4 unread), all `ROOM_ALLOCATED` notices of the student's own assignment | 30,000 |
| One published intake, open from 1 day ago to 7 days ahead, stay from 180 to 330 days ahead (for `intake-burst.js`) | 1 |

Every account gets the one Argon2id hash given in `--password-hash-file`. Times are SQL expressions on
the database's `now()`; the whole file is one transaction, so every row sees the same instant. The
last statement prints the intake id and its stay range for `intake-burst.js`.

The column sets follow `IdentityFixtures`, `HousingFixtures` (rooms, assignments, stays),
`ApplicationWebIT` (intake) and the Liquibase changelogs (`notice`, `staff_scope`,
`staff_building_assignment`).

## What it does not seed

- **Invoices, meter readings, tariffs and payment claims: BLOCKED by S2-F16.** The student invoice
  routes (`GET /api/me/invoices`, `GET /api/me/invoices/{id}`) are not on `main`, so k6 moves their
  weights to `GET /api/me/home` (load-profile.md), and writing the S2-F15 billing tables by hand
  (results, invoices, lines, ledger events, outcome feed, all append-only) would show data that the
  application never produced. When S2-F16 merges, invoices are to be produced by the application's
  own month-end routes on the seeded residents, not by this generator.
- **Applications.** The intake is empty; `intake-burst.js` creates the applications.
- **Notice deliveries.** No `notice_delivery` row is written, so no e-mail is queued for the seeded
  notices.
- **Residency events and outcome records** of the seeded assignments: the student and staff read
  routes the load profile calls do not need them.

## Running it

1. Bring up the load environment (`qa/load/compose.yaml`) with a database whose name ends in
   `_load` and let the application start once, so Liquibase builds the schema and the bootstrap
   administrator exists.
2. Produce the password hash with the application's own hasher (next section).
3. Generate and load:

   ```sh
   python3 qa/seed/generate_seed.py --password-hash-file load-hash.txt --out load-seed.sql
   psql "$DMS_LOAD_DB_URL" -v ON_ERROR_STOP=1 -f load-seed.sql
   ```

   The file starts with a guard that aborts unless `current_database()` ends in `_load` and
   `user_account` holds no account other than the bootstrap administrator. `--skip-db-guard` exists
   only for `LoadSeedSchemaIT`; never use it against a real database.

## Getting the hash for the real run

The generator never sees a password. It takes one line holding an Argon2id hash
(`{argon2}$argon2id$...`) that the application's hasher produced. `hash_password.jsh` runs
`PasswordHashingConfig.defaultHasher().hash(...)`, the class and parameters the application uses at
its defaults, without starting the application, registering anything or touching a database. The
password comes from the environment variable that k6 also reads.

From the repository root, after `./mvnw -q -f backend/pom.xml compile dependency:build-classpath -Dmdep.outputFile=target/cp.txt`:

```sh
# Linux / macOS
export DMS_LOAD_STUDENT_PASSWORD='…'        # never commit it
jshell --feedback silent --class-path "backend/target/classes:$(cat backend/target/cp.txt)" qa/seed/hash_password.jsh > load-hash.txt
```

```powershell
# Windows PowerShell
$env:DMS_LOAD_STUDENT_PASSWORD = '…'
jshell --feedback silent --class-path "backend/target/classes;$(Get-Content backend/target/cp.txt)" qa/seed/hash_password.jsh > load-hash.txt
```

On Windows (PowerShell or Git Bash) the class-path separator is `;`. `load-hash.txt` must hold exactly one line, the `{argon2}$argon2id$...` hash; the generator refuses anything else, including an empty file when the variable was not set. Delete `load-hash.txt` after loading. If the load environment raises the Argon2 parameters
(`dms.password.argon2.*`), the hash still verifies: an Argon2 hash carries its own parameters.

Alternative without a JDK on the host: register one template account by hand through
`POST /api/auth/register` on a **separate scratch** database (not the `_load` one, whose guard
accepts only the bootstrap administrator) and read its hash with
`psql -Atc "SELECT password_hash FROM user_account WHERE login_email = '<template>'" > load-hash.txt`.

## Tests

- `python -m unittest discover -s qa/seed/tests -p 'test_*.py'` (from the repository root):
  TC-S3-F22-003-05, determinism, counts, capacity, guard, no password and only `example.invalid`.
- `backend/src/test/java/vn/edu/hust/dmhust/system/LoadSeedSchemaIT.java`: the SQL loads into the
  Liquibase schema, counts and capacity hold, the guard refuses a non-`_load` database, and every
  seeded account signs in through `POST /api/auth/login`. Skipped when no Python is on the PATH.
