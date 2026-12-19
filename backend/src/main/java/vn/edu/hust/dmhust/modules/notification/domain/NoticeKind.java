package vn.edu.hust.dmhust.modules.notification.domain;

import java.util.Arrays;
import java.util.Optional;

/**
 * The outcome kinds that create a notice (AC-S2-F17-001-01). The list matches the CHECK of {@code
 * notice.kind}; C's kinds and the reminder kinds join with their own changesets.
 */
// TRACE: US-S2-F17-001 AC-S2-F17-001-01
public enum NoticeKind {
  APPLICATION_APPROVED(NoticeSource.APPLICATION),
  APPLICATION_REJECTED(NoticeSource.APPLICATION),
  APPEAL_DECIDED(NoticeSource.APPLICATION),
  ROOM_ALLOCATED(NoticeSource.RESIDENCY),
  ROOM_TRANSFERRED(NoticeSource.RESIDENCY),
  ASSIGNMENT_CANCELLED(NoticeSource.RESIDENCY),
  CANCELLATION_REQUEST_DECIDED(NoticeSource.RESIDENCY);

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
