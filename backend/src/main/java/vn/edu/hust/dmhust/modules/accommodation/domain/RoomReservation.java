package vn.edu.hust.dmhust.modules.accommodation.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** An ALLOCATED or CHECKED_IN assignment of a room, as its capacity counts it. */
public record RoomReservation(
    UUID studentAccountId, AssignmentStatus status, ReservationInterval interval) {

  public RoomReservation {
    Objects.requireNonNull(studentAccountId, "studentAccountId");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(interval, "interval");
  }

  /**
   * The interval this row occupies a bed for when {@code candidate} asks for one at {@code now}:
   * its reservation, which for a CHECKED_IN row ends at 00:00 after the expected end
   * (AC-S2-F14-001-11). A resident who is still there after that instant is an overstay, whose end
   * is unknown, so the bed stays taken (data-model §1). A student's own overstay never stands in
   * the way of their own next stay (AC-S2-F14-002-07).
   */
  ReservationInterval occupies(UUID candidate, Instant now) {
    boolean overstay =
        status == AssignmentStatus.CHECKED_IN
            && interval.until() != null
            && !now.isBefore(interval.until());
    return overstay && !studentAccountId.equals(candidate)
        ? new ReservationInterval(interval.from(), null)
        : interval;
  }
}
