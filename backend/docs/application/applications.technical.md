# Accommodation applications: technical guide

Feature S2-F13 (WBS 2.04). Design: [plan.md](../../../specs/013-s2-applications/plan.md), [research.md](../../../specs/013-s2-applications/research.md), [data-model.md](../../../specs/013-s2-applications/data-model.md), [HTTP contract](../../../specs/013-s2-applications/contracts/http-api.md), [queue contract](../../../specs/013-s2-applications/contracts/allocation-queue.md). Business rules: [applications.business.md](applications.business.md).

## Modules

| Package | Holds |
| --- | --- |
| `modules.application.domain` | `Intake`, `IntakeDraft`, `Application`, `ApplicationState`, `StayRange`, `ReviewDecision`, `Appeal`, `AppealDeadline`, `QueueOrder`, `ApplicationError`. No framework types. |
| `modules.application.domain.repository.write` | `IntakeWriteRepository`, `ApplicationWriteRepository` |
| `modules.application.application.intake`, `.application`, `.review`, `.appeal` | `Manage…Handler` (commands through `TransactionTemplate`) and `Read…Handler` (`@Transactional(readOnly = true)`); `ReviewDeadlineJob` |
| `modules.application.application.port.read` | Read ports and their row records, one per file |
| `modules.application.contract` | `AllocationQueue`, `AllocationClaim` (implemented in S5), `AssignmentOverlapProbe` (implemented by accommodation) |
| `modules.application.api` | `IntakeController`, `MeIntakeController`, `MeApplicationController`, `ApplicationReviewController`, `AppealController`; DTOs in `api.request` and `api.response` |
| `modules.application.infrastructure.persistence.adapter` | JDBC adapters for the write and read ports |

`application` never depends on `accommodation`.

## Routes

| Routes | Permission | Handler |
| --- | --- | --- |
| `GET, POST /api/intakes`, `GET, PATCH /api/intakes/{id}`, `POST …/publish`, `POST …/cancel` | `ACCOMMODATION_INTAKE_MANAGE` | `ManageIntakeHandler`, `ReadIntakeHandler` |
| `GET /api/me/intakes` | STUDENT | `ReadIntakeHandler` |
| `GET, POST /api/me/applications`, `GET, PATCH /api/me/applications/{id}`, `POST …/withdraw` | STUDENT, own records only (404 otherwise) | `ManageApplicationHandler`, `ReadApplicationHandler` |
| `POST /api/me/applications/{id}/appeals` | STUDENT, own records only | `ManageAppealHandler` |
| `GET /api/applications`, `GET /api/applications/{id}`, `POST …/approve`, `POST …/reject` | `ACCOMMODATION_APPLICATION_REVIEW` | `ManageReviewHandler`, `ReadStaffApplicationHandler` |
| `GET /api/appeals`, `POST /api/appeals/{id}/uphold`, `POST …/dismiss` | `ACCOMMODATION_APPEAL_REVIEW` | `ManageAppealHandler`, `ReadStaffApplicationHandler` |

Mutations need CSRF. Errors use `DomainException` and the codes listed in the HTTP contract.

## Concurrency

READ COMMITTED; locks follow the global order (constitution §V): `user_account` → `student` (through `StudentEligibility.readLocked`) → `intake` → `application` → appeal → per-student key (`TransactionKeyLock`). Every guard is a fresh read after the locks.

| Command | Locks |
| --- | --- |
| Publish, cancel intake | `intake` FOR UPDATE; publishing also takes the publication fence |
| Submit | `readLocked` → per-student key |
| Edit | `readLocked` → `intake` FOR SHARE → `application` FOR UPDATE → per-student key |
| Withdraw, reject, file appeal, dismiss | `application` FOR UPDATE (→ appeal) |
| Approve | `readLocked` → `application` FOR UPDATE |
| Uphold | `readLocked` → `application` → appeal (analysis S4-H3, waiting for the architect) |
| Deadline rejection | `application` FOR UPDATE SKIP LOCKED, batches of 100, through `SingleRunJobs` |

Each decision and each student change raises `revision`; a stale `revision` gives 409 `APPLICATION_REVISION_CHANGED`. Concurrency tests: `ApplicationReviewRaceIT`, `AppealRaceIT` and the S3 submission race tests.

## Migrations

`db/changelog/application/001` to `009`, append only. S4 adds none.

## Verification

`./mvnw verify` with Docker. The S4 ITs are `ApplicationReviewIT`, `ApplicationReviewRaceIT`, `ReviewDeadlineJobIT`, `StaffApplicationReadIT`, `AppealFileIT`, `AppealDecisionIT`, `AppealRaceIT`, `ReviewAuthorizationIT` and `ReviewAuditIT`.
