# Auth Java skeletons

Status: structural stubs only. No Auth business process is implemented or registered as a Spring bean. Existing bootstrap security still denies business access.

The skeletons follow the [complete corrected Auth specification](../ba/Business%20Process%20Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.3.md) and the [confirmed repository decisions](../ba/README.md). The archived truncated overview is not the source for this work.

The Java root is `src/main/java/vn/edu/hust/dmhust/modules/auth/`. Explicit `Stub` names identify unfinished classes. Their Javadocs list process IDs, rule IDs, and implementation tasks. The classes have no business methods, no placeholder success responses, and no Spring/MVC annotations. Method signatures, DTOs, and ports must be defined with the first behavioral tests.

## Process coverage

Each service below is in `application/`.

| BA process or supporting policy | Java skeleton |
| --- | --- |
| PR-AUTH-01, registered-user Google sign-in | `LoginStubService.java` |
| PR-AUTH-02, logout of the current DMS session | `LogoutStubService.java` |
| PR-AUTH-03, administrator provisioning of Staff | `ProvisionStaffAccountStubService.java` |
| PR-AUTH-04, account deactivation | `DeactivateAccountStubService.java` |
| PR-AUTH-05, account reactivation | `ReactivateAccountStubService.java` |
| PR-AUTH-06, role assignment and revocation | `ManageAccountRolesStubService.java` |
| PR-AUTH-07, controlled initial administrator provisioning | `ProvisionInitialAdministratorStubService.java` |
| PR-AUTH-08, manual Student account creation | `ProvisionStudentAccountStubService.java` |
| PR-AUTH-08, CSV/XLSX Student import | `ImportStudentAccountsStubService.java` |
| PR-AUTH-02 and cross-process inactivity/invalidation rules | `ManageDmsSessionsStubService.java` |
| PR-AUTH-08, retained import results and paginated errors | `QueryStudentImportHistoryStubService.java` |
| PR-AUTH-08, 90-day error-detail retention | `PurgeExpiredImportErrorsStubService.java` |

Student Profile Management operations are outside this skeleton's scope. The Auth source records some profile access rules but explicitly defers their detailed workflows to a separate specification.

## Domain vocabulary and reserved contracts

`domain/AccountClassification.java`, `AccountStatus.java`, and `AccountRole.java` contain only the values explicitly listed by the specification. Role enum names do not select JWT claim values, database representations, or operation-permission codes. No account aggregate, persistence entity, session store, or import state machine is implemented.

`api/package-info.java` reserves published cross-module Java contracts. `application/port/package-info.java` reserves storage and integration contracts. `domain/package-info.java` and `infrastructure/package-info.java` describe the work belonging to those packages. Introduce real interface methods when an implemented use case needs them; the package placeholders do not provide runtime contracts.

## HTTP adapter placeholders

The classes in `infrastructure/web/` are unregistered placeholders:

- `AuthStubController.java`, login/logout adapter work.
- `AccountAdministrationStubController.java`, staff provisioning and account/role administration.
- `StudentProvisioningStubController.java`, manual creation, import, and import-history queries.

No HTTP route, token transport, envelope, schema, or parser layout is fixed by these files. Initial administrator setup remains a controlled technical-operator procedure and has no normal HTTP-controller placeholder.

## Implementing a stub

Choose one process and read its full source rules before adding behavior. Define typed inputs/results and dependency contracts, write a failing behavioral test, then implement the use case and its required adapters. Add Spring wiring and HTTP mappings only when their contracts and authorization are ready. Rename or replace the affected `Stub` types when they implement the promised behavior.

Keep unrelated placeholders unregistered. When behavior is implemented, add the corresponding business/technical feature document pair required by [development conventions](../conventions/development.md). This index records scaffolding status and does not replace feature documentation or the BA source.

Verify Java formatting and module dependencies with `./mvnw.cmd test`; run `./mvnw.cmd verify` for the existing PostgreSQL bootstrap integration checks too. There are no placeholder tests claiming that unfinished Auth behavior works.
