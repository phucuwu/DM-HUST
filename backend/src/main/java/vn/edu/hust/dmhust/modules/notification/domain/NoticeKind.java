package vn.edu.hust.dmhust.modules.notification.domain;

import java.util.Arrays;
import java.util.Optional;

/**
 * The outcome kinds that create a notice (AC-S2-F17-001-01) and the reminder kinds
 * (AC-S2-F17-004-01, 004-02). The CHECK of {@code notice.kind} lists the same values once group N2
 * is applied; C's kinds join with their own changesets.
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
  // Wave 2 (US-S2-F17-004). The notice.kind CHECK gains them with group N2 (tasks-wave2 T111)
  // before any code writes them.
  REMINDER_BEFORE_DUE(NoticeSource.REMINDER),
  REMINDER_FIRST_OVERDUE(NoticeSource.REMINDER);

  private final NoticeSource source;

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
