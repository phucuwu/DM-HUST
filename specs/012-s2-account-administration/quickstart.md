# Quickstart: validating S2-F12

**Status:** a validation guide for when code exists. No S2-F12 code is written yet. Every test class named below is a proposal from [plan.md](plan.md) section 9.

## Prerequisites

- JDK 21 and Docker; integration tests use Testcontainers `postgres:17`.
- Run backend commands from `backend/`. Run `./mvnw spotless:apply` before `./mvnw verify`.
- Test data is synthetic: the existing identity and student fixtures. Never use real student data.

## Commands

| Purpose | Command |
| --- | --- |
| One integration test class | `./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test=StudentEligibilityLockIT` |
| Several classes | `-Dit.test=StudentEligibilityFactsIT,StudentEligibilityLockIT,StudentEligibilityEnrollmentRaceIT` |
| Architecture rules | `./mvnw test -Dtest=ArchitectureRulesTest,StudentModuleBoundaryTest,ResourceNamingRulesTest` |
| Full check | `./mvnw verify` |
| Traceability, from the repository root | `python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict`. S2 IDs need the lead's checker patch first |

A skipped or missing test is NOT TESTED, never PASS (constitution §VIII).

## Slice S1: C-01 student eligibility

| # | Scenario | Expected | AC | Test |
| --- | --- | --- | --- | --- |
| 1 | An Active student with an APPROVED profile and STUDYING | `STUDENT`, active, approved, `STUDYING`; `eligibleForAccommodation()` is true | 009-02 | `StudentEligibilityFactsIT` |
| 2 | The same student, each of ON_LEAVE, GRADUATED, WITHDRAWN and blank | `eligibleForAccommodation()` is false; `enrollment` gives the value or is empty | 009-02 | same |
| 3 | Profile not submitted, PENDING, REJECTED | `profileApproved` false | 009-02 | same |
| 4 | An Inactive student | `accountActive` false | 009-02 | same |
| 5 | A Staff account; a random id | Both `NOT_A_STUDENT`, with identical facts | 009-02 | same |
| 6 | `readAll` with five ids, one unknown and one duplicated | Four entries, one per distinct id | 009-02 | same |
| 7 | `readLocked` without a transaction | `IllegalTransactionStateException` | 009-03 | `StudentEligibilityLockIT` |
| 8 | Transaction T1 calls `readLocked(X)` and holds it; an administrator deactivates X | The deactivation waits until T1 commits. Then it commits, and X's sessions are revoked | 009-03 | same |
| 9 | The administrator deactivates X first and holds the transaction; T1 calls `readLocked(X)` | T1 waits, then reads `accountActive` false | 009-03 | same |
| 10 | Scenarios 8 and 9 started at the same instant, 20 repetitions | Every run ends in one serial order; no deadlock (SQL state 40P01 never appears) | 009-03 | same |
| 11 | An administrator correction changing enrollment to ON_LEAVE races `readLocked` | Same serialization as 8 to 10 | 009-03 | `StudentEligibilityEnrollmentRaceIT` |
| 12 | Architecture rules | No cycle. Student depends only on student, `identity.contract` and platform; handler names pass | — | ArchUnit tests |
| 13 | Another transaction holds P's `student` row; T1 calls `readAllLocked({Q, P})`, with P before Q in PostgreSQL's `uuid` order | While T1 waits on P's `student` row, it already holds Q's `user_account` row: a `FOR UPDATE NOWAIT` on it fails with `55P03`. Every account row is locked before any student row | 009-03 | `StudentEligibilityLockIT` |
| 14 | `readAllLocked` without a transaction; with five ids, one unknown and one duplicated; with 1001 ids | `IllegalTransactionStateException`; four entries; `IllegalArgumentException` | 009-03 | same |

## Later slices (listed so that their proofs are agreed in advance)

| Proof | Expected | Test | Slice |
| --- | --- | --- | --- |
| Replacement cooldown and cap | Request at 29.999 s denied, at 30.000 s accepted. A sixth accepted request within 24 h denied, allowed again when the oldest is exactly 24 h old | `TemporaryPasswordReplacementLimitIT` | S5 |
| Policy isolation | Exhausting Forgot password leaves replacement untouched, and the reverse | `RecoveryPolicyIsolationIT` | S3, S5 |
| Reset link race | Two concurrent submissions of one link change the password once | `PasswordResetLinkRaceIT` | S5 |
| Deactivation versus link | Completion racing deactivation never applies to an Inactive account | `LinkVersusDeactivationRaceIT` | S5 |
| Last administrator | Concurrent role removals and deactivation keep one Active System Administrator | `RoleChangeLastAdministratorIT` | S6 |
| Scope on next request | A removed building is refused on the very next request of an open session | `BuildingScopeNextRequestIT` | S7 |
| No secrets | Audit rows and captured logs contain no password, temporary password or link secret | `NoSecretsInAuditIT` | S4 to S6 |

## What "done" looks like for a slice

1. Every AC the slice claims has a test method tagged with that AC, and the test passes in a real CI run.
2. `./mvnw verify` passes from a clean checkout.
3. `trace.py validate --strict` and `evidence --strict` pass, once the checker accepts S2 IDs.
4. Cross-owner checks that depend on an unmerged consumer are reported NOT RUN, never PASS.
