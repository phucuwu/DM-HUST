package vn.edu.hust.dmhust.modules.notification.application.audithistory;

import java.time.Instant;
import java.util.List;

/**
 * A producer outcome of the searched record whose documenting audit entry is missing from the
 * reviewed history (AC-S2-F17-008-06, proposal P-08).
 *
 * @param domain the audit domain the entry belongs to ({@code APPLICATION}, {@code RESIDENCY} or
 *     {@code FINANCE})
 * @param outcomeKind the outcome kind, as the producer's feed names it
 * @param expectedEventTypes the declared event types, any one of which would document it
 * @param outcomeRecordedAt when the earliest outcome of that kind was recorded
 */
public record AuditGap(
    String domain,
    String outcomeKind,
    List<String> expectedEventTypes,
    String recordType,
    String recordRef,
    Instant outcomeRecordedAt) {

  public AuditGap {
    expectedEventTypes = List.copyOf(expectedEventTypes);
  }
}
