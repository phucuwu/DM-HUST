# S2-F15 P06 gate: concrete design supplied, external delivery/review unclaimed

The user has authorized C to choose and apply concrete engineering solutions. [engineering-resolutions.md](engineering-resolutions.md) answers all63 questions; [contracts/validation-limits.json](contracts/validation-limits.json), full OpenAPI/HTTP handoff, [data-model.md](data-model.md) and [contracts/external-handoff.md](contracts/external-handoff.md) contain exact inputs/outputs/limits/ownership/locks/schema. Do not repeat missing-choice questions already answered there.

## Current disposition

| Area | Design resolution | External condition |
| --- | --- | --- |
| R01 | exact18,6 readings/rates,28,0 money, rational intermediates, overlap hold, UUID-byte ties | E03 technical/consumer review, G6 where DB |
| R02 | CSV UTF8,5MiB/50000 vs500, private raw streamed evidence, S3 port and holds | E04 actual durable private storage, E03 wire review |
| R03 | assignment-specific tariffs/history/amendment, half-open guarded meter intervals, correction resubmission | E02 real room verification, E03 ownership/adoption |
| R04 | offered v1 real-source contracts, unavailable/complete-empty explicit | E02 actual adapters/versions, no fakes |
| R05 | complete global order, sorted upsert guards,5s/25s/2retries, requestId, max250 and stale conflict | E02/E03 all competing writers adopt, race proof NOT TESTED |
| R06 | committed revision+asOf FinancialReference, shared last-tier fence, exact same reference for consumers | E03 temporal semantics review; not physical commit-time claim |
| R07 | trusted minimal D context, all-month coverage/fresh shared guard, changed-result event after correction | E02/E03 D actual contract/state ownership; no C D-state transition |
| R08 | exact typed revision/support/ledger/outcome/reference tables, correction→many invoices once each, retained source dependencies | E01 G6/master coordination, E03 retention owner review, E04 storage |
| R09 | full route/schema/permission/error catalog; no global503 rewrite/new CORS header | E03 actual lead/A/consumer freeze and shared catalog implementation |
| R10 | exact external action/patch recipes and admission sequence | E01 actual checker/source/registry/canonical gate/human lock, not agent blessing |

AN04/05 task ordering and AN06/07 DTO holes remain addressed in design; AN11 regex corrected. New AN12 discovered: globally unique sourceCorrection identity on adjustments would prevent one room correction reaching multiple invoices; replaced with unique(invoice_id,source_correction_identity), source origin identity unique only in source-correction table. Required three-invoice retry test in T023/T024. No actual test execution or human closure fabricated.

## Gate verdict

GO for the completed C-owned design/refinement and reviewable handoff, not permission to bypass constitution. Implementation admission of affected ACs remains BLOCKED on real E01–E04 and required ready/accepted slice. Zero ready ACs asserted; 5draft/45blocked retained. G5 artifact completeness is supplied, semantic acceptance separate. G7/G8 runtime/CI NOT TESTED. Source-lock/checker/catalog/master/CI/frontend and original sources/specs001–011 unchanged. User instructions settle C engineering choices; they cannot create absent producer code/storage or sign other people's reviews.

Selected order after applicable admission: US001–003 → real-producer rent/share calculation → atomic issue → adjustments/F16 balance → clearance/A consumers. Missing upstream means block dependent path, never production fake/default-zero. No Java/migration code before admission; no direct edits to another owner internals. Canonical diagram/gate reviews and previous visual limitations remain recorded, not auto-closed by this feature-local gate.

### Independent meter/import/tariff slice boundary

US001–003 do not need fake D residency or historical housing adapters. For a meter assignment, Finance is dormitory-wide; the approved new finance-owned FK to existing room validates room identity, mapped to safe NOT_FOUND on missing target, without a direct foreign table/repository query. Actor permission is checked first. Housing metadata/catalog can remain its existing approved read API; C does not duplicate it. Historical room/type/rent/residency input ports are needed for US004 onward, not invented as a universal prerequisite for reading acceptance. Cross-module FK/G6 review is still E01/E03; no applied schema or foreign internals changed. E02 actual all-writer/source contracts continue to block dependent calculation/issue/clearance paths, not unrelated local arithmetic or accepted meter-only work.
