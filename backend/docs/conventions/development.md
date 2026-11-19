# Development conventions

## Feature workflow

1. Identify the BA process and rule IDs, authorization requirements, and unresolved decisions for the requested use case.
2. Add the smallest meaningful tests for behavior and failure cases. For bug fixes, first reproduce the failure. Empty type declarations may precede the first failing test when compilation requires them.
3. Implement the use case within its module. Keep rules in the domain and transaction coordination in the application layer.
4. Add append-only Liquibase changesets and PostgreSQL integration tests when storage changes.
5. Update the feature's `docs/<module>/<feature>.business.md` and `.technical.md` in the same PR. The business file describes actors, rules, and outcomes; the technical file describes routes, permission checks, migrations, concurrency, and verification. Create these files when a feature exists.
6. Run the checks below and report the actual results.

## Coding and API rules

Use constructor injection and small focused types. Inject `Clock` for time-dependent behavior. Store timestamps consistently in UTC and use an explicitly chosen business timezone for billing dates. The billing timezone itself remains an open project decision.

Java formatting is enforced by Spotless using Google Java Format. Run `./mvnw spotless:apply` before review; `test` and `verify` check formatting. The hook is optional and checks formatting only, leaving staged and unstaged changes untouched.

Use the supplied [API specification](api-specification.md) for status codes, validation, and pagination. This project's draft uses 400 for invalid input. Do not import the reference project's 422 convention. Collections use zero-based pages, default size 20, maximum 100, whitelisted sort properties, and a stable unique tie-breaker. Query pagination in PostgreSQL.

Keep machine-readable error codes stable. Messages must not expose SQL, stack traces, credentials, or tokens. Apply operation permissions and resource ownership checks as well as HTTP authentication. System Administrator is not an implicit superuser for housing or finance operations.

## Tests and checks

`*Test` classes run with Surefire during `test`. Architecture tests use this suffix too. `*IT` classes run with Failsafe during `verify`, against Testcontainers PostgreSQL rather than H2. Both runners fail when they find no tests. Docker unavailability fails integration verification.

Use fast unit tests for domain transitions and calculations. Use HTTP/security tests for request contracts and permissions. Use PostgreSQL tests for constraints, queries, migrations, and concurrent writes. Run affected tests during iteration, then `./mvnw verify` before handoff. Record any check that could not run; a skip is not a pass.

## Git and review

Use branches such as `feat/<issue-or-short-topic>`, `fix/<issue-or-short-topic>`, or `docs/<topic>`. Use Conventional Commit subjects such as `feat(room): enforce room number uniqueness`, with one logical change per commit. Explain why in the body when it is not obvious.

Keep PRs small and include rule IDs and test evidence. Use the PR template. Configure the GitHub `verify` job as a required check in branch protection when the repository owner sets up repository settings. That server-side policy is not enforced by files alone.

Optional local formatting check hook:

```sh
cd "$(git rev-parse --show-toplevel)"
chmod +x .githooks/pre-commit backend/mvnw  # POSIX only
git config core.hooksPath .githooks
```

The hook checks the working tree's Java formatting and never formats or re-stages files automatically. It may therefore report an unstaged formatting problem too.
