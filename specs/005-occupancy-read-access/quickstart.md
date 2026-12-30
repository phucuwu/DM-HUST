# Run the S1-F05 development dashboard

1. Start the backend's disposable PostgreSQL database as described in [the backend guide](../../backend/README.md). In that database run [fixture.sql](../../backend/dev/occupancy/fixture.sql) explicitly, for example with `psql -v ON_ERROR_STOP=1 -f backend/dev/occupancy/fixture.sql` from the repository root using your development connection settings.
2. Start the backend using its `local` profile with `DMS_OCCUPANCY_SYNTHETIC=true` and the normal database and DMS authentication settings. The fixture lives in the separate `occupancy_demo` schema. The application reads it and performs no fixture setup on startup.
3. Sign in as a Housing Manager. Open `GET /api/occupancy` using the session cookie. The response includes all visible buildings. Pass `?building=A&roomStatus=Available` to narrow the detail and totals. Refresh repeats the read at a new server reference. A known empty room has zero reservations. Null measures represent insufficient facts.
4. To exercise Accommodation Staff, use the UUID of a signed-in **development** staff account. Add its building to the fixture with a parameterized insert into `occupancy_demo.staff_building(account_id, building)`. Staff with no assignment receive empty detail and totals. A reader assigned only A receives the same empty result for B as for a nonexistent building.
5. In demo mode the response carries `source=SYNTHETIC_DEV_ONLY`. Without `DMS_OCCUPANCY_SYNTHETIC` the dashboard reads the real rooms and assignments, and carries `source=LIVE` and each `roomId`. With the variable set outside the `local` and `test` profiles there is no source, and the response is `source=UNAVAILABLE`.

From `backend/`, run `./mvnw clean verify` with Java 21 and Docker. The occupancy integration tests normally create a fresh PostgreSQL 17 database through Testcontainers. For the occupancy tests alone, an existing disposable PostgreSQL database can be supplied through `DMS_OCCUPANCY_TEST_DB_URL` (JDBC), `DMS_OCCUPANCY_TEST_DB_USER` and `DMS_OCCUPANCY_TEST_DB_PASSWORD`. These tests install fixture and test data there.

### Read room history

Use `GET /api/occupancy/rent-history` or `GET /api/occupancy/capacity-history` with the existing session cookie. Omit the building filter to read all authorized rooms or pass `?building=A` to narrow the result. Each entry identifies the room by building, floor and number. Rent is monthly VND. Rows follow the effective room/type association and include pending schedules. Rerun the idempotent fixture script when upgrading an older demo database.
