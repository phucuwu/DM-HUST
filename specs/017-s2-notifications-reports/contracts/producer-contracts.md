# S2-F17 producer contracts (N-01 to N-08)

**Status:** shapes AGREED in substance ([DEC17] X-1 to X-5); the Java below is A's draft for the producers' review. D drafts N-02 and N-05 and A reviews them ([DEC5] A-4); where D's draft differs, D's draft is the base and this file is updated.

## 1 Dependency direction

```text
application   ──implements──▶ notification.contract (ApplicationOutcomeFeed, AccommodationAuditScope)
accommodation ──implements──▶ notification.contract (AccommodationOutcomeFeed, AccommodationAuditScope)
notification  ──uses──▶ finance.contract (FinancialOutcomeFeed v1, PostedBalanceQuery v1)
notification  ──uses──▶ identity.contract (AccountDirectory, AccountStatusQuery)
notification  ──uses──▶ platform (audit search, scheduling, mail)
```

- The consumer declares the interface when the producer may not depend on it ([DEC2] L-7).
- 2.08 imports no producer's `application`, `domain` or `infrastructure` package, and no producer imports 2.08 except its `contract`. No cycle.

## 2 Interfaces declared in `notification.contract`

```java
package vn.edu.hust.dmhust.modules.notification.contract;

/** One recorded outcome, as 2.08 reads it. Carries no amount, reason or detail. */
public record OutcomeEvent(
    long position,            // gapless, taken last in the producer's transaction
    String eventId,           // unique within the producer
    String kind,              // e.g. APPLICATION_REJECTED, ROOM_ALLOCATED
    UUID studentAccountId,    // the owner of the record
    String recordType,        // link target type
    String recordRef,         // link target reference
    Instant recordedAt,
    Optional<String> correctsEventId) {}

/** A page of outcomes after a position, in position order. */
public record OutcomePage(List<OutcomeEvent> events, long highestPosition) {}

/** B (2.04) implements: APPLICATION_APPROVED, APPLICATION_REJECTED, APPEAL_DECIDED ([DEC17] X-1). */
public interface ApplicationOutcomeFeed {
  OutcomePage readAfter(long position, int limit);
}

/**
 * D (2.05) implements: ROOM_ALLOCATED, ROOM_TRANSFERRED, ASSIGNMENT_CANCELLED,
 * CANCELLATION_REQUEST_DECIDED; an approved cancellation request is one event ([DEC17] X-2).
 */
public interface AccommodationOutcomeFeed {
  OutcomePage readAfter(long position, int limit);
}

/** B and D each implement for their audit domain ([DEC3] L-9, [DEC17] X-2, X-4). */
public interface AccommodationAuditScope {
  /** APPLICATION for B, RESIDENCY for D. */
  String domain();

  /** The subset of {@code auditEventIds} within the staff member's current scope; reveals nothing else. */
  Set<UUID> inScope(UUID staffAccountId, Collection<UUID> auditEventIds);

  /** The same answer for a record reference, for failure-queue entries (P-06). */
  boolean recordInScope(UUID staffAccountId, String recordType, String recordRef);
}
```

**Rules:**

- `readAfter` is a snapshot read, takes no lock, and returns at most `limit` events with `position > position`, ascending.
- An event is written in the producer's command transaction; a rolled-back command has none.
- A producer never waits for 2.08.

## 3 Used from `finance.contract` (C, [BILLC] Q23, Q24; [DEC17] X-3)

| Port | What 2.08 needs | AC |
| --- | --- | --- |
| `FinancialOutcomeFeed` v1 | Invoice issued; posted adjustment changing the amount owed; payment claim confirmed or rejected; confirmed posting corrected. Fields as `OutcomeEvent`; deduplicated by event id and recipient | 001-01 |
| `PostedBalanceQuery` v1 (b) | Balances at a reference: per invoice the original charges, net adjustments, net confirmed receipts, outstanding, credit, billing month, due date and student; filters by student, billing month and status; completeness per Q24 (`AVAILABLE_COMPLETE`, `AVAILABLE_INCOMPLETE`, `UNAVAILABLE`) with coverage and source revision | 006-01 to 006-06 |
| `PostedBalanceQuery` v1 (c, d) | Invoices with a positive posted balance due on a given Vietnam date, under the 2.06 due-date boundary | 004-01 to 004-03 |

2.08 never computes a balance itself.

## 4 Used from `identity.contract`

| Port | Use |
| --- | --- |
| `AccountDirectory.emailsOf` (existing) | Recipient address at send time |
| `AccountStatusQuery.findAll` (S2-F12 C-01 §6, PR #47) | Active check before an email (P-02) and before opening a notice |

## 5 Audit entries (N-08, [DEC17] X-5)

Each owner records its sensitive changes in `platform.audit` with `domain`, `actor_role`, `effective_at` and `corrects_event_id` (data model section 2). Each owner sends its list of event types, and the outcome kind each one documents, for gap detection (P-08).

## 6 Tests

- **Consumer side, owned by A:** the poller against test-scope feeds, covering deduplication, resume after a stop, and a correction.
- **Producer side, owned by B, C and D:** one event per committed outcome, none on rollback, gapless positions. Until a producer's implementation merges, 2.08's tests use test-scope doubles that are never registered in a production profile, and cross-owner checks are reported NOT RUN.
