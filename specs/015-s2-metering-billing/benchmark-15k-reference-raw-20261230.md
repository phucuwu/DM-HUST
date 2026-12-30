# S2-F15 posted-balance benchmark, reference runs 1–3 (2026-12-30): raw reports

Raw output of section 2's command, run three times on A's machine on 2026-12-30 (decision Q-11, record 29). See section 10 of [benchmark-15k-procedure-and-results-20261229.md](benchmark-15k-procedure-and-results-20261229.md). Run 1 is complete. Runs 2 and 3 are cut before the EXPLAIN plans, which match run 1. Each report is copied unchanged from `backend/target/benchmark/posted-balance-15k-results.md`, with its headings shifted down one level.

## Run 1

## PostedBalanceQuery 15k benchmark

### Environment

- Commit: 3c7ccd4d2aad22b8d6659e9a83072ea05769f6c2
- Run at (UTC): 2026-12-30T04:55:52.828905400Z
- PostgreSQL: PostgreSQL 17.12 (Debian 17.12-1.pgdg13+1) on x86_64-pc-linux-gnu, compiled by gcc (Debian 14.2.0-19) 14.2.0, 64-bit
- SHOW shared_buffers: 128MB
- SHOW work_mem: 4MB
- SHOW effective_cache_size: 4GB
- SHOW jit: on
- SHOW max_parallel_workers_per_gather: 2
- SHOW random_page_cost: 4
- SHOW fsync: off
- SHOW max_connections: 300
- Container CPUs (nproc): 4
- Container memory: MemTotal:        8133872 kB
- JVM: OpenJDK 64-Bit Server VM 25.0.3
- JVM processors / max heap: 12 / 4018 MiB
- Host OS: Windows 11 10.0 amd64
- Fixture load (ms, incl. ANALYZE + CHECKPOINT): 28070
- Publications: 94
- Ledger postings by kind: {ORIGINAL=15000, ADJUSTMENT=1500, RECEIPT=11019, REVERSAL=446}
- Receipt plans per invoice: {LATE=1103, UNPAID=3765, FULL=6622, OVERPAID=731, REVERSED=446, PARTIAL=2333}
- Adjustment rows: 1500
- Invoice lines: 45000
- Historical reference: BalanceReference[asOf=2026-11-21T00:00:00Z, ledgerRevision=75, contractVersion=v1]
- Current reference: BalanceReference[asOf=2026-12-28T00:00:00Z, ledgerRevision=94, contractVersion=v1]
- Database: db_cb69db15ee574f78914b324dead223ed
- Table finance_adjustment: 1500 rows, 456 kB
- Table finance_invoice: 15000 rows, 3936 kB
- Table finance_invoice_line: 45000 rows, 12 MB
- Table finance_ledger_event: 27965 rows, 9136 kB
- Table finance_month_result: 15000 rows, 2952 kB

### Timings (ms; 5 warm-ups, 20 samples; p95 = sample 19 of 20)

| Case | Rows | Cold (first call) | min | p50 | p95 | max |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Report read, ALL, current reference | 15000 | 393.6 | 209.3 | 258.6 | 310.8 | 369.4 |
| Report read, ALL, jit=off | 15000 | - | 206.6 | 218.7 | 243.5 | 283.5 |
| Report read, OUTSTANDING | 6760 | - | 139.7 | 148.2 | 158.7 | 164.0 |
| Report read, one billing month | 3000 | - | 49.5 | 56.7 | 62.0 | 65.7 |
| Report read, ALL, historical reference | 12000 | - | 157.0 | 168.0 | 226.7 | 420.3 |
| Ordinary page, limit 100, whole-filter totals | 100 | - | 122.3 | 127.5 | 131.8 | 132.1 |
| Reminder dueOn page, limit 100 | 100 | - | 31.1 | 33.8 | 40.1 | 43.4 |
| A debt report, ALL (capture + read + Java mapping) | 15000 | - | 236.5 | 248.7 | 360.8 | 1617.2 |

Read while a publisher held the fence and an uncommitted receipt: 260.3 ms (not blocked, receipt invisible)

### EXPLAIN (ANALYZE, BUFFERS, SETTINGS): report read, ALL, current reference

```text
Sort  (cost=692036.12..692064.24 rows=11250 width=705) (actual time=931.256..932.231 rows=15000 loops=1)
  Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
  Sort Method: quicksort  Memory: 4056kB
  Buffers: shared hit=68427, temp read=606 written=607
  CTE head
    ->  Seq Scan on finance_publication_fence  (cost=0.00..1.01 rows=1 width=8) (actual time=724.022..724.024 rows=1 loops=1)
          Filter: (id = 1)
          Buffers: shared hit=1
  CTE integrity
    ->  Result  (cost=0.73..0.74 rows=1 width=1) (actual time=1.138..1.142 rows=1 loops=1)
          Buffers: shared hit=246
          InitPlan 2
            ->  Nested Loop  (cost=0.29..2233.52 rows=5000 width=0) (actual time=1.135..1.137 rows=0 loops=1)
                  Buffers: shared hit=246
                  ->  Nested Loop  (cost=0.00..621.02 rows=5000 width=16) (actual time=1.134..1.135 rows=0 loops=1)
                        Join Filter: (i.issued_ledger_revision > h_1.committed_revision)
                        Rows Removed by Join Filter: 15000
                        Buffers: shared hit=246
                        ->  CTE Scan on head h_1  (cost=0.00..0.02 rows=1 width=8) (actual time=0.000..0.003 rows=1 loops=1)
                        ->  Seq Scan on finance_invoice i  (cost=0.00..433.50 rows=15000 width=24) (actual time=0.011..0.672 rows=15000 loops=1)
                              Filter: (issued_at <= '2026-12-28 00:00:00+00'::timestamp with time zone)
                              Buffers: shared hit=246
                  ->  Index Only Scan using pk_finance_month_result on finance_month_result m  (cost=0.29..0.32 rows=1 width=16) (never executed)
                        Index Cond: (id = i.month_result_id)
                        Heap Fetches: 0
  CTE base
    ->  Merge Join  (cost=0.57..252369.16 rows=11250 width=71) (actual time=14.608..27.399 rows=15000 loops=1)
          Merge Cond: (m_1.id = i_1.month_result_id)
          Buffers: shared hit=30466
          ->  Index Scan using pk_finance_month_result on finance_month_result m_1  (cost=0.29..1269.27 rows=15000 width=36) (actual time=0.014..3.945 rows=15000 loops=1)
                Buffers: shared hit=14993
          ->  Index Scan using uq_finance_invoice_result on finance_invoice i_1  (cost=0.29..250921.77 rows=11250 width=67) (actual time=14.587..20.919 rows=15000 loops=1)
                Filter: ((issued_ledger_revision <= '94'::bigint) AND ((ANY ((id = (hashed SubPlan 5).col1) AND (issued_ledger_revision = (hashed SubPlan 5).col2))) OR ((NOT (ANY ((id = (hashed SubPlan 7).col1) AND (issued_ledger_revision = (hashed SubPlan 7).col2)))) AND (issued_at <= '2026-12-28 00:00:00+00'::timestamp with time zone))))
                Buffers: shared hit=15473
                SubPlan 5
                  ->  Seq Scan on finance_ledger_event e  (cost=0.00..879.47 rows=15000 width=24) (actual time=9.825..11.304 rows=15000 loops=1)
                        Filter: ((posted_at <= '2026-12-28 00:00:00+00'::timestamp with time zone) AND ((kind)::text = 'ORIGINAL'::text))
                        Rows Removed by Filter: 12965
                        Buffers: shared hit=460
                SubPlan 7
                  ->  Seq Scan on finance_ledger_event e_1  (cost=0.00..809.56 rows=15000 width=24) (never executed)
                        Filter: ((kind)::text = 'ORIGINAL'::text)
  CTE filtered
    ->  Subquery Scan on sums  (cost=7564.09..431489.99 rows=11250 width=429) (actual time=73.975..161.659 rows=15000 loops=1)
          Buffers: shared hit=68180
          ->  GroupAggregate  (cost=7564.09..430449.37 rows=11250 width=338) (actual time=73.969..152.762 rows=15000 loops=1)
                Group Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                Buffers: shared hit=68180
                ->  Incremental Sort  (cost=7564.09..8818.07 rows=27995 width=288) (actual time=73.928..94.689 rows=27965 loops=1)
                      Sort Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                      Presorted Key: b.id
                      Full-sort Groups: 859  Sort Method: quicksort  Average Memory: 31kB  Peak Memory: 31kB
                      Buffers: shared hit=32149
                      ->  Merge Left Join  (cost=7564.03..8059.03 rows=27995 width=288) (actual time=73.879..85.089 rows=27965 loops=1)
                            Merge Cond: (b.id = e_2.invoice_id)
                            Buffers: shared hit=32149
                            ->  Sort  (cost=4619.15..4656.69 rows=15016 width=210) (actual time=63.408..65.699 rows=15000 loops=1)
                                  Sort Key: b.id
                                  Sort Method: quicksort  Memory: 2025kB
                                  Buffers: shared hit=31689
                                  ->  Hash Left Join  (cost=3322.93..3577.47 rows=15016 width=210) (actual time=56.947..59.900 rows=15000 loops=1)
                                        Hash Cond: (b.id = l.invoice_id)
                                        Buffers: shared hit=31689
                                        ->  CTE Scan on base b  (cost=0.00..225.00 rows=11250 width=170) (actual time=14.611..15.263 rows=15000 loops=1)
                                              Buffers: shared hit=466
                                        ->  Hash  (cost=3135.23..3135.23 rows=15016 width=56) (actual time=42.284..42.289 rows=15000 loops=1)
                                              Buckets: 16384  Batches: 1  Memory Usage: 1051kB
                                              Buffers: shared hit=31223
                                              ->  Subquery Scan on l  (cost=2797.37..3135.23 rows=15016 width=56) (actual time=36.339..40.649 rows=15000 loops=1)
                                                    Buffers: shared hit=31223
                                                    ->  HashAggregate  (cost=2797.37..2985.07 rows=15016 width=56) (actual time=36.336..39.921 rows=15000 loops=1)
                                                          Group Key: l_1.invoice_id
                                                          Batches: 1  Memory Usage: 6673kB
                                                          Buffers: shared hit=31223
                                                          ->  Hash Join  (cost=365.62..2544.51 rows=33714 width=22) (actual time=18.816..26.841 rows=45000 loops=1)
                                                                Hash Cond: (l_1.invoice_id = b_1.id)
                                                                Buffers: shared hit=31223
                                                                ->  Seq Scan on finance_invoice_line l_1  (cost=0.00..1673.00 rows=45000 width=22) (actual time=0.009..1.962 rows=45000 loops=1)
                                                                      Buffers: shared hit=1223
                                                                ->  Hash  (cost=225.00..225.00 rows=11250 width=16) (actual time=18.765..18.767 rows=15000 loops=1)
                                                                      Buckets: 16384  Batches: 1  Memory Usage: 832kB
                                                                      Buffers: shared hit=30000
                                                                      ->  CTE Scan on base b_1  (cost=0.00..225.00 rows=11250 width=16) (actual time=0.003..17.521 rows=15000 loops=1)
                                                                            Buffers: shared hit=30000
                            ->  Sort  (cost=2944.88..3014.79 rows=27965 width=94) (actual time=10.406..14.836 rows=27965 loops=1)
                                  Sort Key: e_2.invoice_id
                                  Sort Method: quicksort  Memory: 3790kB
                                  Buffers: shared hit=460
                                  ->  Seq Scan on finance_ledger_event e_2  (cost=0.00..879.47 rows=27965 width=94) (actual time=0.018..1.672 rows=27965 loops=1)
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
                  ->  Seq Scan on finance_adjustment a  (cost=0.00..46.00 rows=1500 width=70) (actual time=20.677..20.766 rows=1500 loops=1)
                        Buffers: shared hit=31
  ->  Nested Loop Left Join  (cost=3739.05..3879.72 rows=11250 width=705) (actual time=918.328..922.655 rows=15000 loops=1)
        Buffers: shared hit=68427, temp read=606 written=607
        ->  Nested Loop  (cost=562.56..562.60 rows=1 width=275) (actual time=902.170..902.177 rows=1 loops=1)
              Buffers: shared hit=68427
              ->  CTE Scan on head h  (cost=0.00..0.02 rows=1 width=8) (actual time=724.026..724.029 rows=1 loops=1)
                    Buffers: shared hit=1
              ->  Aggregate  (cost=562.56..562.57 rows=1 width=267) (actual time=178.119..178.121 rows=1 loops=1)
                    Buffers: shared hit=68426
                    InitPlan 13
                      ->  CTE Scan on integrity  (cost=0.00..0.02 rows=1 width=1) (actual time=1.140..1.141 rows=1 loops=1)
                            Buffers: shared hit=246
                    InitPlan 14
                      ->  CTE Scan on integrity integrity_1  (cost=0.00..0.02 rows=1 width=1) (actual time=0.001..0.001 rows=1 loops=1)
                    ->  CTE Scan on filtered  (cost=0.00..225.00 rows=11250 width=187) (actual time=73.978..172.797 rows=15000 loops=1)
                          Buffers: shared hit=68180
        ->  Limit  (cost=3176.49..3204.62 rows=11250 width=429) (actual time=16.100..18.770 rows=15000 loops=1)
              Buffers: temp read=606 written=607
              ->  Sort  (cost=3176.49..3204.62 rows=11250 width=429) (actual time=16.099..17.873 rows=15000 loops=1)
                    Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
                    Sort Method: external sort  Disk: 2424kB
                    Buffers: temp read=606 written=607
                    ->  CTE Scan on filtered filtered_1  (cost=0.00..225.00 rows=11250 width=429) (actual time=0.001..0.805 rows=15000 loops=1)
Planning:
  Buffers: shared hit=42
Planning Time: 1.054 ms
JIT:
  Functions: 125
  Options: Inlining true, Optimization true, Expressions true, Deforming true
  Timing: Generation 3.885 ms (Deform 1.208 ms), Inlining 67.044 ms, Optimization 391.490 ms, Emission 296.171 ms, Total 758.590 ms
Execution Time: 1181.701 ms
```

### Same SQL with jit=off

```text
Sort  (cost=692036.12..692064.24 rows=11250 width=705) (actual time=172.107..172.551 rows=15000 loops=1)
  Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
  Sort Method: quicksort  Memory: 4056kB
  Buffers: shared hit=68427, temp read=606 written=607
  CTE head
    ->  Seq Scan on finance_publication_fence  (cost=0.00..1.01 rows=1 width=8) (actual time=0.012..0.042 rows=1 loops=1)
          Filter: (id = 1)
          Buffers: shared hit=1
  CTE integrity
    ->  Result  (cost=0.73..0.74 rows=1 width=1) (actual time=1.589..1.592 rows=1 loops=1)
          Buffers: shared hit=246
          InitPlan 2
            ->  Nested Loop  (cost=0.29..2233.52 rows=5000 width=0) (actual time=1.588..1.589 rows=0 loops=1)
                  Buffers: shared hit=246
                  ->  Nested Loop  (cost=0.00..621.02 rows=5000 width=16) (actual time=1.587..1.588 rows=0 loops=1)
                        Join Filter: (i.issued_ledger_revision > h_1.committed_revision)
                        Rows Removed by Join Filter: 15000
                        Buffers: shared hit=246
                        ->  CTE Scan on head h_1  (cost=0.00..0.02 rows=1 width=8) (actual time=0.000..0.032 rows=1 loops=1)
                        ->  Seq Scan on finance_invoice i  (cost=0.00..433.50 rows=15000 width=24) (actual time=0.012..0.866 rows=15000 loops=1)
                              Filter: (issued_at <= '2026-12-28 00:00:00+00'::timestamp with time zone)
                              Buffers: shared hit=246
                  ->  Index Only Scan using pk_finance_month_result on finance_month_result m  (cost=0.29..0.32 rows=1 width=16) (never executed)
                        Index Cond: (id = i.month_result_id)
                        Heap Fetches: 0
  CTE base
    ->  Merge Join  (cost=0.57..252369.16 rows=11250 width=71) (actual time=4.331..20.058 rows=15000 loops=1)
          Merge Cond: (m_1.id = i_1.month_result_id)
          Buffers: shared hit=30466
          ->  Index Scan using pk_finance_month_result on finance_month_result m_1  (cost=0.29..1269.27 rows=15000 width=36) (actual time=0.008..4.643 rows=15000 loops=1)
                Buffers: shared hit=14993
          ->  Index Scan using uq_finance_invoice_result on finance_invoice i_1  (cost=0.29..250921.77 rows=11250 width=67) (actual time=4.318..12.730 rows=15000 loops=1)
                Filter: ((issued_ledger_revision <= '94'::bigint) AND ((ANY ((id = (hashed SubPlan 5).col1) AND (issued_ledger_revision = (hashed SubPlan 5).col2))) OR ((NOT (ANY ((id = (hashed SubPlan 7).col1) AND (issued_ledger_revision = (hashed SubPlan 7).col2)))) AND (issued_at <= '2026-12-28 00:00:00+00'::timestamp with time zone))))
                Buffers: shared hit=15473
                SubPlan 5
                  ->  Seq Scan on finance_ledger_event e  (cost=0.00..879.47 rows=15000 width=24) (actual time=0.007..2.012 rows=15000 loops=1)
                        Filter: ((posted_at <= '2026-12-28 00:00:00+00'::timestamp with time zone) AND ((kind)::text = 'ORIGINAL'::text))
                        Rows Removed by Filter: 12965
                        Buffers: shared hit=460
                SubPlan 7
                  ->  Seq Scan on finance_ledger_event e_1  (cost=0.00..809.56 rows=15000 width=24) (never executed)
                        Filter: ((kind)::text = 'ORIGINAL'::text)
  CTE filtered
    ->  Subquery Scan on sums  (cost=7564.09..431489.99 rows=11250 width=429) (actual time=65.023..136.063 rows=15000 loops=1)
          Buffers: shared hit=68180
          ->  GroupAggregate  (cost=7564.09..430449.37 rows=11250 width=338) (actual time=65.016..125.071 rows=15000 loops=1)
                Group Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                Buffers: shared hit=68180
                ->  Incremental Sort  (cost=7564.09..8818.07 rows=27995 width=288) (actual time=64.980..85.439 rows=27965 loops=1)
                      Sort Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                      Presorted Key: b.id
                      Full-sort Groups: 859  Sort Method: quicksort  Average Memory: 31kB  Peak Memory: 31kB
                      Buffers: shared hit=32149
                      ->  Merge Left Join  (cost=7564.03..8059.03 rows=27995 width=288) (actual time=64.944..76.254 rows=27965 loops=1)
                            Merge Cond: (b.id = e_2.invoice_id)
                            Buffers: shared hit=32149
                            ->  Sort  (cost=4619.15..4656.69 rows=15016 width=210) (actual time=55.632..57.694 rows=15000 loops=1)
                                  Sort Key: b.id
                                  Sort Method: quicksort  Memory: 2025kB
                                  Buffers: shared hit=31689
                                  ->  Hash Left Join  (cost=3322.93..3577.47 rows=15016 width=210) (actual time=50.039..53.073 rows=15000 loops=1)
                                        Hash Cond: (b.id = l.invoice_id)
                                        Buffers: shared hit=31689
                                        ->  CTE Scan on base b  (cost=0.00..225.00 rows=11250 width=170) (actual time=4.336..4.920 rows=15000 loops=1)
                                              Buffers: shared hit=466
                                        ->  Hash  (cost=3135.23..3135.23 rows=15016 width=56) (actual time=45.680..45.684 rows=15000 loops=1)
                                              Buckets: 16384  Batches: 1  Memory Usage: 1051kB
                                              Buffers: shared hit=31223
                                              ->  Subquery Scan on l  (cost=2797.37..3135.23 rows=15016 width=56) (actual time=39.304..44.377 rows=15000 loops=1)
                                                    Buffers: shared hit=31223
                                                    ->  HashAggregate  (cost=2797.37..2985.07 rows=15016 width=56) (actual time=39.303..43.537 rows=15000 loops=1)
                                                          Group Key: l_1.invoice_id
                                                          Batches: 1  Memory Usage: 6673kB
                                                          Buffers: shared hit=31223
                                                          ->  Hash Join  (cost=365.62..2544.51 rows=33714 width=22) (actual time=21.407..31.360 rows=45000 loops=1)
                                                                Hash Cond: (l_1.invoice_id = b_1.id)
                                                                Buffers: shared hit=31223
                                                                ->  Seq Scan on finance_invoice_line l_1  (cost=0.00..1673.00 rows=45000 width=22) (actual time=0.011..1.992 rows=45000 loops=1)
                                                                      Buffers: shared hit=1223
                                                                ->  Hash  (cost=225.00..225.00 rows=11250 width=16) (actual time=21.377..21.378 rows=15000 loops=1)
                                                                      Buckets: 16384  Batches: 1  Memory Usage: 832kB
                                                                      Buffers: shared hit=30000
                                                                      ->  CTE Scan on base b_1  (cost=0.00..225.00 rows=11250 width=16) (actual time=0.001..19.718 rows=15000 loops=1)
                                                                            Buffers: shared hit=30000
                            ->  Sort  (cost=2944.88..3014.79 rows=27965 width=94) (actual time=9.304..13.093 rows=27965 loops=1)
                                  Sort Key: e_2.invoice_id
                                  Sort Method: quicksort  Memory: 3790kB
                                  Buffers: shared hit=460
                                  ->  Seq Scan on finance_ledger_event e_2  (cost=0.00..879.47 rows=27965 width=94) (actual time=0.021..2.174 rows=27965 loops=1)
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
                  ->  Seq Scan on finance_adjustment a  (cost=0.00..46.00 rows=1500 width=70) (actual time=0.011..0.114 rows=1500 loops=1)
                        Buffers: shared hit=31
  ->  Nested Loop Left Join  (cost=3739.05..3879.72 rows=11250 width=705) (actual time=162.902..166.397 rows=15000 loops=1)
        Buffers: shared hit=68427, temp read=606 written=607
        ->  Nested Loop  (cost=562.56..562.60 rows=1 width=275) (actual time=150.243..150.247 rows=1 loops=1)
              Buffers: shared hit=68427
              ->  CTE Scan on head h  (cost=0.00..0.02 rows=1 width=8) (actual time=0.014..0.015 rows=1 loops=1)
                    Buffers: shared hit=1
              ->  Aggregate  (cost=562.56..562.57 rows=1 width=267) (actual time=150.227..150.229 rows=1 loops=1)
                    Buffers: shared hit=68426
                    InitPlan 13
                      ->  CTE Scan on integrity  (cost=0.00..0.02 rows=1 width=1) (actual time=1.591..1.592 rows=1 loops=1)
                            Buffers: shared hit=246
                    InitPlan 14
                      ->  CTE Scan on integrity integrity_1  (cost=0.00..0.02 rows=1 width=1) (actual time=0.001..0.001 rows=1 loops=1)
                    ->  CTE Scan on filtered  (cost=0.00..225.00 rows=11250 width=187) (actual time=65.025..143.565 rows=15000 loops=1)
                          Buffers: shared hit=68180
        ->  Limit  (cost=3176.49..3204.62 rows=11250 width=429) (actual time=12.626..14.346 rows=15000 loops=1)
              Buffers: temp read=606 written=607
              ->  Sort  (cost=3176.49..3204.62 rows=11250 width=429) (actual time=12.625..13.732 rows=15000 loops=1)
                    Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
                    Sort Method: external sort  Disk: 2424kB
                    Buffers: temp read=606 written=607
                    ->  CTE Scan on filtered filtered_1  (cost=0.00..225.00 rows=11250 width=429) (actual time=0.001..0.786 rows=15000 loops=1)
Settings: jit = 'off'
Planning:
  Buffers: shared hit=42
Planning Time: 1.658 ms
Execution Time: 173.907 ms
```

### EXPLAIN: report read, ALL, historical reference

```text
Sort  (cost=502270.43..502291.43 rows=8400 width=705) (actual time=961.660..962.032 rows=12000 loops=1)
  Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
  Sort Method: quicksort  Memory: 3316kB
  Buffers: shared hit=31617, temp read=467 written=468
  CTE head
    ->  Seq Scan on finance_publication_fence  (cost=0.00..1.01 rows=1 width=8) (actual time=806.834..806.856 rows=1 loops=1)
          Filter: (id = 1)
          Buffers: shared hit=1
  CTE integrity
    ->  Result  (cost=0.76..0.77 rows=1 width=1) (actual time=1.169..1.188 rows=1 loops=1)
          Buffers: shared hit=246
          InitPlan 2
            ->  Nested Loop  (cost=0.29..1893.52 rows=4000 width=0) (actual time=1.165..1.167 rows=0 loops=1)
                  Buffers: shared hit=246
                  ->  Nested Loop  (cost=0.00..583.52 rows=4000 width=16) (actual time=1.157..1.158 rows=0 loops=1)
                        Join Filter: (i.issued_ledger_revision > h_1.committed_revision)
                        Rows Removed by Join Filter: 12000
                        Buffers: shared hit=246
                        ->  CTE Scan on head h_1  (cost=0.00..0.02 rows=1 width=8) (actual time=0.001..0.024 rows=1 loops=1)
                        ->  Seq Scan on finance_invoice i  (cost=0.00..433.50 rows=12000 width=24) (actual time=0.015..0.674 rows=12000 loops=1)
                              Filter: (issued_at <= '2026-11-21 00:00:00+00'::timestamp with time zone)
                              Rows Removed by Filter: 3000
                              Buffers: shared hit=246
                  ->  Index Only Scan using pk_finance_month_result on finance_month_result m  (cost=0.29..0.33 rows=1 width=16) (never executed)
                        Index Cond: (id = i.month_result_id)
                        Heap Fetches: 0
  CTE base
    ->  Hash Join  (cost=523.79..200877.35 rows=8400 width=71) (actual time=17.961..21.416 rows=12000 loops=1)
          Hash Cond: (i_1.month_result_id = m_1.id)
          Buffers: shared hit=856
          ->  Index Scan using ix_finance_invoice_due_cut on finance_invoice i_1  (cost=0.29..200331.78 rows=8400 width=67) (actual time=16.259..18.218 rows=12000 loops=1)
                Index Cond: (issued_ledger_revision <= '75'::bigint)
                Filter: ((ANY ((id = (hashed SubPlan 5).col1) AND (issued_ledger_revision = (hashed SubPlan 5).col2))) OR ((NOT (ANY ((id = (hashed SubPlan 7).col1) AND (issued_ledger_revision = (hashed SubPlan 7).col2)))) AND (issued_at <= '2026-11-21 00:00:00+00'::timestamp with time zone)))
                Buffers: shared hit=670
                SubPlan 5
                  ->  Seq Scan on finance_ledger_event e  (cost=0.00..879.47 rows=11985 width=24) (actual time=13.121..14.484 rows=12000 loops=1)
                        Filter: ((posted_at <= '2026-11-21 00:00:00+00'::timestamp with time zone) AND ((kind)::text = 'ORIGINAL'::text))
                        Rows Removed by Filter: 15965
                        Buffers: shared hit=460
                SubPlan 7
                  ->  Seq Scan on finance_ledger_event e_1  (cost=0.00..809.56 rows=15000 width=24) (never executed)
                        Filter: ((kind)::text = 'ORIGINAL'::text)
          ->  Hash  (cost=336.00..336.00 rows=15000 width=36) (actual time=1.658..1.660 rows=15000 loops=1)
                Buckets: 16384  Batches: 1  Memory Usage: 1125kB
                Buffers: shared hit=186
                ->  Seq Scan on finance_month_result m_1  (cost=0.00..336.00 rows=15000 width=36) (actual time=0.011..0.669 rows=15000 loops=1)
                      Buffers: shared hit=186
  CTE filtered
    ->  Subquery Scan on sums  (cost=5918.50..296960.66 rows=8400 width=429) (actual time=59.843..129.563 rows=12000 loops=1)
          Buffers: shared hit=31370, temp read=467 written=468
          ->  GroupAggregate  (cost=5918.50..296183.66 rows=8400 width=338) (actual time=59.803..122.942 rows=12000 loops=1)
                Group Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                Buffers: shared hit=31370, temp read=467 written=468
                ->  Incremental Sort  (cost=5918.50..6711.02 rows=17873 width=288) (actual time=59.485..72.865 rows=22344 loops=1)
                      Sort Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                      Presorted Key: b.id
                      Full-sort Groups: 687  Sort Method: quicksort  Average Memory: 31kB  Peak Memory: 31kB
                      Buffers: shared hit=2539, temp read=467 written=468
                      ->  Merge Left Join  (cost=5918.46..6222.26 rows=17873 width=288) (actual time=59.189..65.562 rows=22344 loops=1)
                            Merge Cond: (b.id = l.invoice_id)
                            Buffers: shared hit=2539, temp read=467 written=468
                            ->  Sort  (cost=1983.64..2008.64 rows=9998 width=248) (actual time=38.273..39.903 rows=22344 loops=1)
                                  Sort Key: b.id
                                  Sort Method: external merge  Disk: 3736kB
                                  Buffers: shared hit=1316, temp read=467 written=468
                                  ->  Hash Right Join  (cost=273.00..1319.40 rows=9998 width=248) (actual time=24.498..29.698 rows=22344 loops=1)
                                        Hash Cond: (e_2.invoice_id = b.id)
                                        Buffers: shared hit=1316
                                        ->  Seq Scan on finance_ledger_event e_2  (cost=0.00..879.47 rows=17853 width=94) (actual time=0.056..1.582 rows=22344 loops=1)
                                              Filter: ((ledger_revision <= '75'::bigint) AND (posted_at <= '2026-11-21 00:00:00+00'::timestamp with time zone))
                                              Rows Removed by Filter: 5621
                                              Buffers: shared hit=460
                                        ->  Hash  (cost=168.00..168.00 rows=8400 width=170) (actual time=24.407..24.407 rows=12000 loops=1)
                                              Buckets: 16384  Batches: 1  Memory Usage: 1441kB
                                              Buffers: shared hit=856
                                              ->  CTE Scan on base b  (cost=0.00..168.00 rows=8400 width=170) (actual time=17.973..23.692 rows=12000 loops=1)
                                                    Buffers: shared hit=856
                            ->  Sort  (cost=3934.81..3972.35 rows=15016 width=56) (actual time=20.784..22.331 rows=12000 loops=1)
                                  Sort Key: l.invoice_id
                                  Sort Method: quicksort  Memory: 947kB
                                  Buffers: shared hit=1223
                                  ->  Subquery Scan on l  (cost=2555.28..2893.14 rows=15016 width=56) (actual time=15.261..19.011 rows=12000 loops=1)
                                        Buffers: shared hit=1223
                                        ->  HashAggregate  (cost=2555.28..2742.98 rows=15016 width=56) (actual time=15.258..18.430 rows=12000 loops=1)
                                              Group Key: l_1.invoice_id
                                              Batches: 1  Memory Usage: 5393kB
                                              Buffers: shared hit=1223
                                              ->  Hash Join  (cost=273.00..2366.48 rows=25173 width=22) (actual time=1.274..8.882 rows=36000 loops=1)
                                                    Hash Cond: (l_1.invoice_id = b_1.id)
                                                    Buffers: shared hit=1223
                                                    ->  Seq Scan on finance_invoice_line l_1  (cost=0.00..1673.00 rows=45000 width=22) (actual time=0.011..2.083 rows=45000 loops=1)
                                                          Buffers: shared hit=1223
                                                    ->  Hash  (cost=168.00..168.00 rows=8400 width=16) (actual time=1.236..1.237 rows=12000 loops=1)
                                                          Buckets: 16384  Batches: 1  Memory Usage: 691kB
                                                          ->  CTE Scan on base b_1  (cost=0.00..168.00 rows=8400 width=16) (actual time=0.008..0.479 rows=12000 loops=1)
                SubPlan 11
                  ->  Aggregate  (cost=16.63..16.64 rows=1 width=8) (actual time=0.001..0.001 rows=1 loops=12000)
                        Buffers: shared hit=28800
                        ->  Nested Loop Anti Join  (cost=0.56..16.63 rows=1 width=0) (actual time=0.001..0.001 rows=0 loops=12000)
                              Buffers: shared hit=28800
                              ->  Index Scan using uq_finance_adjustment_invoice_correction on finance_adjustment a_1  (cost=0.28..8.30 rows=1 width=54) (actual time=0.000..0.000 rows=0 loops=12000)
                                    Index Cond: (invoice_id = b.id)
                                    Filter: ((ledger_revision <= '75'::bigint) AND (posted_at <= '2026-11-21 00:00:00+00'::timestamp with time zone))
                                    Buffers: shared hit=25200
                              ->  Index Scan using ix_finance_ledger_invoice_cut on finance_ledger_event ae  (cost=0.29..8.32 rows=1 width=54) (actual time=0.001..0.001 rows=1 loops=1200)
                                    Index Cond: ((invoice_id = b.id) AND (ledger_revision = a_1.ledger_revision) AND (posted_at = a_1.posted_at))
                                    Filter: (((kind)::text = 'ADJUSTMENT'::text) AND (source_id = a_1.id) AND (signed_amount = a_1.amount) AND (actor_id = a_1.actor))
                                    Buffers: shared hit=3600
                SubPlan 10
                  ->  Seq Scan on finance_adjustment a  (cost=0.00..46.00 rows=1500 width=70) (actual time=22.598..22.684 rows=1500 loops=1)
                        Buffers: shared hit=31
  ->  Nested Loop Left Join  (cost=1135.58..1240.62 rows=8400 width=705) (actual time=953.990..956.542 rows=12000 loops=1)
        Buffers: shared hit=31617, temp read=467 written=468
        ->  Nested Loop  (cost=420.06..420.10 rows=1 width=275) (actual time=946.721..946.726 rows=1 loops=1)
              Buffers: shared hit=31617, temp read=467 written=468
              ->  CTE Scan on head h  (cost=0.00..0.02 rows=1 width=8) (actual time=806.868..806.870 rows=1 loops=1)
                    Buffers: shared hit=1
              ->  Aggregate  (cost=420.06..420.07 rows=1 width=267) (actual time=139.789..139.791 rows=1 loops=1)
                    Buffers: shared hit=31616, temp read=467 written=468
                    InitPlan 13
                      ->  CTE Scan on integrity  (cost=0.00..0.02 rows=1 width=1) (actual time=1.171..1.173 rows=1 loops=1)
                            Buffers: shared hit=246
                    InitPlan 14
                      ->  CTE Scan on integrity integrity_1  (cost=0.00..0.02 rows=1 width=1) (actual time=0.001..0.001 rows=1 loops=1)
                    ->  CTE Scan on filtered  (cost=0.00..168.00 rows=8400 width=187) (actual time=59.847..135.420 rows=12000 loops=1)
                          Buffers: shared hit=31370, temp read=467 written=468
        ->  Limit  (cost=715.52..736.52 rows=8400 width=429) (actual time=7.203..8.361 rows=12000 loops=1)
              ->  Sort  (cost=715.52..736.52 rows=8400 width=429) (actual time=7.202..7.860 rows=12000 loops=1)
                    Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
                    Sort Method: quicksort  Memory: 3436kB
                    ->  CTE Scan on filtered filtered_1  (cost=0.00..168.00 rows=8400 width=429) (actual time=0.001..0.677 rows=12000 loops=1)
Planning:
  Buffers: shared hit=42
Planning Time: 1.243 ms
JIT:
  Functions: 130
  Options: Inlining true, Optimization true, Expressions true, Deforming true
  Timing: Generation 4.914 ms (Deform 2.063 ms), Inlining 21.601 ms, Optimization 442.819 ms, Emission 378.410 ms, Total 847.744 ms
Execution Time: 967.833 ms
```

### EXPLAIN: ordinary page, limit 100

```text
Sort  (cost=685083.91..685084.16 rows=101 width=705) (actual time=814.105..814.126 rows=101 loops=1)
  Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
  Sort Method: quicksort  Memory: 49kB
  Buffers: shared hit=68427
  CTE head
    ->  Seq Scan on finance_publication_fence  (cost=0.00..1.01 rows=1 width=8) (actual time=652.233..652.235 rows=1 loops=1)
          Filter: (id = 1)
          Buffers: shared hit=1
  CTE integrity
    ->  Result  (cost=0.73..0.74 rows=1 width=1) (actual time=1.060..1.062 rows=1 loops=1)
          Buffers: shared hit=246
          InitPlan 2
            ->  Nested Loop  (cost=0.29..2233.52 rows=5000 width=0) (actual time=1.056..1.058 rows=0 loops=1)
                  Buffers: shared hit=246
                  ->  Nested Loop  (cost=0.00..621.02 rows=5000 width=16) (actual time=1.056..1.056 rows=0 loops=1)
                        Join Filter: (i.issued_ledger_revision > h_1.committed_revision)
                        Rows Removed by Join Filter: 15000
                        Buffers: shared hit=246
                        ->  CTE Scan on head h_1  (cost=0.00..0.02 rows=1 width=8) (actual time=0.000..0.002 rows=1 loops=1)
                        ->  Seq Scan on finance_invoice i  (cost=0.00..433.50 rows=15000 width=24) (actual time=0.016..0.625 rows=15000 loops=1)
                              Filter: (issued_at <= '2026-12-28 00:00:00+00'::timestamp with time zone)
                              Buffers: shared hit=246
                  ->  Index Only Scan using pk_finance_month_result on finance_month_result m  (cost=0.29..0.32 rows=1 width=16) (never executed)
                        Index Cond: (id = i.month_result_id)
                        Heap Fetches: 0
  CTE base
    ->  Merge Join  (cost=0.57..252369.16 rows=11250 width=71) (actual time=13.117..26.821 rows=15000 loops=1)
          Merge Cond: (m_1.id = i_1.month_result_id)
          Buffers: shared hit=30466
          ->  Index Scan using pk_finance_month_result on finance_month_result m_1  (cost=0.29..1269.27 rows=15000 width=36) (actual time=0.016..4.335 rows=15000 loops=1)
                Buffers: shared hit=14993
          ->  Index Scan using uq_finance_invoice_result on finance_invoice i_1  (cost=0.29..250921.77 rows=11250 width=67) (actual time=13.092..20.031 rows=15000 loops=1)
                Filter: ((issued_ledger_revision <= '94'::bigint) AND ((ANY ((id = (hashed SubPlan 5).col1) AND (issued_ledger_revision = (hashed SubPlan 5).col2))) OR ((NOT (ANY ((id = (hashed SubPlan 7).col1) AND (issued_ledger_revision = (hashed SubPlan 7).col2)))) AND (issued_at <= '2026-12-28 00:00:00+00'::timestamp with time zone))))
                Buffers: shared hit=15473
                SubPlan 5
                  ->  Seq Scan on finance_ledger_event e  (cost=0.00..879.47 rows=15000 width=24) (actual time=9.533..10.915 rows=15000 loops=1)
                        Filter: ((posted_at <= '2026-12-28 00:00:00+00'::timestamp with time zone) AND ((kind)::text = 'ORIGINAL'::text))
                        Rows Removed by Filter: 12965
                        Buffers: shared hit=460
                SubPlan 7
                  ->  Seq Scan on finance_ledger_event e_1  (cost=0.00..809.56 rows=15000 width=24) (never executed)
                        Filter: ((kind)::text = 'ORIGINAL'::text)
  CTE filtered
    ->  Subquery Scan on sums  (cost=7564.09..431489.99 rows=11250 width=429) (actual time=67.488..147.026 rows=15000 loops=1)
          Buffers: shared hit=68180
          ->  GroupAggregate  (cost=7564.09..430449.37 rows=11250 width=338) (actual time=67.481..138.581 rows=15000 loops=1)
                Group Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                Buffers: shared hit=68180
                ->  Incremental Sort  (cost=7564.09..8818.07 rows=27995 width=288) (actual time=67.438..86.068 rows=27965 loops=1)
                      Sort Key: b.id, b.invoice_reference, b.student_account_id, b.billing_month, b.due_date, b.original_total, b.issued_ledger_revision
                      Presorted Key: b.id
                      Full-sort Groups: 859  Sort Method: quicksort  Average Memory: 31kB  Peak Memory: 31kB
                      Buffers: shared hit=32149
                      ->  Merge Left Join  (cost=7564.03..8059.03 rows=27995 width=288) (actual time=67.393..76.936 rows=27965 loops=1)
                            Merge Cond: (b.id = e_2.invoice_id)
                            Buffers: shared hit=32149
                            ->  Sort  (cost=4619.15..4656.69 rows=15016 width=210) (actual time=57.579..59.423 rows=15000 loops=1)
                                  Sort Key: b.id
                                  Sort Method: quicksort  Memory: 2025kB
                                  Buffers: shared hit=31689
                                  ->  Hash Left Join  (cost=3322.93..3577.47 rows=15016 width=210) (actual time=52.524..55.088 rows=15000 loops=1)
                                        Hash Cond: (b.id = l.invoice_id)
                                        Buffers: shared hit=31689
                                        ->  CTE Scan on base b  (cost=0.00..225.00 rows=11250 width=170) (actual time=13.119..13.758 rows=15000 loops=1)
                                              Buffers: shared hit=466
                                        ->  Hash  (cost=3135.23..3135.23 rows=15016 width=56) (actual time=39.365..39.368 rows=15000 loops=1)
                                              Buckets: 16384  Batches: 1  Memory Usage: 1051kB
                                              Buffers: shared hit=31223
                                              ->  Subquery Scan on l  (cost=2797.37..3135.23 rows=15016 width=56) (actual time=33.769..38.102 rows=15000 loops=1)
                                                    Buffers: shared hit=31223
                                                    ->  HashAggregate  (cost=2797.37..2985.07 rows=15016 width=56) (actual time=33.766..37.334 rows=15000 loops=1)
                                                          Group Key: l_1.invoice_id
                                                          Batches: 1  Memory Usage: 6673kB
                                                          Buffers: shared hit=31223
                                                          ->  Hash Join  (cost=365.62..2544.51 rows=33714 width=22) (actual time=19.022..26.943 rows=45000 loops=1)
                                                                Hash Cond: (l_1.invoice_id = b_1.id)
                                                                Buffers: shared hit=31223
                                                                ->  Seq Scan on finance_invoice_line l_1  (cost=0.00..1673.00 rows=45000 width=22) (actual time=0.009..1.976 rows=45000 loops=1)
                                                                      Buffers: shared hit=1223
                                                                ->  Hash  (cost=225.00..225.00 rows=11250 width=16) (actual time=18.961..18.962 rows=15000 loops=1)
                                                                      Buckets: 16384  Batches: 1  Memory Usage: 832kB
                                                                      Buffers: shared hit=30000
                                                                      ->  CTE Scan on base b_1  (cost=0.00..225.00 rows=11250 width=16) (actual time=0.003..17.555 rows=15000 loops=1)
                                                                            Buffers: shared hit=30000
                            ->  Sort  (cost=2944.88..3014.79 rows=27965 width=94) (actual time=9.758..13.309 rows=27965 loops=1)
                                  Sort Key: e_2.invoice_id
                                  Sort Method: quicksort  Memory: 3790kB
                                  Buffers: shared hit=460
                                  ->  Seq Scan on finance_ledger_event e_2  (cost=0.00..879.47 rows=27965 width=94) (actual time=0.022..1.644 rows=27965 loops=1)
                                        Filter: ((ledger_revision <= '94'::bigint) AND (posted_at <= '2026-12-28 00:00:00+00'::timestamp with time zone))
                                        Buffers: shared hit=460
                SubPlan 11
                  ->  Aggregate  (cost=16.63..16.64 rows=1 width=8) (actual time=0.001..0.001 rows=1 loops=15000)
                        Buffers: shared hit=36000
                        ->  Nested Loop Anti Join  (cost=0.56..16.63 rows=1 width=0) (actual time=0.001..0.001 rows=0 loops=15000)
                              Buffers: shared hit=36000
                              ->  Index Scan using uq_finance_adjustment_invoice_correction on finance_adjustment a_1  (cost=0.28..8.30 rows=1 width=54) (actual time=0.000..0.000 rows=0 loops=15000)
                                    Index Cond: (invoice_id = b.id)
                                    Filter: ((ledger_revision <= '94'::bigint) AND (posted_at <= '2026-12-28 00:00:00+00'::timestamp with time zone))
                                    Buffers: shared hit=31500
                              ->  Index Scan using ix_finance_ledger_invoice_cut on finance_ledger_event ae  (cost=0.29..8.32 rows=1 width=54) (actual time=0.001..0.001 rows=1 loops=1500)
                                    Index Cond: ((invoice_id = b.id) AND (ledger_revision = a_1.ledger_revision) AND (posted_at = a_1.posted_at))
                                    Filter: (((kind)::text = 'ADJUSTMENT'::text) AND (source_id = a_1.id) AND (signed_amount = a_1.amount) AND (actor_id = a_1.actor))
                                    Buffers: shared hit=4500
                SubPlan 10
                  ->  Seq Scan on finance_adjustment a  (cost=0.00..46.00 rows=1500 width=70) (actual time=18.646..18.735 rows=1500 loops=1)
                        Buffers: shared hit=31
  ->  Nested Loop Left Join  (cost=1218.33..1219.64 rows=101 width=705) (actual time=814.036..814.058 rows=101 loops=1)
        Buffers: shared hit=68427
        ->  Nested Loop  (cost=562.56..562.60 rows=1 width=275) (actual time=812.365..812.370 rows=1 loops=1)
              Buffers: shared hit=68427
              ->  CTE Scan on head h  (cost=0.00..0.02 rows=1 width=8) (actual time=652.238..652.239 rows=1 loops=1)
                    Buffers: shared hit=1
              ->  Aggregate  (cost=562.56..562.57 rows=1 width=267) (actual time=160.118..160.120 rows=1 loops=1)
                    Buffers: shared hit=68426
                    InitPlan 13
                      ->  CTE Scan on integrity  (cost=0.00..0.02 rows=1 width=1) (actual time=1.062..1.062 rows=1 loops=1)
                            Buffers: shared hit=246
                    InitPlan 14
                      ->  CTE Scan on integrity integrity_1  (cost=0.00..0.02 rows=1 width=1) (actual time=0.000..0.001 rows=1 loops=1)
                    ->  CTE Scan on filtered  (cost=0.00..225.00 rows=11250 width=187) (actual time=67.490..155.073 rows=15000 loops=1)
                          Buffers: shared hit=68180
        ->  Limit  (cost=655.77..656.03 rows=101 width=429) (actual time=1.644..1.652 rows=101 loops=1)
              ->  Sort  (cost=655.77..683.90 rows=11250 width=429) (actual time=1.642..1.646 rows=101 loops=1)
                    Sort Key: filtered_1.billing_month, filtered_1.student_account_id, filtered_1.id
                    Sort Method: top-N heapsort  Memory: 67kB
                    ->  CTE Scan on filtered filtered_1  (cost=0.00..225.00 rows=11250 width=429) (actual time=0.001..0.726 rows=15000 loops=1)
Planning:
  Buffers: shared hit=42
Planning Time: 1.256 ms
JIT:
  Functions: 125
  Options: Inlining true, Optimization true, Expressions true, Deforming true
  Timing: Generation 3.858 ms (Deform 1.627 ms), Inlining 22.161 ms, Optimization 377.881 ms, Emission 280.536 ms, Total 684.436 ms
Execution Time: 818.593 ms
```

## Run 2

## PostedBalanceQuery 15k benchmark

### Environment

- Commit: 3c7ccd4d2aad22b8d6659e9a83072ea05769f6c2
- Run at (UTC): 2026-12-30T04:57:18.483887500Z
- PostgreSQL: PostgreSQL 17.12 (Debian 17.12-1.pgdg13+1) on x86_64-pc-linux-gnu, compiled by gcc (Debian 14.2.0-19) 14.2.0, 64-bit
- SHOW shared_buffers: 128MB
- SHOW work_mem: 4MB
- SHOW effective_cache_size: 4GB
- SHOW jit: on
- SHOW max_parallel_workers_per_gather: 2
- SHOW random_page_cost: 4
- SHOW fsync: off
- SHOW max_connections: 300
- Container CPUs (nproc): 4
- Container memory: MemTotal:        8133872 kB
- JVM: OpenJDK 64-Bit Server VM 25.0.3
- JVM processors / max heap: 12 / 4018 MiB
- Host OS: Windows 11 10.0 amd64
- Fixture load (ms, incl. ANALYZE + CHECKPOINT): 26259
- Publications: 94
- Ledger postings by kind: {ORIGINAL=15000, ADJUSTMENT=1500, RECEIPT=11019, REVERSAL=446}
- Receipt plans per invoice: {LATE=1103, UNPAID=3765, FULL=6622, OVERPAID=731, REVERSED=446, PARTIAL=2333}
- Adjustment rows: 1500
- Invoice lines: 45000
- Historical reference: BalanceReference[asOf=2026-11-21T00:00:00Z, ledgerRevision=75, contractVersion=v1]
- Current reference: BalanceReference[asOf=2026-12-28T00:00:00Z, ledgerRevision=94, contractVersion=v1]
- Database: db_f0d98215abe545ab85fda152268ca71d
- Table finance_adjustment: 1500 rows, 480 kB
- Table finance_invoice: 15000 rows, 3928 kB
- Table finance_invoice_line: 45000 rows, 13 MB
- Table finance_ledger_event: 27965 rows, 9216 kB
- Table finance_month_result: 15000 rows, 2968 kB

### Timings (ms; 5 warm-ups, 20 samples; p95 = sample 19 of 20)

| Case | Rows | Cold (first call) | min | p50 | p95 | max |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Report read, ALL, current reference | 15000 | 343.9 | 191.7 | 205.5 | 228.0 | 249.9 |
| Report read, ALL, jit=off | 15000 | - | 198.1 | 205.4 | 231.8 | 240.6 |
| Report read, OUTSTANDING | 6760 | - | 133.3 | 139.9 | 159.8 | 160.7 |
| Report read, one billing month | 3000 | - | 50.7 | 56.1 | 63.3 | 69.5 |
| Report read, ALL, historical reference | 12000 | - | 154.0 | 161.3 | 179.8 | 184.0 |
| Ordinary page, limit 100, whole-filter totals | 100 | - | 118.0 | 122.6 | 135.2 | 151.7 |
| Reminder dueOn page, limit 100 | 100 | - | 30.8 | 33.9 | 36.8 | 37.1 |
| A debt report, ALL (capture + read + Java mapping) | 15000 | - | 225.8 | 240.1 | 275.5 | 293.5 |

Read while a publisher held the fence and an uncommitted receipt: 254.2 ms (not blocked, receipt invisible)


## Run 3

## PostedBalanceQuery 15k benchmark

### Environment

- Commit: 3c7ccd4d2aad22b8d6659e9a83072ea05769f6c2
- Run at (UTC): 2026-12-30T04:58:37.019797400Z
- PostgreSQL: PostgreSQL 17.12 (Debian 17.12-1.pgdg13+1) on x86_64-pc-linux-gnu, compiled by gcc (Debian 14.2.0-19) 14.2.0, 64-bit
- SHOW shared_buffers: 128MB
- SHOW work_mem: 4MB
- SHOW effective_cache_size: 4GB
- SHOW jit: on
- SHOW max_parallel_workers_per_gather: 2
- SHOW random_page_cost: 4
- SHOW fsync: off
- SHOW max_connections: 300
- Container CPUs (nproc): 4
- Container memory: MemTotal:        8133872 kB
- JVM: OpenJDK 64-Bit Server VM 25.0.3
- JVM processors / max heap: 12 / 4018 MiB
- Host OS: Windows 11 10.0 amd64
- Fixture load (ms, incl. ANALYZE + CHECKPOINT): 25151
- Publications: 94
- Ledger postings by kind: {ORIGINAL=15000, ADJUSTMENT=1500, RECEIPT=11019, REVERSAL=446}
- Receipt plans per invoice: {LATE=1103, UNPAID=3765, FULL=6622, OVERPAID=731, REVERSED=446, PARTIAL=2333}
- Adjustment rows: 1500
- Invoice lines: 45000
- Historical reference: BalanceReference[asOf=2026-11-21T00:00:00Z, ledgerRevision=75, contractVersion=v1]
- Current reference: BalanceReference[asOf=2026-12-28T00:00:00Z, ledgerRevision=94, contractVersion=v1]
- Database: db_b51ff89d20d2486cb1523e7732c2ea02
- Table finance_adjustment: 1500 rows, 472 kB
- Table finance_invoice: 15000 rows, 3920 kB
- Table finance_invoice_line: 45000 rows, 13 MB
- Table finance_ledger_event: 27965 rows, 9200 kB
- Table finance_month_result: 15000 rows, 2952 kB

### Timings (ms; 5 warm-ups, 20 samples; p95 = sample 19 of 20)

| Case | Rows | Cold (first call) | min | p50 | p95 | max |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Report read, ALL, current reference | 15000 | 344.0 | 193.4 | 202.8 | 231.6 | 330.4 |
| Report read, ALL, jit=off | 15000 | - | 190.1 | 207.2 | 221.3 | 224.7 |
| Report read, OUTSTANDING | 6760 | - | 139.4 | 149.2 | 189.5 | 192.0 |
| Report read, one billing month | 3000 | - | 50.2 | 57.7 | 62.0 | 63.4 |
| Report read, ALL, historical reference | 12000 | - | 156.3 | 171.0 | 202.9 | 241.7 |
| Ordinary page, limit 100, whole-filter totals | 100 | - | 120.4 | 127.2 | 147.7 | 154.8 |
| Reminder dueOn page, limit 100 | 100 | - | 30.5 | 31.6 | 37.5 | 41.8 |
| A debt report, ALL (capture + read + Java mapping) | 15000 | - | 231.6 | 242.2 | 265.6 | 287.5 |

Read while a publisher held the fence and an uncommitted receipt: 219.1 ms (not blocked, receipt invisible)

