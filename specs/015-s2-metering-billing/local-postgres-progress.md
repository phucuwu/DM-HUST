# Local PostgreSQL verification progress

Docker Desktop Linux engine 29.10.1 and PostgreSQL 17 Testcontainers are operational. The first Finance integration invocation completed 76 tests with 3 errors in the untracked `FinanceWorkflowsAndContractsIT` draft; the other 73 tests passed. The three failures were real fixture/admission defects: nonexistent `user_role`, an `APPROVED` student without required review metadata, and unstructured replacement evidence. Further focused execution exposed nonexistent `active` column and a reopen Clock preceding its correction origin.

After fixing those test inputs to match real schema and strict evidence/time requirements, the focused rerun of `FinanceWorkflowsAndContractsIT` reports 3 tests, 0 failures, 0 errors and 0 skips, with Maven BUILD SUCCESS. The parent PowerShell command reported exit 1 despite Maven success; inspect the JUnit and failsafe summary rather than asserting the shell wrapper passed. The focused run does not replace a new complete backend verification.

These results include uncommitted application/adapter drafts. They do not prove those drafts satisfy all ACs, have approved producer contracts or are ready to expose through HTTP. Full replacement protected-charge effects, authoritative issue source admission and real cross-owner delivery remain unresolved. Original AC statuses and GitHub CI gates remain unchanged.
