package vn.edu.hust.dmhust.modules.accommodation.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import java.util.UUID;

/**
 * A student's reservation of one bed in a room, and their residence there once they arrive
 * (data-model §2). Each transition returns the new state or refuses; an effective instant never
 * precedes the fact it follows. The caller has already refused instants in the future.
 */
public record RoomAssignment(
    UUID id,
    UUID roomId,
    UUID studentAccountId,
    UUID applicationId,
    UUID previousAssignmentId,
    UUID stayId,
    AssignmentStatus status,
    LocalDate startDate,
    LocalDate expectedEndDate,
    ReservationInterval reservation,
    Instant checkedInAt,
    Instant checkedOutAt,
    EndReason endReason,
    Instant cancelledAt,
    CancellationKind cancellationKind) {

  public RoomAssignment {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(roomId, "roomId");
    Objects.requireNonNull(studentAccountId, "studentAccountId");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(startDate, "startDate");
    Objects.requireNonNull(reservation, "reservation");
  }

  /** The ALLOCATED assignment of an application for its whole requested stay. */
  // TRACE: US-S2-F14-001 AC-S2-F14-001-01 BR-RM-40
  public static RoomAssignment allocate(
      UUID id,
      UUID roomId,
      UUID studentAccountId,
      UUID applicationId,
      LocalDate stayStart,
      LocalDate stayEnd,
      ZoneId businessZone) {
    return new RoomAssignment(
        id,
        roomId,
        studentAccountId,
        Objects.requireNonNull(applicationId, "applicationId"),
        null,
        null,
        AssignmentStatus.ALLOCATED,
        stayStart,
        Objects.requireNonNull(stayEnd, "stayEnd"),
        ReservationInterval.ofStay(stayStart, stayEnd, businessZone),
        null,
        null,
        null,
        null,
        null);
  }

  /**
   * CHECKED_IN at {@code at}, inside the reservation, which stays as it is. {@code previous} is the
   * assignment a continuation ends, null for a first arrival.
   */
  // TRACE: US-S2-F14-002 AC-S2-F14-002-01 AC-S2-F14-002-05 AC-S2-F14-002-07 BR-RM-40
  public RoomAssignment checkIn(Instant at, UUID stay, UUID previous) {
    require(AssignmentStatus.ALLOCATED);
    if (!reservation.contains(at)) {
      throw AccommodationError.ARRIVAL_OUTSIDE_RESERVATION.exception();
    }
    return new RoomAssignment(
        id,
        roomId,
        studentAccountId,
        applicationId,
        previous,
        Objects.requireNonNull(stay, "stay"),
        AssignmentStatus.CHECKED_IN,
        startDate,
        expectedEndDate,
        reservation,
        at,
        null,
        null,
        null,
        null);
  }

  /** CHECKED_OUT at {@code at}; the reservation ends then, or at its planned end when earlier. */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-01 BR-RM-40
  public RoomAssignment leave(Instant at, EndReason reason) {
    require(AssignmentStatus.CHECKED_IN);
    if (at.isBefore(checkedInAt)) {
      throw AccommodationError.EFFECTIVE_TIME_OUT_OF_ORDER.exception();
    }
    return new RoomAssignment(
        id,
        roomId,
        studentAccountId,
        applicationId,
        previousAssignmentId,
        stayId,
        AssignmentStatus.CHECKED_OUT,
        startDate,
        expectedEndDate,
        reservation.endingBy(at),
        checkedInAt,
        at,
        Objects.requireNonNull(reason, "reason"),
        null,
        null);
  }

  /**
   * The CHECKED_IN assignment in {@code targetRoomId} that a transfer at {@code at} creates, in the
   * same stay. The expected end carries over unless {@code revisedEnd} shortens it.
   */
  // TRACE: US-S2-F14-003 AC-S2-F14-003-01
  public RoomAssignment moveTo(
      UUID newId, UUID targetRoomId, Instant at, LocalDate revisedEnd, ZoneId businessZone) {
    require(AssignmentStatus.CHECKED_IN);
    LocalDate end = revisedEnd == null ? expectedEndDate : revisedEnd;
    boolean lengthened =
        revisedEnd != null && expectedEndDate != null && revisedEnd.isAfter(expectedEndDate);
    if (lengthened || (end != null && end.isBefore(LocalDate.ofInstant(at, businessZone)))) {
      throw AccommodationError.REVISED_END_INVALID.exception();
    }
    return new RoomAssignment(
        newId,
        targetRoomId,
        studentAccountId,
        null,
        id,
        stayId,
        AssignmentStatus.CHECKED_IN,
        startDate,
        end,
        new ReservationInterval(at, ReservationInterval.endOf(end, businessZone)),
        at,
        null,
        null,
        null,
        null);
  }

  /** CANCELLED at {@code at}, before arrival; the bed is free from then. */
  // TRACE: US-S2-F14-005 AC-S2-F14-005-02 AC-S2-F14-005-03 BR-RM-40
  // TRACE: US-S2-F14-004 AC-S2-F14-004-04
  public RoomAssignment cancel(Instant at, CancellationKind kind) {
    require(AssignmentStatus.ALLOCATED);
    return new RoomAssignment(
        id,
        roomId,
        studentAccountId,
        applicationId,
        previousAssignmentId,
        null,
        AssignmentStatus.CANCELLED,
        startDate,
        expectedEndDate,
        reservation.endingBy(at),
        null,
        null,
        null,
        Objects.requireNonNull(at, "at"),
        Objects.requireNonNull(kind, "kind"));
  }

  /** Whether leaving at {@code at} is before the last day of the planned stay. */
  public boolean endsEarly(Instant at, ZoneId businessZone) {
    return expectedEndDate != null
        && LocalDate.ofInstant(at, businessZone).isBefore(expectedEndDate);
  }

  private void require(AssignmentStatus expected) {
    if (status != expected) {
      throw AccommodationError.ASSIGNMENT_STATE_CONFLICT.exception();
    }
  }
}
