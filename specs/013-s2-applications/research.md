# S2-F13 research and engineering choices (draft)

Each choice is a proposal for the lead. None is agreed.

| ID | Question | Proposal | Alternatives rejected | Why |
| --- | --- | --- | --- | --- |
| R-01 | Where does 2.04 live? | New module `application` with `contract`, `api`, `application/<resource>`, `domain`, `infrastructure` per `architecture.md` | Inside `accommodation` | Separate ownership from D; ArchUnit module rules apply unchanged |
| R-02 | Resources | `Intake`, `Application`, `Appeal`, `AllocationQueue` (read and claim) | One `Application` resource for everything | One controller per resource and audience is the existing rule |
| R-03 | Optimistic concurrency | `revision` on the application doubles as the stale-check value for staff, students and D | Separate JPA `@Version` and revision | One number the caller sees, sends back and that the claim checks |
| R-04 | Overlap across intakes | Handler check under the per-student key; database exclusion constraint only if the lead adds `btree_gist` for D too | Exclusion constraint alone | The constraint needs a shared extension changeset; the lock is needed anyway for assignment overlap |
| R-05 | Queue storage | Derived on read from current rows (one ordered query); history rows in `queue_calculation` at initial ranking and recalculations | A materialized queue table updated on every change | Derivation cannot drift from the rows; reproduction uses the stored inputs |
| R-06 | Reference number | `APP-{yyyy}-{000000}` from a database sequence | Random codes | Ascending reference is the last tie-breaker, so it must follow issue order |
| R-07 | Appeal deadline | Compute `appeal_open_until` at rejection: 00:00 `Asia/Ho_Chi_Minh` of (rejection date + 8 days), stored on the review | Compute on every request; 168-hour timer | The BSP rule is calendar days; storing it makes the boundary testable and visible |
| R-08 | Time | `BusinessCalendar` and the injected `Clock` from `platform.time`; tests use a fixed clock | `Instant.now()` | Existing pattern; boundary tests need a controllable clock |
| R-09 | Transactions | `TransactionTemplate` per command (existing handlers); the claim runs only inside an existing transaction | `@Transactional` on handlers | Matches `ManageBuildingHandler`; the claim must never commit on its own (contract r1 §3) |
| R-10 | Eligibility | Read through A's contract (C-01) inside the command's transaction | Read `student` rows directly | ArchUnit forbids it; A owns the data |
| R-11 | Audit | `platform.audit.AuditRecorder` with one entry per committed write; refusals recorded where audit policy requires | A module audit table | Existing shared audit (constitution §III) |
| R-12 | Evidence references | `jsonb` placeholder on the review until A fixes the file-version shape | Foreign keys into A's tables | Cross-module foreign keys into a table that does not exist yet would block the migration |
