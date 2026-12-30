# S2-F15 posted-balance benchmark at 15,000 invoices: procedure and results (2026-12-29)

Tasks: T141 and T142 (`tasks.md`), AC-S2-F15-008-05, `F15-remaining-tasks.md` section 1.4 item 1. A did this for C under the delegation in record 27. Base: `main` at `f9bf06ca` (measured there), later rebased onto `cb3991f0`, which adds documentation commits only and no `backend/src` change. Branch: `test/s2-f15-benchmark-consumers`.

**Update 2026-12-30: the reference run is in [section 10](#10-reference-run-on-as-machine-2026-12-30). On the agreed environment the p95 is 228–311 ms against the 3-second budget. Sections 5–9 below are the earlier runs on a shared machine.** Original text follows. **The three-second budget is not claimed.** The task needs a reference environment agreed by the lead and A (Q08: "5 warm-ups / 20 samples / p95 = sample 19 ≤ 3 s on the chosen 4 vCPU / 8 GiB runner"). No such environment was used here: the database ran in a 2 vCPU / 3.8 GiB Docker Desktop VM shared with other agents' builds. **All timings below were measured on an overloaded shared machine (up to five parallel Maven/Testcontainers verifies and a nearly full disk), so they are not representative.** They are measurements under the stated conditions, not acceptance evidence. T141 and T142 stay open, and AC-S2-F15-008-05 stays `blocked`.

## 1. What is measured

C's `PostedBalanceQuery` v1 (`PostedBalanceQueryAdapter` → `PostedBalanceReadRepositoryAdapter` → `PostedBalanceSql`), exactly as on `main`. The benchmark also drives A's real consumer, `ReadDebtReportHandler`, over the same producer. Nothing in production code was changed and no index was added (G6).

## 2. How to run it

The benchmark is `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/PostedBalanceQueryPerformanceIT.java`, with the dataset in `PostedBalanceBenchmarkDataset.java` in the same package. The class carries `@Tag("performance")`. The default `verify` (and CI, `-Dit.test='*IT,!ContainerImageIT'`) excludes that tag through `dms.it.excludedGroups=performance` in `pom.xml`. This is the mechanism `StudentPerformanceIT` and `SignInPerformanceIT` already use, so CI time does not grow. Run it on demand from `backend/` with Docker running:

```sh
./mvnw test-compile failsafe:integration-test failsafe:verify -Ddms.it.excludedGroups= -Dit.test=PostedBalanceQueryPerformanceIT
```

It takes about 3–6 minutes: the fixture load is 1–3 minutes, then 8 cases × 25 calls and 4 EXPLAINs. It prints the report and writes `backend/target/benchmark/posted-balance-15k-results.md`, which holds the environment, the timing table and the full plans.

For the agreed reference run: use a quiet host (no other Testcontainers or Maven builds), record `docker info` (CPUs, memory) next to the report, run it three times and keep all three reports. Q08's budget is then checked against the p95 column of "Report read, ALL, current reference", plus any other case the lead names.

## 3. Dataset (deterministic, seed 20261229)

| Item | Value |
| --- | --- |
| Students | 3,000 (`user_account` + `student`), 375 rooms × 8 beds, one room type |
| Billing months | 2026-07 … 2026-11; issued at 08:00 Vietnam time on the 1st of the next month; due on the 15th |
| Invoices | 15,000 issued (one per student-month), each with 3 charge lines (RENT, ELECTRICITY, WATER) = 45,000 lines; lines sum exactly to the original total |
| Issuance | 60 publications of 250 invoices (the 250-case batch bound), each with ORIGINAL postings at the invoice's `issued_ledger_revision` |
| Adjustments | 1,500 (10% of each month), half credit and half debit, 5,000–50,000 VND. Each month has one retained `CORRECTION` evidence and one `finance_source_correction` origin linked to many invoices, once each. Rows are written by C's real `AdjustmentWriteRepositoryAdapter`, which checks the ledger match |
| Receipts (synthetic posted facts, not F16) | {LATE=1103, UNPAID=3765, FULL=6622, OVERPAID=731, REVERSED=446, PARTIAL=2333} invoices by plan: FULL = paid in full, PARTIAL = 30–80%, OVERPAID = credit of 10,000–100,000, REVERSED = paid then reversed, LATE = paid in the next month (after the historical cut), UNPAID |
| Ledger postings | {ORIGINAL=15000, ADJUSTMENT=1500, RECEIPT=11019, REVERSAL=446} across 94 publications, all through C's real `PublicationWriteRepositoryAdapter` |
| Historical reference | BalanceReference[asOf=2026-11-21T00:00:00Z, ledgerRevision=75, contractVersion=v1]: captured after month 4. Month-5 postings include late receipts against older service months |
| Current reference | BalanceReference[asOf=2026-12-28T00:00:00Z, ledgerRevision=94, contractVersion=v1] |
| Table sizes (run 3, exact counts) | invoice 15000 rows, 3912 kB; line 45000 rows, 13 MB; ledger 27965 rows, 9320 kB; adjustment 1500 rows, 464 kB; month result 15000 rows, 2952 kB |
| Database | fresh database migrated by the production master (`db.changelog-master.xml`), then `ANALYZE` and `CHECKPOINT` |

Invoice, result and line rows are SQL fixtures in C's schema (the same pattern as `PostedBalanceQueryIT`, `DebtReportPostedBalanceIT`). They satisfy every check constraint and FK; the immutable triggers are active.

## 4. Correctness checks (asserted on every run)

All three runs passed every assertion below.

1. **Exact detail reconciliation.** The report read at the current reference returns 15,000 rows, all complete. For every row, the student, month, due date, reference, original, net adjustments, charges, net receipts, outstanding and credit equal an independent in-memory oracle built from the posted effects.
2. **Exact totals.** Each total equals the sum of the oracle rows, and the page totals equal the row sums.
3. **Historical reference.** The read at revision 75 returns exactly the 12,000 invoices of months 1–4 with the oracle amounts at that cut. Invoices paid late (after the cut) still show their earlier outstanding amount.
4. **One financial cut.** Every row carries the same `BalanceReference` as the page. Two pages of 100 carry totals identical to the full read, and page 2 starts at row 101 of the full read.
5. **No per-invoice producer calls.** The report read is **one** SQL statement for 15,000 rows, recorded through a JDBC proxy. A's `ReadDebtReportHandler` (ALL) makes exactly `captureReadReference` × 1 and `readReportAt` × 1, which is 2 SQL statements. It returns 15,000 lines with no flags, and its outstanding/credit totals equal C's totals.
6. **No producer locks.** The executed SQL contains no `FOR UPDATE/SHARE`, advisory lock or `LOCK TABLE`. In a read-only transaction after the read, `pg_locks` for the backend holds only relation `AccessShareLock` and its own `virtualxid`, and `txid_current_if_assigned()` is NULL, so nothing was written.
7. **No blocking behind a publisher.** Another transaction publishes a RECEIPT, holding the fence row `FOR UPDATE`, and stays open. Meanwhile `captureReadReference` plus the 15,000-row read complete, return the same reference and totals, and do not see the uncommitted receipt. The test fails if the publisher's transaction has already ended when the read returns, or if the publisher was released by its own 2-minute wait expiring rather than by the reader. So a reader that waited for the fence lock cannot pass. This check was added after the three timed runs (review of PR #254) and passed in a separate rerun. The read took 1345.6 ms (not blocked, receipt invisible) in run 1, which is JIT time, not a wait.

## 5. Results

Conditions common to all runs:

| Item | Value |
| --- | --- |
| Commit | `f9bf06ca3eb8443dc3ba461153c197871fd304c6` (= `origin/main` at the start; the benchmark files are new test sources only) |
| PostgreSQL | PostgreSQL 17.12 (Debian 17.12-1.pgdg13+1) on x86_64-pc-linux-gnu, compiled by gcc (Debian 14.2.0-19) 14.2.0, 64-bit (Testcontainers `postgres:17`, image default config + `fsync=off`, `max_connections=300` as `SharedPostgres` sets) |
| Settings | shared_buffers 128MB, work_mem 4MB, effective_cache_size 4GB, jit on, max_parallel_workers_per_gather 2, random_page_cost 4 |
| Database VM | Docker Desktop 29.9.3 (WSL2): 2 CPUs, MemTotal:        4011768 kB |
| Host | Intel Core i7-1355U (10 cores / 12 threads), 15.7 GiB RAM, Windows 11 10.0 amd64 |
| JVM | OpenJDK 64-Bit Server VM 25.0.3; HikariCP pool of 4, in the same JVM as the test |
| Protocol | per case: 5 warm-ups, then 20 timed calls (wall clock around the Java call, including JDBC transfer and row mapping); p50 = sample 10, p95 = sample 19 of 20 sorted. "Cold" = the first statement on a freshly started pool and backend after the load: no backend plan/catalog cache, but **shared buffers were warm** from the fixture load. A true cold-cache run needs a database restart and an OS cache drop, which a shared Testcontainers instance cannot do |
| Source revision | runs 1 and 2 printed table sizes from `pg_stat_user_tables.n_live_tup` (an estimate); run 3 uses exact `count(*)`. That is the only difference in the test source between runs, and the committed source is run 3's |
| Load | other agents' Maven/Testcontainers builds ran on the same machine and Docker VM during runs 2 and 3 (2–3 extra `postgres:17` containers seen), and the host disk was full (0–2 GB free) during run 3. Run 1 had the least contention |

| Run | Started (UTC) | Fixture load (ms) | Commit |
| --- | --- | ---: | --- |
| 1 | 2026-12-29T04:20:14.952231900Z | 58399 | f9bf06ca |
| 2 | 2026-12-29T04:25:54.181483300Z | 135716 | f9bf06ca |
| 3 | 2026-12-29T04:40:59.455480700Z | 156804 | f9bf06ca |

### Run 1 (least loaded)

| Case | Rows | Cold (first call) | min | p50 | p95 | max |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Report read, ALL, current reference | 15000 | 1413.1 | 374.5 | 500.3 | 1290.9 | 1625.7 |
| Report read, ALL, jit=off | 15000 | - | 253.2 | 293.2 | 351.9 | 376.1 |
| Report read, OUTSTANDING | 6760 | - | 271.3 | 328.0 | 450.7 | 1880.8 |
| Report read, one billing month | 3000 | - | 65.0 | 76.1 | 142.6 | 154.6 |
| Report read, ALL, historical reference | 12000 | - | 251.6 | 265.0 | 353.3 | 402.0 |
| Ordinary page, limit 100, whole-filter totals | 100 | - | 189.6 | 261.8 | 542.2 | 1867.7 |
| Reminder dueOn page, limit 100 | 100 | - | 29.9 | 32.5 | 86.2 | 88.6 |
| A debt report, ALL (capture + read + Java mapping) | 15000 | - | 354.6 | 457.5 | 701.2 | 733.4 |

### Run 2 (concurrent builds)

| Case | Rows | Cold (first call) | min | p50 | p95 | max |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Report read, ALL, current reference | 15000 | 14000.6 | 685.8 | 1478.8 | 6547.2 | 7904.4 |
| Report read, ALL, jit=off | 15000 | - | 596.4 | 928.2 | 1531.5 | 1688.3 |
| Report read, OUTSTANDING | 6760 | - | 279.2 | 728.4 | 919.8 | 1161.0 |
| Report read, one billing month | 3000 | - | 152.9 | 214.6 | 334.9 | 364.3 |
| Report read, ALL, historical reference | 12000 | - | 322.7 | 650.8 | 1689.4 | 1997.8 |
| Ordinary page, limit 100, whole-filter totals | 100 | - | 648.4 | 945.3 | 1486.2 | 2067.3 |
| Reminder dueOn page, limit 100 | 100 | - | 45.4 | 56.7 | 216.4 | 244.5 |
| A debt report, ALL (capture + read + Java mapping) | 15000 | - | 551.7 | 811.4 | 1126.2 | 1667.3 |

### Run 3 (concurrent builds, disk full)

| Case | Rows | Cold (first call) | min | p50 | p95 | max |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Report read, ALL, current reference | 15000 | 7524.0 | 873.3 | 1297.0 | 3865.8 | 5141.9 |
| Report read, ALL, jit=off | 15000 | - | 450.6 | 621.3 | 2071.1 | 2470.4 |
| Report read, OUTSTANDING | 6760 | - | 445.8 | 676.9 | 994.9 | 1040.3 |
| Report read, one billing month | 3000 | - | 106.2 | 175.6 | 250.6 | 286.7 |
| Report read, ALL, historical reference | 12000 | - | 679.2 | 2117.7 | 8399.1 | 8824.3 |
| Ordinary page, limit 100, whole-filter totals | 100 | - | 565.0 | 917.5 | 1279.3 | 2053.7 |
| Reminder dueOn page, limit 100 | 100 | - | 109.3 | 152.7 | 568.9 | 575.0 |
| A debt report, ALL (capture + read + Java mapping) | 15000 | - | 1102.9 | 1979.6 | 8685.1 | 23644.4 |

Times are milliseconds. "Rows" is the number of rows returned. The ordinary page (limit 100) computes whole-filter totals by contract, so it costs about as much as the full report read.

## 6. Plans and bottlenecks

The plans come from `EXPLAIN (ANALYZE, BUFFERS, SETTINGS)` of the **exact SQL and parameters the producer executed**, captured through the JDBC proxy. Run 1's complete report, including all four full plans, is committed next to this file as `benchmark-15k-run1-raw-20261229.md`. Runs 2 and 3 were checked for the same plan shapes; their raw reports stayed in the local `target/`.

JIT summary lines (`Timing` and `Execution Time`) for the four EXPLAINs (report current; same with jit=off; report historical; ordinary page 100):

| Run | Lines |
| --- | --- |
| 1 | Timing: Generation 18.513 ms (Deform 7.093 ms), Inlining 98.546 ms, Optimization 676.311 ms, Emission 349.257 ms, Total 1142.627 ms<br>Execution Time: 1345.440 ms<br>Execution Time: 386.278 ms<br>Timing: Generation 6.871 ms (Deform 2.912 ms), Inlining 46.242 ms, Optimization 1315.958 ms, Emission 811.756 ms, Total 2180.827 ms<br>Execution Time: 2402.025 ms<br>Timing: Generation 9.606 ms (Deform 4.192 ms), Inlining 51.018 ms, Optimization 1651.475 ms, Emission 828.214 ms, Total 2540.312 ms<br>Execution Time: 2884.079 ms |
| 2 | Timing: Generation 14.755 ms (Deform 7.384 ms), Inlining 220.257 ms, Optimization 831.707 ms, Emission 688.237 ms, Total 1754.956 ms<br>Execution Time: 2086.442 ms<br>Execution Time: 259.869 ms<br>Timing: Generation 5.556 ms (Deform 2.469 ms), Inlining 34.702 ms, Optimization 1176.251 ms, Emission 685.239 ms, Total 1901.748 ms<br>Execution Time: 2178.966 ms<br>Timing: Generation 7.195 ms (Deform 3.096 ms), Inlining 31.736 ms, Optimization 1055.599 ms, Emission 500.473 ms, Total 1595.003 ms<br>Execution Time: 1935.337 ms |
| 3 | Timing: Generation 12.716 ms (Deform 3.944 ms), Inlining 319.868 ms, Optimization 4803.961 ms, Emission 1242.825 ms, Total 6379.370 ms<br>Execution Time: 7335.912 ms<br>Execution Time: 903.553 ms<br>Timing: Generation 21.993 ms (Deform 14.734 ms), Inlining 202.813 ms, Optimization 2093.913 ms, Emission 1240.848 ms, Total 3559.567 ms<br>Execution Time: 4127.104 ms<br>Timing: Generation 12.067 ms (Deform 4.654 ms), Inlining 67.609 ms, Optimization 1897.082 ms, Emission 1233.301 ms, Total 3210.059 ms<br>Execution Time: 3577.484 ms |

Top of the default plan (run 1):

```text
```text
Sort  (cost=691705.90..691734.02 rows=11248 width=705) (actual time=1323.241..1323.881 rows=15000 loops=1)
  Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
  Sort Method: quicksort  Memory: 4056kB
  Buffers: shared hit=68408, temp read=606 written=607
  CTE head
    ->  Seq Scan on finance_publication_fence  (cost=0.00..1.01 rows=1 width=8) (actual time=1074.253..1074.256 rows=1 loops=1)
          Filter: (id = 1)
          Buffers: shared hit=1
```

Full plan with `jit = off` (run 1):

```text
Sort  (cost=691705.90..691734.02 rows=11248 width=705) (actual time=382.788..383.753 rows=15000 loops=1)
  Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
  Sort Method: quicksort  Memory: 4056kB
  Buffers: shared hit=68408, temp read=606 written=607
  CTE head
    ->  Seq Scan on finance_publication_fence  (cost=0.00..1.01 rows=1 width=8) (actual time=0.024..0.027 rows=1 loops=1)
          Filter: (id = 1)
          Buffers: shared hit=1
  CTE integrity
    ->  Result  (cost=0.73..0.74 rows=1 width=1) (actual time=1.926..1.929 rows=1 loops=1)
          Buffers: shared hit=246
          InitPlan 2
            ->  Nested Loop  (cost=0.29..2233.16 rows=4999 width=0) (actual time=1.922..1.924 rows=0 loops=1)
                  Buffers: shared hit=246
                  ->  Nested Loop  (cost=0.00..620.97 rows=4999 width=16) (actual time=1.920..1.922 rows=0 loops=1)
                        Join Filter: (i.issued_ledger_revision > h_1.committed_revision)
                        Rows Removed by Join Filter: 15000
                        Buffers: shared hit=246
                        ->  CTE Scan on head h_1  (cost=0.00..0.02 rows=1 width=8) (actual time=0.001..0.006 rows=1 loops=1)
                        ->  Seq Scan on finance_invoice i  (cost=0.00..433.48 rows=14998 width=24) (actual time=0.025..1.134 rows=15000 loops=1)
                              Filter: (issued_at <= '2026-12-28 00:00:00+00'::timestamp with time zone)
                              Buffers: shared hit=246
                  ->  Index Only Scan using pk_finance_month_result on finance_month_result m  (cost=0.29..0.32 rows=1 width=16) (never executed)
                        Index Cond: (id = i.month_result_id)
                        Heap Fetches: 0
  CTE base
    ->  Merge Join  (cost=0.57..252335.17 rows=11248 width=71) (actual time=6.435..38.453 rows=15000 loops=1)
          Merge Cond: (m_1.id = i_1.month_result_id)
          Buffers: shared hit=30447
          ->  Index Scan using pk_finance_month_result on finance_month_result m_1  (cost=0.29..1268.86 rows=14974 width=36) (actual time=0.016..9.572 rows=15000 loops=1)
                Buffers: shared hit=14985
          ->  Index Scan using uq_finance_invoice_result on finance_invoice i_1  (cost=0.29..250888.46 rows=11248 width=67) (actual time=6.409..22.912 rows=15000 loops=1)
                Filter: ((issued_ledger_revision <= '94'::bigint) AND ((ANY ((id = (hashed SubPlan 5).col1) AND (issued_ledger_revision = (hashed SubPlan 5).col2))) OR ((NOT (ANY ((id = (hashed SubPlan 7).col1) AND (issued_ledger_revision = (hashed SubPlan 7).col2)))) AND (issued_at <= '2026-12-28 00:00:00+00'::timestamp with time zone))))
                Buffers: shared hit=15462
                SubPlan 5
                  ->  Seq Scan on finance_ledger_event e  (cost=0.00..879.46 rows=14999 width=24) (actual time=0.017..2.958 rows=15000 loops=1)
                        Filter: ((posted_at <= '2026-12-28 00:00:00+00'::timestamp with time zone) AND ((kind)::text = 'ORIGINAL'::text))
                        Rows Removed by Filter: 12965
                        Buffers: shared hit=460
                SubPlan 7
                  ->  Seq Scan on finance_ledger_event e_1  (cost=0.00..809.55 rows=14999 width=24) (never executed)
                        Filter: ((kind)::text = 'ORIGINAL'::text)
  CTE filtered
    ->  Subquery Scan on sums  (cost=7562.51..431194.23 rows=11248 width=429) (actual time=139.711..296.344 rows=15000 loops=1)
          Buffers: shared hit=68161
          ->  GroupAggregate  (cost=7562.51..430153.79 rows=11248 width=338) (actual time=139.704..275.871 rows=15000 loops=1)
                Group Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                Buffers: shared hit=68161
                ->  Incremental Sort  (cost=7562.51..8815.13 rows=27964 width=288) (actual time=139.649..184.155 rows=27965 loops=1)
                      Sort Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                      Presorted Key: b.id
                      Full-sort Groups: 860  Sort Method: quicksort  Average Memory: 31kB  Peak Memory: 31kB
                      Buffers: shared hit=32130
                      ->  Merge Left Join  (cost=7562.45..8056.91 rows=27964 width=288) (actual time=139.605..166.386 rows=27965 loops=1)
                            Merge Cond: (b.id = e_2.invoice_id)
                            Buffers: shared hit=32130
                            ->  Sort  (cost=4617.67..4655.17 rows=14999 width=210) (actual time=117.029..120.936 rows=15000 loops=1)
                                  Sort Key: b.id
                                  Sort Method: quicksort  Memory: 2025kB
                                  Buffers: shared hit=31670
                                  ->  Hash Left Join  (cost=3322.80..3577.30 rows=14999 width=210) (actual time=103.001..112.004 rows=15000 loops=1)
                                        Hash Cond: (b.id = l.invoice_id)
                                        Buffers: shared hit=31670
                                        ->  CTE Scan on base b  (cost=0.00..224.96 rows=11248 width=170) (actual time=6.440..7.754 rows=15000 loops=1)
                                              Buffers: shared hit=466
                                        ->  Hash  (cost=3135.31..3135.31 rows=14999 width=56) (actual time=95.840..95.846 rows=15000 loops=1)
                                              Buckets: 16384  Batches: 1  Memory Usage: 1051kB
                                              Buffers: shared hit=31204
                                              ->  Subquery Scan on l  (cost=2797.83..3135.31 rows=14999 width=56) (actual time=81.234..92.867 rows=15000 loops=1)
                                                    Buffers: shared hit=31204
                                                    ->  HashAggregate  (cost=2797.83..2985.32 rows=14999 width=56) (actual time=81.231..91.102 rows=15000 loops=1)
                                                          Group Key: l_1.invoice_id
                                                          Batches: 1  Memory Usage: 6673kB
                                                          Buffers: shared hit=31204
                                                          ->  Hash Join  (cost=365.56..2544.75 rows=33745 width=22) (actual time=42.560..64.815 rows=45000 loops=1)
                                                                Hash Cond: (l_1.invoice_id = b_1.id)
                                                                Buffers: shared hit=31204
                                                                ->  Seq Scan on finance_invoice_line l_1  (cost=0.00..1672.99 rows=44999 width=22) (actual time=0.026..3.839 rows=45000 loops=1)
                                                                      Buffers: shared hit=1223
                                                                ->  Hash  (cost=224.96..224.96 rows=11248 width=16) (actual time=42.493..42.495 rows=15000 loops=1)
                                                                      Buckets: 16384  Batches: 1  Memory Usage: 832kB
                                                                      Buffers: shared hit=29981
                                                                      ->  CTE Scan on base b_1  (cost=0.00..224.96 rows=11248 width=16) (actual time=0.002..38.797 rows=15000 loops=1)
                                                                            Buffers: shared hit=29981
                            ->  Sort  (cost=2944.78..3014.69 rows=27964 width=94) (actual time=22.561..30.345 rows=27965 loops=1)
                                  Sort Key: e_2.invoice_id
                                  Sort Method: quicksort  Memory: 3790kB
                                  Buffers: shared hit=460
                                  ->  Seq Scan on finance_ledger_event e_2  (cost=0.00..879.46 rows=27964 width=94) (actual time=0.033..5.036 rows=27965 loops=1)
                                        Filter: ((ledger_revision <= '94'::bigint) AND (posted_at <= '2026-12-28 00:00:00+00'::timestamp with time zone))
                                        Buffers: shared hit=460
                SubPlan 11
                  ->  Aggregate  (cost=16.63..16.64 rows=1 width=8) (actual time=0.003..0.003 rows=1 loops=15000)
                        Buffers: shared hit=36000
                        ->  Nested Loop Anti Join  (cost=0.56..16.63 rows=1 width=0) (actual time=0.002..0.002 rows=0 loops=15000)
                              Buffers: shared hit=36000
                              ->  Index Scan using uq_finance_adjustment_invoice_correction on finance_adjustment a_1  (cost=0.28..8.30 rows=1 width=54) (actual time=0.002..0.002 rows=0 loops=15000)
                                    Index Cond: (invoice_id = b.id)
                                    Filter: ((ledger_revision <= '94'::bigint) AND (posted_at <= '2026-12-28 00:00:00+00'::timestamp with time zone))
                                    Buffers: shared hit=31500
                              ->  Index Scan using ix_finance_ledger_invoice_cut on finance_ledger_event ae  (cost=0.29..8.32 rows=1 width=54) (actual time=0.004..0.004 rows=1 loops=1500)
                                    Index Cond: ((invoice_id = b.id) AND (ledger_revision = a_1.ledger_revision) AND (posted_at = a_1.posted_at))
                                    Filter: (((kind)::text = 'ADJUSTMENT'::text) AND (source_id = a_1.id) AND (signed_amount = a_1.amount) AND (actor_id = a_1.actor))
                                    Buffers: shared hit=4500
                SubPlan 10
                  ->  Seq Scan on finance_adjustment a  (cost=0.00..46.00 rows=1500 width=70) (actual time=0.021..0.146 rows=1500 loops=1)
                        Buffers: shared hit=31
  ->  Nested Loop Left Join  (cost=3738.76..3879.40 rows=11248 width=705) (actual time=359.066..369.910 rows=15000 loops=1)
        Buffers: shared hit=68408, temp read=606 written=607
        ->  Nested Loop  (cost=562.46..562.50 rows=1 width=275) (actual time=337.248..337.256 rows=1 loops=1)
              Buffers: shared hit=68408
              ->  CTE Scan on head h  (cost=0.00..0.02 rows=1 width=8) (actual time=0.026..0.030 rows=1 loops=1)
                    Buffers: shared hit=1
              ->  Aggregate  (cost=562.46..562.47 rows=1 width=267) (actual time=337.219..337.222 rows=1 loops=1)
                    Buffers: shared hit=68407
                    InitPlan 13
                      ->  CTE Scan on integrity  (cost=0.00..0.02 rows=1 width=1) (actual time=1.930..1.932 rows=1 loops=1)
                            Buffers: shared hit=246
                    InitPlan 14
                      ->  CTE Scan on integrity integrity_1  (cost=0.00..0.02 rows=1 width=1) (actual time=0.001..0.002 rows=1 loops=1)
                    ->  CTE Scan on filtered  (cost=0.00..224.96 rows=11248 width=187) (actual time=139.713..323.753 rows=15000 loops=1)
                          Buffers: shared hit=68161
        ->  Limit  (cost=3176.30..3204.42 rows=11248 width=429) (actual time=21.807..28.035 rows=15000 loops=1)
              Buffers: temp read=606 written=607
              ->  Sort  (cost=3176.30..3204.42 rows=11248 width=429) (actual time=21.805..25.243 rows=15000 loops=1)
                    Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
                    Sort Method: external sort  Disk: 2424kB
                    Buffers: temp read=606 written=607
                    ->  CTE Scan on filtered filtered_1  (cost=0.00..224.96 rows=11248 width=429) (actual time=0.001..0.912 rows=15000 loops=1)
Settings: jit = 'off'
Planning:
  Buffers: shared hit=42
Planning Time: 2.806 ms
Execution Time: 386.278 ms
```

Findings:

- **B-1, JIT compilation dominates and drives the variance (main finding).** The planner's estimate for this one statement is about 691,700. That is above PostgreSQL's default `jit_above_cost` (100,000) and `jit_inline_above_cost`/`jit_optimize_above_cost` (500,000), so every execution JIT-compiles about 125 functions with inlining and optimization. That took 1.1–6.4 s per execution in these runs, against an executor time of about 0.25–0.9 s (the "jit=off" rows and plan). JIT is not cached between executions. The estimate is inflated by per-row SubPlan costs, mainly the correlated `adjustment_unposted` count and the hashed `ORIGINAL` existence checks, while the actual rows are cheap (`loops=15000` at about 0.001–0.003 ms each). With `jit=off` the run-1 p95 is about 352 ms, against about 1,291 ms with the default. Possible remedies (all are production or configuration changes needing review; none is made here): `SET LOCAL jit = off` in the producer's read transaction; a role or database setting for the Finance read path; or a query shape whose cost estimate stays under the JIT thresholds. Each one must keep the one-statement, one-cut semantics.
- **B-2, small sort spill.** The final page sort (`ORDER BY billing_month, student_account_id, id LIMIT 15001`) spills 2.4 MB to disk (`external sort`) under the default `work_mem = 4MB`. The historical read spills 3.7 MB in an earlier merge. It costs only a few ms here, but it grows with row width and count. Raising `work_mem` for this read, or narrowing the page projection, would remove it.
- **B-3, executor cost without JIT.** The heaviest parts: the `lines` CTE (a hash join over 45,000 lines into the 15,000-row base, about 50–100 ms), and the `GroupAggregate` over 7 grouping keys behind an incremental sort of 27,965 ledger rows (about 90–140 ms). The ledger and line scans are sequential because the whole table is in scope; at this size that is correct, and **no missing index was found**. `ix_finance_ledger_invoice_cut` and `uq_finance_adjustment_invoice_correction` serve the correlated checks. No index changeset is proposed (G6 not needed by this evidence).
- **B-4, the ordinary 100-row page costs the same as the full report**, because the contract requires whole-filter totals on every page. For reminders, `dueOn` is narrow (due-date filter): p50 33–153 ms.
- Cold first call: 1.4 s (run 1) to 14 s (run 2). It is JIT plus a new backend, under load.

## 7. Open PRs that would change these numbers

| PR | Touches | Effect on this benchmark |
| --- | --- | --- |
| #187 hot-path indexes (`finance/019`) and dynamic reading filter | `finance_invoice_line (room_id, kind, service_month, invoice_id)`, `finance_month_result (billing_month, state)`, a partial unissued-result index, `finance_reading` | Not on this query's hot path for the ALL report. The `(billing_month, state)` index could change the plan for month-filtered reads ("one billing month" row) and the cost estimate, and so possibly the JIT decision. Re-measure after merge |
| #207 batched ledger/outcome inserts | `PublicationWriteRepositoryAdapter` | Read results unchanged. The **fixture load** gets faster (the benchmark publishes 27,965 postings through this adapter) |
| #234 paginate `InvoiceSnapshotReadRepositoryAdapter` (`finance/020` indexes on `finance_invoice`) | invoice list HTTP read only; `PostedBalanceSql` left intact | No effect on `PostedBalanceQuery` timings. The new `finance_invoice` indexes could alter the planner's estimates for the `base`/`integrity` CTEs. Re-measure after merge |
| #237 evidence streaming, decoder regexes | evidence upload/metadata, `InvoiceLineBasisDecoder` | No effect: this query reads no evidence and decodes no basis |

The benchmark touches none of these PRs' files.

## 8. What remains for T141/T142

- Lead and A: agree the reference environment and protocol (Q08), then run section 2's command there and record the three reports with the CI or runner identity. Only then can AC-S2-F15-008-05's budget be judged.
- C/lead: decide on B-1 (JIT) before the reference run. If a change is made, it is a production change with its own review, and this benchmark is the before/after harness.
- No `@Tag("AC-…")` is placed on the benchmark and it is not registered as a test link. It never runs in CI, so it cannot feed the `evidence` gate. When the reference run is accepted, the lead can register the planned `TC-S2-F15-008-202` against the accepted runner's XML.

## 9. After JIT-1 (2026-12-30)

Decision JIT-1 = A (lead and A, recorded in record 29) was applied on branch `perf/s2-f15-posted-balance-jit-off`. Every `PostedBalanceSql` statement (`PostedBalanceReadRepositoryAdapter#read`, `InvoiceSnapshotReadRepositoryAdapter#read`, `AdjustmentAtReadRepositoryAdapter#history`) now runs through `JitOffRead`, which issues `SET LOCAL jit = off` on the same connection first. Inside a caller's transaction (`ReadDebtReportHandler`, `ManageReminderHandler`, `ManageAdjustmentHandler`) it joins that transaction and the setting ends with it. Without one, `JitOffRead` opens a read-only transaction around the SET and the statement. The SQL text is unchanged, so the read is still one statement, one snapshot and one cut, with no lock. `PostedBalanceJitOffIT` proves that on PostgreSQL: the setting is `off` during the read and the `EXPLAIN ANALYZE` of that exact statement has no JIT section, while the session itself still JIT-compiles; the setting does not reach the next statement or transaction on the same physical connection, after commit or rollback. The benchmark's JDBC proxy now records only calls that carry SQL. The `SET LOCAL` runs through `getJdbcOperations()`, so "one SQL statement per report page" means one posted-balance statement, plus that `SET`.

One rerun of `PostedBalanceQueryPerformanceIT` (section 2's command; all section 4 assertions passed):

| Item | Value |
| --- | --- |
| Code | `origin/main` `50192d3e` plus the uncommitted JIT-1 change (the report's "Commit" line shows `50192d3e`) |
| Run at (UTC) | 2026-12-30T02:24:36Z; fixture load 42,828 ms |
| PostgreSQL | 17.12, same settings as section 5 (`jit` on at the server; the adapter turns it off per read) |
| Database VM | Docker Desktop 29.9.3: 2 CPUs, MemTotal 4011772 kB |
| Host | same laptop as section 5 (JVM 25.0.3, 12 processors); host disk 96% used (14 GB free) |
| Load | shared machine. The coordinator reported that up to two other agents might run targeted integration tests at the same time. This is **not** the reference environment |

| Case | Rows | Cold (first call) | min | p50 | p95 | max |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Report read, ALL, current reference | 15000 | 489.6 | 282.3 | 323.9 | 443.6 | 781.3 |
| Report read, ALL, jit=off (session pool, now the same path) | 15000 | - | 249.6 | 327.0 | 462.6 | 511.5 |
| Report read, OUTSTANDING | 6760 | - | 179.4 | 216.3 | 283.4 | 463.2 |
| Report read, one billing month | 3000 | - | 60.9 | 86.4 | 126.4 | 138.1 |
| Report read, ALL, historical reference | 12000 | - | 188.5 | 213.4 | 266.2 | 350.5 |
| Ordinary page, limit 100, whole-filter totals | 100 | - | 128.9 | 169.9 | 192.9 | 217.8 |
| Reminder dueOn page, limit 100 | 100 | - | 41.2 | 46.1 | 61.5 | 75.0 |
| A debt report, ALL (capture + read + Java mapping) | 15000 | - | 269.4 | 312.4 | 379.4 | 501.7 |

The read while a publisher held the fence took 483.0 ms (not blocked, receipt invisible), against 1,345.6 ms in run 1. The report read with the adapter's default path is now in line with the `jit=off` session row: p95 444 ms against 1,291 ms in run 1 (and 463 ms for the `jit=off` row here). The cold first call fell from 1.4 s to 0.49 s.

The four `EXPLAIN` sections in the generated report still run the captured SQL outside the adapter on a default session, so the "current", "historical" and "ordinary page" plans still show JIT (125–130 functions, 0.99–1.07 s of JIT, execution time about 1.21 s), against 212 ms with `jit=off`. That is the "before" side; the adapter path no longer pays it.

**The three-second budget is still not claimed.** These numbers come from one run on a shared 2 vCPU / 3.8 GiB Docker VM, not the agreed 4 vCPU / 8 GiB reference environment. The reference run on A's machine (section 8) is a separate step, and T141/T142 and AC-S2-F15-008-05 keep their status.

## 10. Reference run on A's machine (2026-12-30)

Decision Q-11 (record 29, Lead + A): the reference environment is A's machine, and A measures. At A's request, the agent ran section 2's command three times on `main` `3c7ccd4d`, which includes JIT-1 (PR #263). Raw reports: [benchmark-15k-reference-raw-20261230.md](benchmark-15k-reference-raw-20261230.md).

| Item | Value |
| --- | --- |
| Code | `main` `3c7ccd4d`, unchanged (the report's "Commit" line) |
| Runs (UTC) | 2026-12-30 04:55:52, 04:57:18, 04:58:37; each starts with a fresh container and fixture (load 28 s in run 1) |
| Database VM | Docker Desktop 29.9.3 on WSL2 (kernel 6.6.87.2), set to `processors=4`, `memory=8GB` in `.wslconfig` for this run. `docker info`: 4 CPUs, 8,329,084,928 bytes; container `nproc` 4, MemTotal 8,133,872 kB (about 7.76 GiB: WSL keeps the rest of the 8 GB) |
| PostgreSQL | 17.12, settings as section 5; `jit` on at the server and turned off per read by `JitOffRead` |
| Host | laptop, 13th Gen Intel Core i7-1355U, 12 logical CPUs, 15.7 GiB RAM, Windows 11; JVM 25.0.3 (Maven and the test ran on the host, outside the 4-CPU VM) |
| Load | no other agent or Maven/Testcontainers build ran during the three runs |
| Protocol | Q08: 5 warm-ups and 20 timed samples per case; p95 = sample 19 of 20 |

p95 in ms (all section 4 correctness assertions passed in every run):

| Case | Rows | Run 1 | Run 2 | Run 3 |
| --- | ---: | ---: | ---: | ---: |
| **Report read, ALL, current reference** (Q08 case) | 15000 | **310.8** | **228.0** | **231.6** |
| Report read, ALL, jit=off session | 15000 | 243.5 | 231.8 | 221.3 |
| Report read, OUTSTANDING | 6760 | 158.7 | 159.8 | 189.5 |
| Report read, one billing month | 3000 | 62.0 | 63.3 | 62.0 |
| Report read, ALL, historical reference | 12000 | 226.7 | 179.8 | 202.9 |
| Ordinary page, limit 100, whole-filter totals | 100 | 131.8 | 135.2 | 147.7 |
| Reminder dueOn page, limit 100 | 100 | 40.1 | 36.8 | 37.5 |
| A debt report, ALL (capture + read + Java mapping) | 15000 | 360.8 | 275.5 | 265.6 |

Cold first call of the Q08 case: 393.6, 343.9 and 344.0 ms. The largest single sample in any case was 1,617.2 ms (A's debt report, run 1, one sample; its p95 was 360.8 ms). The read under a held publication fence took 260.3, 254.2 and 219.1 ms and was not blocked.

**Result.** In all three runs, the Q08 case's p95 is at most 310.8 ms, about a tenth of the 3-second budget. The budget of AC-S2-F15-008-05 is met in the agreed reference environment.

**What this does not change.**

- AC-S2-F15-008-05 stays `blocked`: its other findings (F15-P00-05, F15-P00-06) are not settled.
- T141 and T142 are not ticked here; that is the task owner's step.
- The benchmark still carries no `@Tag("AC-…")` and no test link, as section 8 says. Registering the planned `TC-S2-F15-008-202` is the lead's step.
- `.wslconfig` was restored to the machine's usual 2 CPUs / 4 GB after the runs.

