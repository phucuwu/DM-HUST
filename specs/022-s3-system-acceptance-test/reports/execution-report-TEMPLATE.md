# Test execution report: how to produce it

The execution report is generated, not hand-written, so its counts can be reproduced (AC-S3-F22-002-01). Run `qa/report/pass_rate.py` as `qa/README.md` "Execution report" shows. It writes `execution-report-<date>.md` in this folder with the sections of [contracts/reports.md](../contracts/reports.md):

1. Run
2. CI precondition
3. Release scope and known gaps
4. Counts and pass rate
5. Verdict
6. Failures and blocks with their defect links
7. Benchmarks
8. 2.09 evidence
9. Prepared by / reviewed by

The script stops when a FAIL has no defect link (AC-S3-F22-002-04). It never decides who reviews the report: a human other than the preparer fills in section 9.
