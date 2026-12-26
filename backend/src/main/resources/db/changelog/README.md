# Database migrations

Liquibase is the only tool that creates or changes the schema. Hibernate only validates it (`spring.jpa.hibernate.ddl-auto: validate`, checked by `RepositoryHygieneTest`). Constitution Principle V; US-S1-F01-007.

## Rules

- **Append only.** Never edit or delete an applied changeset. Liquibase stores a checksum for each one, so an edit stops startup with a `ValidationFailedException` (`MigrationIT`). Fix a mistake with a new changeset.
- **Layout.** `db.changelog-master.xml` includes `platform/` in file-name order. Business modules add their own folders, included after `platform/`. A folder whose tables reference another module's tables is included after that module: identity, student, housing, application, accommodation, `finance/` (2.06, record 22 C-3, `backend/docs/reviews/sprint2/22-approval-record-s2-f17.md`), and `notification/` (2.08) last, because it reads every producer module (Sprint 2 decision L-10, `backend/docs/reviews/sprint2/01-approval-record-s2-f05.md`). A database created before Finance was included gets the Finance changesets after its notification ones; the history keeps the order changesets were applied in.
- **One change per changeset.** Each changeset runs in its own transaction, so a failure leaves nothing half-applied and nothing recorded (`MigrationIT`, the halfway case).
- **No sample data in the default run.** Data for demonstrations, if ever needed, goes in changesets with `context="sample"`. No profile enables that context by default (AC-S1-F01-007-05).
- **Re-check before writing.** Before the first changeset of an area, re-check the entities against ERD v1 and the sources (Constitution V, gate G6).

## Concurrent first start

When two instances start together on an **empty** database, both may try to create Liquibase's lock table, and one may stop with a duplicate-key error. No changeset is ever applied twice, and the stopped instance starts normally on retry (`MigrationIT`). Deployments start a single instance first.
