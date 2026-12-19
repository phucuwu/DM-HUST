package vn.edu.hust.dmhust.modules.notification.domain;

import java.util.Arrays;
import java.util.Optional;

/**
 * The outcome kinds that create a notice (AC-S2-F17-001-01). The list matches the CHECK of {@code
 * notice.kind}; the reminder kinds join with their own changesets.
 *
 * <p>The finance kinds are C's names on its {@code FinancialOutcomeFeed} v1 (S2-F17 T024; S2-F15
 * external-handoff §8). C publishes a posted adjustment as {@code CHARGE_ADJUSTED}, not the {@code
 * INVOICE_ADJUSTED} of the handoff's proposal; the producer's name is used.
 */
// TRACE: US-S2-F17-001 AC-S2-F17-001-01
public enum NoticeKind {
  APPLICATION_APPROVED(NoticeSource.APPLICATION),
  APPLICATION_REJECTED(NoticeSource.APPLICATION),
  APPEAL_DECIDED(NoticeSource.APPLICATION),
  ROOM_ALLOCATED(NoticeSource.RESIDENCY),
  ROOM_TRANSFERRED(NoticeSource.RESIDENCY),
  ASSIGNMENT_CANCELLED(NoticeSource.RESIDENCY),
  CANCELLATION_REQUEST_DECIDED(NoticeSource.RESIDENCY),
  INVOICE_ISSUED(NoticeSource.FINANCE),
  CHARGE_ADJUSTED(NoticeSource.FINANCE),
  PAYMENT_CLAIM_CONFIRMED(NoticeSource.FINANCE),
  PAYMENT_CLAIM_REJECTED(NoticeSource.FINANCE),
  PAYMENT_POSTING_CORRECTED(NoticeSource.FINANCE);

  private final NoticeSource source;

  // TRACE: US-S2-F17-001 AC-S2-F17-001-01
  NoticeKind(NoticeSource source) {
    this.source = source;
  }

  public NoticeSource source() {
    return source;
  }

  /** The kind of that name from that source; empty for any other outcome. */
  public static Optional<NoticeKind> of(NoticeSource source, String name) {
    return Arrays.stream(values())
        .filter(kind -> kind.source == source && kind.name().equals(name))
        .findFirst();
  }
}
