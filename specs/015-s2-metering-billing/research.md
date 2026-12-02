# S2-F15 selected engineering decisions and actual external dependencies — P06

Actual current user authorization and all63 concrete answers: [engineering-resolutions.md](engineering-resolutions.md), recorded2026-12-03 Asia/Saigon. Earlier P03/P05 research is retained in Git/decision records; do not ask the same selection questions again. No Java/library/version upgrade is proposed. These are chosen technical values, not invented BRs or external reviewer signatures.

| Topic | Selected technical design | Actual remaining action |
| --- | --- | --- |
| Ownership | one finance module/F15+F16, consumer-owned input ports, no foreign SQL/cycles | E02 actual owner adapters, E03 consumer/global adoption |
| Time | injected Clock, UTC microseconds, Vietnam month/day boundaries, half-open sources, no default-zero | E02 real historical source, E03 exact reference semantics |
| Money | input18,6/output28,0, rational basis, half-up/largest remainder, unsigned UUID-byte comparator | E03 review/G6, actual tests later |
| Files | raw UTF8 CSV5MiB/50000 vs manual500 with full-source equality; bounded paginated row report | E04 actual private S3, E03 wire review |
| Meter/tariff | one room/utility meter, guarded interval history, assignment-specific tariff, append-only amendments/corrections | E02 room facts/guards, E03 schema/adoption |
| Issuance |250 max, explicit stale conflict, requestId, same-transaction all-new results/outcomes, retain old | E02 all writers, E03 contract acceptance; real race tests NOT RUN |
| Correction | immutable origin UUID, UNIQUE(invoice,sourceCorrection), many-invoice fanout exactly once | real T023/T024 tests; E03 |
| Reference | FinancialReference(asOf,committed cut) with last-tier fence and retained ID; not physical commit-wall-clock guarantee | E03 explicit temporal consumer review |
| Clearance | minimal trusted D projection, all-month completeness and synchronous student guard check; C emits changed result, no D state transition | E02 actual D, D-owned post-clearance workflow outside C |
| Schema | typed append-only revisions, support/guard/evidence, ledger/outcome/reference; deferred current-pointer FKs | E01 G6/master, E03 review; DB tests NOT RUN |
| Retention | NOT-Q04 policy, chosen Jan–Dec calendar default, dependency holds/no F15 deletion, private archive | E03 Finance/operator policy fit, E04 provision/backups |
| HTTP/security | full34-operation candidate, no503/shared ErrorKind or new CORS header, ActiveFinance/noAdmininheritance | E03 actual A catalog/consumer freeze |
| Source/trace | assigned IDs/source refs/statuses retained, exact shared-checker patch recipe, no lock command | E01 actual coordinated tooling/source/registry/canonical gate |

All C-owned choice holes have concrete answers; actual delivery/provisioning and mandatory review are not facts that can be invented. Named actual assignee/SHA/date remain with E01–E04 owners. See contracts/external-handoff.md for each handoff's exact inputs/outputs/transaction/failure/authorization/tests. No production fake/unavailable-to-zero source or frontend deliverable.
