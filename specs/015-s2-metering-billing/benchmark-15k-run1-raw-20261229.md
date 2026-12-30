# PostedBalanceQuery 15k benchmark: run 1 raw output

Apart from this note, this is the unedited output of `PostedBalanceQueryPerformanceIT` (run 1, least loaded; measured on an overloaded shared machine, so the timings are not representative). The procedure, conditions and caveats are in `benchmark-15k-procedure-and-results-20261229.md`. Table row counts below are `n_live_tup` estimates; exact counts are 27,965 ledger events, 15,000 invoices, 45,000 lines and 1,500 adjustments. The three-second budget is not evaluated here.

## Environment

- Commit: f9bf06ca3eb8443dc3ba461153c197871fd304c6
- Run at (UTC): 2026-12-29T04:20:14.952231900Z
- PostgreSQL: PostgreSQL 17.12 (Debian 17.12-1.pgdg13+1) on x86_64-pc-linux-gnu, compiled by gcc (Debian 14.2.0-19) 14.2.0, 64-bit
- SHOW shared_buffers: 128MB
- SHOW work_mem: 4MB
- SHOW effective_cache_size: 4GB
- SHOW jit: on
- SHOW max_parallel_workers_per_gather: 2
- SHOW random_page_cost: 4
- SHOW fsync: off
- SHOW max_connections: 300
- Container CPUs (nproc): 2
- Container memory: MemTotal:        4011768 kB
- JVM: OpenJDK 64-Bit Server VM 25.0.3
- JVM processors / max heap: 12 / 4018 MiB
- Host OS: Windows 11 10.0 amd64
- Fixture load (ms, incl. ANALYZE + CHECKPOINT): 58399
- Publications: 94
- Ledger postings by kind: {ORIGINAL=15000, ADJUSTMENT=1500, RECEIPT=11019, REVERSAL=446}
- Receipt plans per invoice: {LATE=1103, UNPAID=3765, FULL=6622, OVERPAID=731, REVERSED=446, PARTIAL=2333}
- Adjustment rows: 1500
- Invoice lines: 45000
- Historical reference: BalanceReference[asOf=2026-11-21T00:00:00Z, ledgerRevision=75, contractVersion=v1]
- Current reference: BalanceReference[asOf=2026-12-28T00:00:00Z, ledgerRevision=94, contractVersion=v1]
- Database: db_b7f706b9f8be4746852ea12ec8e4b00b
- Table finance_adjustment: 1500 rows, 480 kB
- Table finance_invoice: 15000 rows, 3920 kB
- Table finance_invoice_line: 45000 rows, 13 MB
- Table finance_ledger_event: 28786 rows, 9344 kB
- Table finance_month_result: 15000 rows, 2960 kB

## Timings (ms; 5 warm-ups, 20 samples; p95 = sample 19 of 20)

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

Read while a publisher held the fence and an uncommitted receipt: 1345.6 ms (not blocked, receipt invisible)

## EXPLAIN (ANALYZE, BUFFERS, SETTINGS): report read, ALL, current reference

```text
Sort  (cost=691705.90..691734.02 rows=11248 width=705) (actual time=1323.241..1323.881 rows=15000 loops=1)
  Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
  Sort Method: quicksort  Memory: 4056kB
  Buffers: shared hit=68408, temp read=606 written=607
  CTE head
    ->  Seq Scan on finance_publication_fence  (cost=0.00..1.01 rows=1 width=8) (actual time=1074.253..1074.256 rows=1 loops=1)
          Filter: (id = 1)
          Buffers: shared hit=1
  CTE integrity
    ->  Result  (cost=0.73..0.74 rows=1 width=1) (actual time=1.547..1.551 rows=1 loops=1)
          Buffers: shared hit=246
          InitPlan 2
            ->  Nested Loop  (cost=0.29..2233.16 rows=4999 width=0) (actual time=1.541..1.543 rows=0 loops=1)
                  Buffers: shared hit=246
                  ->  Nested Loop  (cost=0.00..620.97 rows=4999 width=16) (actual time=1.540..1.541 rows=0 loops=1)
                        Join Filter: (i.issued_ledger_revision > h_1.committed_revision)
                        Rows Removed by Join Filter: 15000
                        Buffers: shared hit=246
                        ->  CTE Scan on head h_1  (cost=0.00..0.02 rows=1 width=8) (actual time=0.001..0.006 rows=1 loops=1)
                        ->  Seq Scan on finance_invoice i  (cost=0.00..433.48 rows=14998 width=24) (actual time=0.020..0.918 rows=15000 loops=1)
                              Filter: (issued_at <= '2026-12-28 00:00:00+00'::timestamp with time zone)
                              Buffers: shared hit=246
                  ->  Index Only Scan using pk_finance_month_result on finance_month_result m  (cost=0.29..0.32 rows=1 width=16) (never executed)
                        Index Cond: (id = i.month_result_id)
                        Heap Fetches: 0
  CTE base
    ->  Merge Join  (cost=0.57..252335.17 rows=11248 width=71) (actual time=15.779..32.920 rows=15000 loops=1)
          Merge Cond: (m_1.id = i_1.month_result_id)
          Buffers: shared hit=30447
          ->  Index Scan using pk_finance_month_result on finance_month_result m_1  (cost=0.29..1268.86 rows=14974 width=36) (actual time=0.017..5.534 rows=15000 loops=1)
                Buffers: shared hit=14985
          ->  Index Scan using uq_finance_invoice_result on finance_invoice i_1  (cost=0.29..250888.46 rows=11248 width=67) (actual time=15.752..24.382 rows=15000 loops=1)
                Filter: ((issued_ledger_revision <= '94'::bigint) AND ((ANY ((id = (hashed SubPlan 5).col1) AND (issued_ledger_revision = (hashed SubPlan 5).col2))) OR ((NOT (ANY ((id = (hashed SubPlan 7).col1) AND (issued_ledger_revision = (hashed SubPlan 7).col2)))) AND (issued_at <= '2026-12-28 00:00:00+00'::timestamp with time zone))))
                Buffers: shared hit=15462
                SubPlan 5
                  ->  Seq Scan on finance_ledger_event e  (cost=0.00..879.46 rows=14999 width=24) (actual time=11.111..12.680 rows=15000 loops=1)
                        Filter: ((posted_at <= '2026-12-28 00:00:00+00'::timestamp with time zone) AND ((kind)::text = 'ORIGINAL'::text))
                        Rows Removed by Filter: 12965
                        Buffers: shared hit=460
                SubPlan 7
                  ->  Seq Scan on finance_ledger_event e_1  (cost=0.00..809.55 rows=14999 width=24) (never executed)
                        Filter: ((kind)::text = 'ORIGINAL'::text)
  CTE filtered
    ->  Subquery Scan on sums  (cost=7562.51..431194.23 rows=11248 width=429) (actual time=86.927..206.206 rows=15000 loops=1)
          Buffers: shared hit=68161
          ->  GroupAggregate  (cost=7562.51..430153.79 rows=11248 width=338) (actual time=86.913..195.659 rows=15000 loops=1)
                Group Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                Buffers: shared hit=68161
                ->  Incremental Sort  (cost=7562.51..8815.13 rows=27964 width=288) (actual time=86.683..111.364 rows=27965 loops=1)
                      Sort Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                      Presorted Key: b.id
                      Full-sort Groups: 860  Sort Method: quicksort  Average Memory: 31kB  Peak Memory: 31kB
                      Buffers: shared hit=32130
                      ->  Merge Left Join  (cost=7562.45..8056.91 rows=27964 width=288) (actual time=86.620..99.985 rows=27965 loops=1)
                            Merge Cond: (b.id = e_2.invoice_id)
                            Buffers: shared hit=32130
                            ->  Sort  (cost=4617.67..4655.17 rows=14999 width=210) (actual time=71.836..74.756 rows=15000 loops=1)
                                  Sort Key: b.id
                                  Sort Method: quicksort  Memory: 2025kB
                                  Buffers: shared hit=31670
                                  ->  Hash Left Join  (cost=3322.80..3577.30 rows=14999 width=210) (actual time=65.054..68.274 rows=15000 loops=1)
                                        Hash Cond: (b.id = l.invoice_id)
                                        Buffers: shared hit=31670
                                        ->  CTE Scan on base b  (cost=0.00..224.96 rows=11248 width=170) (actual time=15.782..16.419 rows=15000 loops=1)
                                              Buffers: shared hit=466
                                        ->  Hash  (cost=3135.31..3135.31 rows=14999 width=56) (actual time=49.218..49.222 rows=15000 loops=1)
                                              Buckets: 16384  Batches: 1  Memory Usage: 1051kB
                                              Buffers: shared hit=31204
                                              ->  Subquery Scan on l  (cost=2797.83..3135.31 rows=14999 width=56) (actual time=43.025..47.799 rows=15000 loops=1)
                                                    Buffers: shared hit=31204
                                                    ->  HashAggregate  (cost=2797.83..2985.32 rows=14999 width=56) (actual time=43.022..47.049 rows=15000 loops=1)
                                                          Group Key: l_1.invoice_id
                                                          Batches: 1  Memory Usage: 6673kB
                                                          Buffers: shared hit=31204
                                                          ->  Hash Join  (cost=365.56..2544.75 rows=33745 width=22) (actual time=23.520..33.710 rows=45000 loops=1)
                                                                Hash Cond: (l_1.invoice_id = b_1.id)
                                                                Buffers: shared hit=31204
                                                                ->  Seq Scan on finance_invoice_line l_1  (cost=0.00..1672.99 rows=44999 width=22) (actual time=0.013..2.312 rows=45000 loops=1)
                                                                      Buffers: shared hit=1223
                                                                ->  Hash  (cost=224.96..224.96 rows=11248 width=16) (actual time=23.453..23.455 rows=15000 loops=1)
                                                                      Buckets: 16384  Batches: 1  Memory Usage: 832kB
                                                                      Buffers: shared hit=29981
                                                                      ->  CTE Scan on base b_1  (cost=0.00..224.96 rows=11248 width=16) (actual time=0.005..21.622 rows=15000 loops=1)
                                                                            Buffers: shared hit=29981
                            ->  Sort  (cost=2944.78..3014.69 rows=27964 width=94) (actual time=14.553..19.840 rows=27965 loops=1)
                                  Sort Key: e_2.invoice_id
                                  Sort Method: quicksort  Memory: 3790kB
                                  Buffers: shared hit=460
                                  ->  Seq Scan on finance_ledger_event e_2  (cost=0.00..879.46 rows=27964 width=94) (actual time=0.029..1.906 rows=27965 loops=1)
                                        Filter: ((ledger_revision <= '94'::bigint) AND (posted_at <= '2026-12-28 00:00:00+00'::timestamp with time zone))
                                        Buffers: shared hit=460
                SubPlan 11
                  ->  Aggregate  (cost=16.63..16.64 rows=1 width=8) (actual time=0.001..0.001 rows=1 loops=15000)
                        Buffers: shared hit=36000
                        ->  Nested Loop Anti Join  (cost=0.56..16.63 rows=1 width=0) (actual time=0.001..0.001 rows=0 loops=15000)
                              Buffers: shared hit=36000
                              ->  Index Scan using uq_finance_adjustment_invoice_correction on finance_adjustment a_1  (cost=0.28..8.30 rows=1 width=54) (actual time=0.001..0.001 rows=0 loops=15000)
                                    Index Cond: (invoice_id = b.id)
                                    Filter: ((ledger_revision <= '94'::bigint) AND (posted_at <= '2026-12-28 00:00:00+00'::timestamp with time zone))
                                    Buffers: shared hit=31500
                              ->  Index Scan using ix_finance_ledger_invoice_cut on finance_ledger_event ae  (cost=0.29..8.32 rows=1 width=54) (actual time=0.002..0.002 rows=1 loops=1500)
                                    Index Cond: ((invoice_id = b.id) AND (ledger_revision = a_1.ledger_revision) AND (posted_at = a_1.posted_at))
                                    Filter: (((kind)::text = 'ADJUSTMENT'::text) AND (source_id = a_1.id) AND (signed_amount = a_1.amount) AND (actor_id = a_1.actor))
                                    Buffers: shared hit=4500
                SubPlan 10
                  ->  Seq Scan on finance_adjustment a  (cost=0.00..46.00 rows=1500 width=70) (actual time=38.268..38.369 rows=1500 loops=1)
                        Buffers: shared hit=31
  ->  Nested Loop Left Join  (cost=3738.76..3879.40 rows=11248 width=705) (actual time=1313.010..1316.708 rows=15000 loops=1)
        Buffers: shared hit=68408, temp read=606 written=607
        ->  Nested Loop  (cost=562.46..562.50 rows=1 width=275) (actual time=1296.867..1296.873 rows=1 loops=1)
              Buffers: shared hit=68408
              ->  CTE Scan on head h  (cost=0.00..0.02 rows=1 width=8) (actual time=1074.260..1074.263 rows=1 loops=1)
                    Buffers: shared hit=1
              ->  Aggregate  (cost=562.46..562.47 rows=1 width=267) (actual time=222.561..222.563 rows=1 loops=1)
                    Buffers: shared hit=68407
                    InitPlan 13
                      ->  CTE Scan on integrity  (cost=0.00..0.02 rows=1 width=1) (actual time=1.551..1.553 rows=1 loops=1)
                            Buffers: shared hit=246
                    InitPlan 14
                      ->  CTE Scan on integrity integrity_1  (cost=0.00..0.02 rows=1 width=1) (actual time=0.001..0.001 rows=1 loops=1)
                    ->  CTE Scan on filtered  (cost=0.00..224.96 rows=11248 width=187) (actual time=86.931..215.971 rows=15000 loops=1)
                          Buffers: shared hit=68161
        ->  Limit  (cost=3176.30..3204.42 rows=11248 width=429) (actual time=16.100..18.331 rows=15000 loops=1)
              Buffers: temp read=606 written=607
              ->  Sort  (cost=3176.30..3204.42 rows=11248 width=429) (actual time=16.099..17.483 rows=15000 loops=1)
                    Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
                    Sort Method: external sort  Disk: 2424kB
                    Buffers: temp read=606 written=607
                    ->  CTE Scan on filtered filtered_1  (cost=0.00..224.96 rows=11248 width=429) (actual time=0.001..0.904 rows=15000 loops=1)
Planning:
  Buffers: shared hit=42
Planning Time: 2.400 ms
JIT:
  Functions: 125
  Options: Inlining true, Optimization true, Expressions true, Deforming true
  Timing: Generation 18.513 ms (Deform 7.093 ms), Inlining 98.546 ms, Optimization 676.311 ms, Emission 349.257 ms, Total 1142.627 ms
Execution Time: 1345.440 ms
```

## Same SQL with jit=off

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

## EXPLAIN: report read, ALL, historical reference

```text
Sort  (cost=502050.04..502071.04 rows=8399 width=705) (actual time=2392.324..2392.949 rows=12000 loops=1)
  Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
  Sort Method: quicksort  Memory: 3316kB
  Buffers: shared hit=31617, temp read=467 written=468
  CTE head
    ->  Seq Scan on finance_publication_fence  (cost=0.00..1.01 rows=1 width=8) (actual time=2079.033..2079.036 rows=1 loops=1)
          Filter: (id = 1)
          Buffers: shared hit=1
  CTE integrity
    ->  Result  (cost=0.76..0.77 rows=1 width=1) (actual time=2.013..2.017 rows=1 loops=1)
          Buffers: shared hit=246
          InitPlan 2
            ->  Nested Loop  (cost=0.29..1893.16 rows=3999 width=0) (actual time=2.008..2.011 rows=0 loops=1)
                  Buffers: shared hit=246
                  ->  Nested Loop  (cost=0.00..583.47 rows=3999 width=16) (actual time=2.007..2.008 rows=0 loops=1)
                        Join Filter: (i.issued_ledger_revision > h_1.committed_revision)
                        Rows Removed by Join Filter: 12000
                        Buffers: shared hit=246
                        ->  CTE Scan on head h_1  (cost=0.00..0.02 rows=1 width=8) (actual time=0.001..0.006 rows=1 loops=1)
                        ->  Seq Scan on finance_invoice i  (cost=0.00..433.48 rows=11998 width=24) (actual time=0.014..1.126 rows=12000 loops=1)
                              Filter: (issued_at <= '2026-11-21 00:00:00+00'::timestamp with time zone)
                              Rows Removed by Filter: 3000
                              Buffers: shared hit=246
                  ->  Index Only Scan using pk_finance_month_result on finance_month_result m  (cost=0.29..0.33 rows=1 width=16) (never executed)
                        Index Cond: (id = i.month_result_id)
                        Heap Fetches: 0
  CTE base
    ->  Hash Join  (cost=523.20..200843.47 rows=8399 width=71) (actual time=27.338..33.444 rows=12000 loops=1)
          Hash Cond: (i_1.month_result_id = m_1.id)
          Buffers: shared hit=856
          ->  Index Scan using ix_finance_invoice_due_cut on finance_invoice i_1  (cost=0.29..200298.50 rows=8399 width=67) (actual time=25.078..28.492 rows=12000 loops=1)
                Index Cond: (issued_ledger_revision <= '75'::bigint)
                Filter: ((ANY ((id = (hashed SubPlan 5).col1) AND (issued_ledger_revision = (hashed SubPlan 5).col2))) OR ((NOT (ANY ((id = (hashed SubPlan 7).col1) AND (issued_ledger_revision = (hashed SubPlan 7).col2)))) AND (issued_at <= '2026-11-21 00:00:00+00'::timestamp with time zone)))
                Buffers: shared hit=670
                SubPlan 5
                  ->  Seq Scan on finance_ledger_event e  (cost=0.00..879.46 rows=11985 width=24) (actual time=21.003..22.762 rows=12000 loops=1)
                        Filter: ((posted_at <= '2026-11-21 00:00:00+00'::timestamp with time zone) AND ((kind)::text = 'ORIGINAL'::text))
                        Rows Removed by Filter: 15965
                        Buffers: shared hit=460
                SubPlan 7
                  ->  Seq Scan on finance_ledger_event e_1  (cost=0.00..809.55 rows=14999 width=24) (never executed)
                        Filter: ((kind)::text = 'ORIGINAL'::text)
          ->  Hash  (cost=335.74..335.74 rows=14974 width=36) (actual time=2.190..2.193 rows=15000 loops=1)
                Buckets: 16384  Batches: 1  Memory Usage: 1125kB
                Buffers: shared hit=186
                ->  Seq Scan on finance_month_result m_1  (cost=0.00..335.74 rows=14974 width=36) (actual time=0.026..0.911 rows=15000 loops=1)
                      Buffers: shared hit=186
  CTE filtered
    ->  Subquery Scan on sums  (cost=5917.08..296774.38 rows=8399 width=429) (actual time=109.429..268.471 rows=12000 loops=1)
          Buffers: shared hit=31370, temp read=467 written=468
          ->  GroupAggregate  (cost=5917.08..295997.47 rows=8399 width=338) (actual time=109.416..256.806 rows=12000 loops=1)
                Group Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                Buffers: shared hit=31370, temp read=467 written=468
                ->  Incremental Sort  (cost=5917.08..6708.79 rows=17853 width=288) (actual time=109.327..132.007 rows=22344 loops=1)
                      Sort Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                      Presorted Key: b.id
                      Full-sort Groups: 687  Sort Method: quicksort  Average Memory: 31kB  Peak Memory: 31kB
                      Buffers: shared hit=2539, temp read=467 written=468
                      ->  Merge Left Join  (cost=5917.03..6220.54 rows=17853 width=288) (actual time=109.249..120.366 rows=22344 loops=1)
                            Merge Cond: (b.id = l.invoice_id)
                            Buffers: shared hit=2539, temp read=467 written=468
                            ->  Sort  (cost=1983.51..2008.50 rows=9997 width=248) (actual time=70.191..73.120 rows=22344 loops=1)
                                  Sort Key: b.id
                                  Sort Method: external merge  Disk: 3736kB
                                  Buffers: shared hit=1316, temp read=467 written=468
                                  ->  Hash Right Join  (cost=272.97..1319.34 rows=9997 width=248) (actual time=38.365..49.829 rows=22344 loops=1)
                                        Hash Cond: (e_2.invoice_id = b.id)
                                        Buffers: shared hit=1316
                                        ->  Seq Scan on finance_ledger_event e_2  (cost=0.00..879.46 rows=17852 width=94) (actual time=0.064..2.542 rows=22344 loops=1)
                                              Filter: ((ledger_revision <= '75'::bigint) AND (posted_at <= '2026-11-21 00:00:00+00'::timestamp with time zone))
                                              Rows Removed by Filter: 5621
                                              Buffers: shared hit=460
                                        ->  Hash  (cost=167.98..167.98 rows=8399 width=170) (actual time=38.274..38.275 rows=12000 loops=1)
                                              Buckets: 16384  Batches: 1  Memory Usage: 1441kB
                                              Buffers: shared hit=856
                                              ->  CTE Scan on base b  (cost=0.00..167.98 rows=8399 width=170) (actual time=27.341..36.816 rows=12000 loops=1)
                                                    Buffers: shared hit=856
                            ->  Sort  (cost=3933.52..3971.02 rows=14999 width=56) (actual time=38.933..41.529 rows=12000 loops=1)
                                  Sort Key: l.invoice_id
                                  Sort Method: quicksort  Memory: 947kB
                                  Buffers: shared hit=1223
                                  ->  Subquery Scan on l  (cost=2555.67..2893.15 rows=14999 width=56) (actual time=26.337..35.844 rows=12000 loops=1)
                                        Buffers: shared hit=1223
                                        ->  HashAggregate  (cost=2555.67..2743.16 rows=14999 width=56) (actual time=26.332..34.428 rows=12000 loops=1)
                                              Group Key: l_1.invoice_id
                                              Batches: 1  Memory Usage: 5393kB
                                              Buffers: shared hit=1223
                                              ->  Hash Join  (cost=272.97..2366.68 rows=25198 width=22) (actual time=1.889..16.565 rows=36000 loops=1)
                                                    Hash Cond: (l_1.invoice_id = b_1.id)
                                                    Buffers: shared hit=1223
                                                    ->  Seq Scan on finance_invoice_line l_1  (cost=0.00..1672.99 rows=44999 width=22) (actual time=0.017..3.539 rows=45000 loops=1)
                                                          Buffers: shared hit=1223
                                                    ->  Hash  (cost=167.98..167.98 rows=8399 width=16) (actual time=1.663..1.664 rows=12000 loops=1)
                                                          Buckets: 16384  Batches: 1  Memory Usage: 691kB
                                                          ->  CTE Scan on base b_1  (cost=0.00..167.98 rows=8399 width=16) (actual time=0.006..0.619 rows=12000 loops=1)
                SubPlan 11
                  ->  Aggregate  (cost=16.63..16.64 rows=1 width=8) (actual time=0.002..0.002 rows=1 loops=12000)
                        Buffers: shared hit=28800
                        ->  Nested Loop Anti Join  (cost=0.56..16.63 rows=1 width=0) (actual time=0.002..0.002 rows=0 loops=12000)
                              Buffers: shared hit=28800
                              ->  Index Scan using uq_finance_adjustment_invoice_correction on finance_adjustment a_1  (cost=0.28..8.30 rows=1 width=54) (actual time=0.001..0.001 rows=0 loops=12000)
                                    Index Cond: (invoice_id = b.id)
                                    Filter: ((ledger_revision <= '75'::bigint) AND (posted_at <= '2026-11-21 00:00:00+00'::timestamp with time zone))
                                    Buffers: shared hit=25200
                              ->  Index Scan using ix_finance_ledger_invoice_cut on finance_ledger_event ae  (cost=0.29..8.32 rows=1 width=54) (actual time=0.003..0.003 rows=1 loops=1200)
                                    Index Cond: ((invoice_id = b.id) AND (ledger_revision = a_1.ledger_revision) AND (posted_at = a_1.posted_at))
                                    Filter: (((kind)::text = 'ADJUSTMENT'::text) AND (source_id = a_1.id) AND (signed_amount = a_1.amount) AND (actor_id = a_1.actor))
                                    Buffers: shared hit=3600
                SubPlan 10
                  ->  Seq Scan on finance_adjustment a  (cost=0.00..46.00 rows=1500 width=70) (actual time=73.417..73.527 rows=1500 loops=1)
                        Buffers: shared hit=31
  ->  Nested Loop Left Join  (cost=1135.44..1240.46 rows=8399 width=705) (actual time=2377.415..2383.278 rows=12000 loops=1)
        Buffers: shared hit=31617, temp read=467 written=468
        ->  Nested Loop  (cost=420.01..420.05 rows=1 width=275) (actual time=2365.844..2365.851 rows=1 loops=1)
              Buffers: shared hit=31617, temp read=467 written=468
              ->  CTE Scan on head h  (cost=0.00..0.02 rows=1 width=8) (actual time=2079.039..2079.042 rows=1 loops=1)
                    Buffers: shared hit=1
              ->  Aggregate  (cost=420.01..420.02 rows=1 width=267) (actual time=286.748..286.752 rows=1 loops=1)
                    Buffers: shared hit=31616, temp read=467 written=468
                    InitPlan 13
                      ->  CTE Scan on integrity  (cost=0.00..0.02 rows=1 width=1) (actual time=2.017..2.019 rows=1 loops=1)
                            Buffers: shared hit=246
                    InitPlan 14
                      ->  CTE Scan on integrity integrity_1  (cost=0.00..0.02 rows=1 width=1) (actual time=0.001..0.001 rows=1 loops=1)
                    ->  CTE Scan on filtered  (cost=0.00..167.98 rows=8399 width=187) (actual time=109.433..279.311 rows=12000 loops=1)
                          Buffers: shared hit=31370, temp read=467 written=468
        ->  Limit  (cost=715.43..736.42 rows=8399 width=429) (actual time=11.521..14.756 rows=12000 loops=1)
              ->  Sort  (cost=715.43..736.42 rows=8399 width=429) (actual time=11.520..13.931 rows=12000 loops=1)
                    Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
                    Sort Method: quicksort  Memory: 3436kB
                    ->  CTE Scan on filtered filtered_1  (cost=0.00..167.98 rows=8399 width=429) (actual time=0.002..1.563 rows=12000 loops=1)
Planning:
  Buffers: shared hit=42
Planning Time: 2.055 ms
JIT:
  Functions: 130
  Options: Inlining true, Optimization true, Expressions true, Deforming true
  Timing: Generation 6.871 ms (Deform 2.912 ms), Inlining 46.242 ms, Optimization 1315.958 ms, Emission 811.756 ms, Total 2180.827 ms
Execution Time: 2402.025 ms
```

## EXPLAIN: ordinary page, limit 100

```text
Sort  (cost=684753.94..684754.19 rows=101 width=705) (actual time=2867.385..2867.430 rows=101 loops=1)
  Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
  Sort Method: quicksort  Memory: 49kB
  Buffers: shared hit=68408
  CTE head
    ->  Seq Scan on finance_publication_fence  (cost=0.00..1.01 rows=1 width=8) (actual time=2443.983..2443.985 rows=1 loops=1)
          Filter: (id = 1)
          Buffers: shared hit=1
  CTE integrity
    ->  Result  (cost=0.73..0.74 rows=1 width=1) (actual time=2.322..2.325 rows=1 loops=1)
          Buffers: shared hit=246
          InitPlan 2
            ->  Nested Loop  (cost=0.29..2233.16 rows=4999 width=0) (actual time=2.316..2.318 rows=0 loops=1)
                  Buffers: shared hit=246
                  ->  Nested Loop  (cost=0.00..620.97 rows=4999 width=16) (actual time=2.315..2.316 rows=0 loops=1)
                        Join Filter: (i.issued_ledger_revision > h_1.committed_revision)
                        Rows Removed by Join Filter: 15000
                        Buffers: shared hit=246
                        ->  CTE Scan on head h_1  (cost=0.00..0.02 rows=1 width=8) (actual time=0.001..0.006 rows=1 loops=1)
                        ->  Seq Scan on finance_invoice i  (cost=0.00..433.48 rows=14998 width=24) (actual time=0.019..1.306 rows=15000 loops=1)
                              Filter: (issued_at <= '2026-12-28 00:00:00+00'::timestamp with time zone)
                              Buffers: shared hit=246
                  ->  Index Only Scan using pk_finance_month_result on finance_month_result m  (cost=0.29..0.32 rows=1 width=16) (never executed)
                        Index Cond: (id = i.month_result_id)
                        Heap Fetches: 0
  CTE base
    ->  Merge Join  (cost=0.57..252335.17 rows=11248 width=71) (actual time=39.478..79.294 rows=15000 loops=1)
          Merge Cond: (m_1.id = i_1.month_result_id)
          Buffers: shared hit=30447
          ->  Index Scan using pk_finance_month_result on finance_month_result m_1  (cost=0.29..1268.86 rows=14974 width=36) (actual time=0.035..13.563 rows=15000 loops=1)
                Buffers: shared hit=14985
          ->  Index Scan using uq_finance_invoice_result on finance_invoice i_1  (cost=0.29..250888.46 rows=11248 width=67) (actual time=39.426..59.938 rows=15000 loops=1)
                Filter: ((issued_ledger_revision <= '94'::bigint) AND ((ANY ((id = (hashed SubPlan 5).col1) AND (issued_ledger_revision = (hashed SubPlan 5).col2))) OR ((NOT (ANY ((id = (hashed SubPlan 7).col1) AND (issued_ledger_revision = (hashed SubPlan 7).col2)))) AND (issued_at <= '2026-12-28 00:00:00+00'::timestamp with time zone))))
                Buffers: shared hit=15462
                SubPlan 5
                  ->  Seq Scan on finance_ledger_event e  (cost=0.00..879.46 rows=14999 width=24) (actual time=31.298..34.099 rows=15000 loops=1)
                        Filter: ((posted_at <= '2026-12-28 00:00:00+00'::timestamp with time zone) AND ((kind)::text = 'ORIGINAL'::text))
                        Rows Removed by Filter: 12965
                        Buffers: shared hit=460
                SubPlan 7
                  ->  Seq Scan on finance_ledger_event e_1  (cost=0.00..809.55 rows=14999 width=24) (never executed)
                        Filter: ((kind)::text = 'ORIGINAL'::text)
  CTE filtered
    ->  Subquery Scan on sums  (cost=7562.51..431194.23 rows=11248 width=429) (actual time=189.774..388.647 rows=15000 loops=1)
          Buffers: shared hit=68161
          ->  GroupAggregate  (cost=7562.51..430153.79 rows=11248 width=338) (actual time=189.762..370.587 rows=15000 loops=1)
                Group Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                Buffers: shared hit=68161
                ->  Incremental Sort  (cost=7562.51..8815.13 rows=27964 width=288) (actual time=189.668..231.801 rows=27965 loops=1)
                      Sort Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                      Presorted Key: b.id
                      Full-sort Groups: 860  Sort Method: quicksort  Average Memory: 31kB  Peak Memory: 31kB
                      Buffers: shared hit=32130
                      ->  Merge Left Join  (cost=7562.45..8056.91 rows=27964 width=288) (actual time=189.548..212.793 rows=27965 loops=1)
                            Merge Cond: (b.id = e_2.invoice_id)
                            Buffers: shared hit=32130
                            ->  Sort  (cost=4617.67..4655.17 rows=14999 width=210) (actual time=172.429..177.710 rows=15000 loops=1)
                                  Sort Key: b.id
                                  Sort Method: quicksort  Memory: 2025kB
                                  Buffers: shared hit=31670
                                  ->  Hash Left Join  (cost=3322.80..3577.30 rows=14999 width=210) (actual time=155.962..165.723 rows=15000 loops=1)
                                        Hash Cond: (b.id = l.invoice_id)
                                        Buffers: shared hit=31670
                                        ->  CTE Scan on base b  (cost=0.00..224.96 rows=11248 width=170) (actual time=39.485..40.839 rows=15000 loops=1)
                                              Buffers: shared hit=466
                                        ->  Hash  (cost=3135.31..3135.31 rows=14999 width=56) (actual time=116.380..116.400 rows=15000 loops=1)
                                              Buckets: 16384  Batches: 1  Memory Usage: 1051kB
                                              Buffers: shared hit=31204
                                              ->  Subquery Scan on l  (cost=2797.83..3135.31 rows=14999 width=56) (actual time=99.689..112.330 rows=15000 loops=1)
                                                    Buffers: shared hit=31204
                                                    ->  HashAggregate  (cost=2797.83..2985.32 rows=14999 width=56) (actual time=99.686..110.400 rows=15000 loops=1)
                                                          Group Key: l_1.invoice_id
                                                          Batches: 1  Memory Usage: 6673kB
                                                          Buffers: shared hit=31204
                                                          ->  Hash Join  (cost=365.56..2544.75 rows=33745 width=22) (actual time=54.252..81.574 rows=45000 loops=1)
                                                                Hash Cond: (l_1.invoice_id = b_1.id)
                                                                Buffers: shared hit=31204
                                                                ->  Seq Scan on finance_invoice_line l_1  (cost=0.00..1672.99 rows=44999 width=22) (actual time=0.017..5.320 rows=45000 loops=1)
                                                                      Buffers: shared hit=1223
                                                                ->  Hash  (cost=224.96..224.96 rows=11248 width=16) (actual time=54.151..54.152 rows=15000 loops=1)
                                                                      Buckets: 16384  Batches: 1  Memory Usage: 832kB
                                                                      Buffers: shared hit=29981
                                                                      ->  CTE Scan on base b_1  (cost=0.00..224.96 rows=11248 width=16) (actual time=0.009..48.944 rows=15000 loops=1)
                                                                            Buffers: shared hit=29981
                            ->  Sort  (cost=2944.78..3014.69 rows=27964 width=94) (actual time=16.963..25.421 rows=27965 loops=1)
                                  Sort Key: e_2.invoice_id
                                  Sort Method: quicksort  Memory: 3790kB
                                  Buffers: shared hit=460
                                  ->  Seq Scan on finance_ledger_event e_2  (cost=0.00..879.46 rows=27964 width=94) (actual time=0.045..3.206 rows=27965 loops=1)
                                        Filter: ((ledger_revision <= '94'::bigint) AND (posted_at <= '2026-12-28 00:00:00+00'::timestamp with time zone))
                                        Buffers: shared hit=460
                SubPlan 11
                  ->  Aggregate  (cost=16.63..16.64 rows=1 width=8) (actual time=0.002..0.002 rows=1 loops=15000)
                        Buffers: shared hit=36000
                        ->  Nested Loop Anti Join  (cost=0.56..16.63 rows=1 width=0) (actual time=0.002..0.002 rows=0 loops=15000)
                              Buffers: shared hit=36000
                              ->  Index Scan using uq_finance_adjustment_invoice_correction on finance_adjustment a_1  (cost=0.28..8.30 rows=1 width=54) (actual time=0.001..0.001 rows=0 loops=15000)
                                    Index Cond: (invoice_id = b.id)
                                    Filter: ((ledger_revision <= '94'::bigint) AND (posted_at <= '2026-12-28 00:00:00+00'::timestamp with time zone))
                                    Buffers: shared hit=31500
                              ->  Index Scan using ix_finance_ledger_invoice_cut on finance_ledger_event ae  (cost=0.29..8.32 rows=1 width=54) (actual time=0.004..0.004 rows=1 loops=1500)
                                    Index Cond: ((invoice_id = b.id) AND (ledger_revision = a_1.ledger_revision) AND (posted_at = a_1.posted_at))
                                    Filter: (((kind)::text = 'ADJUSTMENT'::text) AND (source_id = a_1.id) AND (signed_amount = a_1.amount) AND (actor_id = a_1.actor))
                                    Buffers: shared hit=4500
                SubPlan 10
                  ->  Seq Scan on finance_adjustment a  (cost=0.00..46.00 rows=1500 width=70) (actual time=54.863..55.030 rows=1500 loops=1)
                        Buffers: shared hit=31
  ->  Nested Loop Left Join  (cost=1218.12..1219.42 rows=101 width=705) (actual time=2867.226..2867.274 rows=101 loops=1)
        Buffers: shared hit=68408
        ->  Nested Loop  (cost=562.46..562.50 rows=1 width=275) (actual time=2863.465..2863.473 rows=1 loops=1)
              Buffers: shared hit=68408
              ->  CTE Scan on head h  (cost=0.00..0.02 rows=1 width=8) (actual time=2443.991..2443.995 rows=1 loops=1)
                    Buffers: shared hit=1
              ->  Aggregate  (cost=562.46..562.47 rows=1 width=267) (actual time=419.431..419.433 rows=1 loops=1)
                    Buffers: shared hit=68407
                    InitPlan 13
                      ->  CTE Scan on integrity  (cost=0.00..0.02 rows=1 width=1) (actual time=2.326..2.328 rows=1 loops=1)
                            Buffers: shared hit=246
                    InitPlan 14
                      ->  CTE Scan on integrity integrity_1  (cost=0.00..0.02 rows=1 width=1) (actual time=0.022..0.023 rows=1 loops=1)
                    ->  CTE Scan on filtered  (cost=0.00..224.96 rows=11248 width=187) (actual time=189.778..405.698 rows=15000 loops=1)
                          Buffers: shared hit=68161
        ->  Limit  (cost=655.66..655.91 rows=101 width=429) (actual time=3.532..3.549 rows=101 loops=1)
              ->  Sort  (cost=655.66..683.78 rows=11248 width=429) (actual time=3.531..3.539 rows=101 loops=1)
                    Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
                    Sort Method: top-N heapsort  Memory: 69kB
                    ->  CTE Scan on filtered filtered_1  (cost=0.00..224.96 rows=11248 width=429) (actual time=0.001..1.379 rows=15000 loops=1)
Planning:
  Buffers: shared hit=42
Planning Time: 3.535 ms
JIT:
  Functions: 125
  Options: Inlining true, Optimization true, Expressions true, Deforming true
  Timing: Generation 9.606 ms (Deform 4.192 ms), Inlining 51.018 ms, Optimization 1651.475 ms, Emission 828.214 ms, Total 2540.312 ms
Execution Time: 2884.079 ms
```
