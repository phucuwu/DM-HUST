# Current delivery gaps at 8e0c800e

This inventory distinguishes unfinished C work from missing producer delivery. It does not approve contracts or change AC lifecycle statuses.

| Work | Current evidence | Next action / owner |
| --- | --- | --- |
| Authoritative source admission before original issuance | `ManageBillingBatchHandler` is an untracked draft accepting `IssueCandidate.complete`, totals and lines. `ReadMonthlyRentHandler` calls `ResidencyFactsPort` and `EffectiveHousingFactsPort`; no production implementation of either port exists in the current tree. | C must build admitted calculation and fresh revision checks under the agreed guards. D and the housing contract owner must deliver reviewed real snapshots before runtime integration; do not accept client totals as authoritative or wire default adapters. |
| Whole-room utility calculation and resident allocation | Pure policies exist; the draft issuance command does not derive its lines from verified monthly readings, tariff segments and complete occupancy. | C owns calculation orchestration and source checks; actual occupancy snapshot delivery depends on D. This is unfinished C work as well as an integration dependency. |
| Replacement command | Retained evidence decoder is committed; compound command and tests remain worktree drafts. | C must prove protected-result effects, lock ordering, current revisions, boundary-reading conflicts, rollback and concurrent commands before committing the full workflow. |
| Linked corrections and adjustments | Draft application handlers remain untracked. Focused persistence and policies already exist. | C must connect actual source correction to affected charges and preserve original invoices, due dates and historical cuts. F16 receipt integration remains a separate dependency. |
| HTTP delivery | Proposed feature HTTP/OpenAPI contracts exist; no Finance API package is shipped. Identity permission contracts exist, but actual cookie/CSRF, row scope and error mapping have not been proven for Finance routes. | C owns controllers and HTTP tests for reviewed contracts; consumer review remains required before exposing unreviewed contracts. |
| PostgreSQL and global CI evidence | GitHub run 49001874321, job 150720315053 did not start. Annotation: account payments failed or spending limit must increase. | Repository/account owner restores GitHub Actions billing capacity; rerun the exact current SHA and inspect JUnit. Local passes do not complete this gate. |

The replay fingerprint draft now includes invoice reference and complete line content, with local regression checks for changed reference and changed exact basis at unchanged total. This improves replay correctness but does not resolve source admission and is not a shipped issuance endpoint.
