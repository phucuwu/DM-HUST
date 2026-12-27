# DM-HUST performance benchmarks

Run these commands at the repository root with JDK 21+, Node 22+, Python 3, Git, Docker and Chrome installed. Use the same JDK, CPU allocation, Docker resources and browser for both sides of a comparison.

```sh
npm ci --prefix frontend
npm ci --prefix tools/benchmarks
node tools/benchmarks/run.mjs --quick
node tools/benchmarks/run.mjs
```

Each run writes a timestamped Markdown summary and JSON measurements under `target/benchmarks/`. A failed warmup, unexpected response, incorrect row count, missing dependency or build failure exits nonzero. Check the errors before using a report. The suite leaves the usual CI gates and application settings alone.

The browser runner uses Playwright's Chromium if installed and otherwise tries Chrome. Set `BENCH_BROWSER=msedge` to use Edge or `BENCH_BROWSER=chrome` to force Chrome. To install the matching Chromium build on a host without Chrome, run `npx playwright-core install chromium` in this directory.

## Choose a workload

| Option | Default | What runs |
| --- | --- | --- |
| `--suite all` | yes | Build, API, browser and batch jobs in sequence |
| `--suite build` | | Strict trace validation, frontend production build, asset sizes, Maven test compilation and classpath generation. No Docker or Chrome needed |
| `--suite api` | | Maven, disposable backend, HTTP workloads and batch jobs. No frontend or browser install needed |
| `--suite browser` | | Production frontend, disposable backend and browser journeys |
| `--quick` | off | Two callers, two rounds, 200 approved students and one sample per browser journey. Use this to check setup |
| `--users` | 20 | 1 to 100 concurrent callers, each with separate accounts and sessions |
| `--rounds` | 5 | 1 to 19 operations per caller per workload. The evidence limit is 20 versions including warmup |
| `--students` | 20000 | 200 to 100000 approved students. Rooms, meters, assignments and invoices each use up to 1000 rows |
| `--samples` | 5 | 1 to 100 fresh contexts per browser journey |
| `--baseline` | none | Compare with a prior JSON file. Settings, scenario names and schema must match and both runs must have succeeded |

Explicit counts override `--quick`. To measure contention, run the same suite with one caller and then 20. To compare revisions, keep the counts fixed and use the first run's path on the second run.

```sh
node tools/benchmarks/run.mjs --suite api --users 1 --rounds 10
node tools/benchmarks/run.mjs --suite api --users 20 --rounds 10
node tools/benchmarks/run.mjs --suite api --users 20 --rounds 10 --baseline path/to/previous.json
node --test tools/benchmarks/benchmark.test.mjs
```

Positive changes in the comparison mean more time or bytes. A zero baseline has no percentage. The report shows raw changes without setting a regression threshold. Repeat runs on a quiet machine before drawing conclusions. Maven and TypeScript timings depend on the state of local caches.

## What the suite measures

The launcher uses the backend test classpath, Spring's test profile and the production Liquibase changelog. Testcontainers starts a new PostgreSQL 17 instance with `pg_stat_statements`. Spring listens on a random loopback port. The launcher ignores the local environment file and strips inherited database and Spring overrides. It generates temporary credentials and accepts no target URL. The server and container stop when the runner closes its pipe.

The SQL fixture uses synthetic accounts, a published intake, approved student records, assigned rooms, notices, meters, and posted invoices with rent calculations. The benchmark enables the meter, reference and adjustment read APIs. Occupancy uses the repository's synthetic adapter and demo schema with additional rooms. Results reflect this data distribution. Startup time includes migrations and excludes container startup and seeding.

| Area | Workloads |
| --- | --- |
| Platform and identity | Database readiness, login with real password hashing, current account, refresh rotation, staff directory, logout and login |
| Students | Pending submissions and review queue, filtered and deep-page searches, staff and self reads, correction, home, multipart upload and byte-checked download of a synthetic 256 KiB payload |
| Housing and occupancy | Building, room type and room directories, building creation, dashboard, rent history and capacity history |
| Applications and accommodation | Open intakes, submit and withdraw, applicant and reviewer lists, assignment list and detail, cancellation request and withdrawal |
| Finance and notifications | Meters and meter creation, invoice explanations, inbox, preference changes, debt report, fingerprint-checked CSV export and finance audit history |
| Mixed traffic | Round-robin reads of account, student search, inbox, rooms and meters |
| Batch processing | Run reminder creation for the seeded due date, repeat it to check deduplication, then purge notices in batches of 300 using a future cutoff. Each handler runs once per case and verifies the affected row count |
| Browser | Cold login form, first byte, first contentful paint, largest paint observed before sign-in, staff and student home, search and detail, profile, housing directories, room detail, dashboard, history and long tasks |

### Reading the results

- Each HTTP workload warms up once per caller. Timed callers then run independently with one operation in flight each. Latency includes loopback HTTP, body consumption and response checks. Paired operations include both requests. Warmup writes remain in the disposable database.
- Percentiles use nearest rank. Throughput divides successful operations by elapsed wall time for the whole group. Failed calls count as errors and never enter the latency sample. A failed warmup prevents timing that scenario.
- JSON includes response bytes, elapsed time, JVM process CPU time, GC time, heap used at the end of a workload, PostgreSQL execution time, statement counts, shared block hits and reads, temporary writes and WAL bytes. Database counters cover the whole isolated instance during that workload. SQL averages divide by attempted operations. Parallel SQL execution times can sum to more than wall time.
- Chromium runs at 1440 by 900 with the production Vite output and a same-origin API proxy. Click timings end when the expected content is present at an animation frame. Long-task totals cover the whole journey. Asset sizes sum files by type, excluding the mock worker. Gzip and Brotli sizes estimate compression. They do not measure network traffic.
- The browser staff fixture has both Housing Manager and Accommodation Staff roles. The UI shows profile review to managers while the API grants it to Accommodation Staff. The API workloads use separate single-role accounts. The two-role journey leaves that access mismatch untested.
- Browser samples and one-shot jobs provide local diagnostics. At five samples, p95 is the maximum. This workload does not measure a production network, external Google or email services, every endpoint, full CI duration, saturation capacity or long-term memory growth.

The six reference latencies come from the [identity plan](../../specs/002-identity-session/plan.md) and [student plan](../../specs/003-student-accounts/plan.md). The HTTP runner uses independent sessions, repeated writes and real sockets. For the original MockMvc assertions run the following in `backend/` with Docker available.

```sh
./mvnw test-compile failsafe:integration-test failsafe:verify "-Ddms.it.excludedGroups=" "-Dit.test=SignInPerformanceIT,StudentPerformanceIT"
```

Use `./mvnw.cmd` on Windows. Benchmark measurements are developer tooling and provide no acceptance-criterion evidence.
