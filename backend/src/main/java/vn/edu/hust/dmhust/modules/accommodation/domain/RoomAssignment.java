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

  /** The reservation of the whole planned stay, whatever ended it early. */
  public ReservationInterval planned(ZoneId businessZone) {
    return new ReservationInterval(
        reservation.from(), ReservationInterval.endOf(expectedEndDate, businessZone));
  }

  /** The arrival corrected to {@code at}: inside the planned stay and not after the departure. */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-01
  public RoomAssignment arrivedAt(Instant at, ZoneId businessZone) {
    if (!planned(businessZone).contains(at)) {
      throw AccommodationError.ARRIVAL_OUTSIDE_RESERVATION.exception();
    }
    requireNotAfterDeparture(at);
    return with(status, previousAssignmentId, stayId, reservation, at, checkedOutAt, endReason);
  }

  /** The arrival by transfer corrected to {@code at}, from when this room is reserved. */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-01
  public RoomAssignment movedInAt(Instant at, ZoneId businessZone) {
    if (expectedEndDate != null
        && expectedEndDate.isBefore(LocalDate.ofInstant(at, businessZone))) {
      throw AccommodationError.REVISED_END_INVALID.exception();
    }
    requireNotAfterDeparture(at);
    return with(
        status,
        previousAssignmentId,
        stayId,
        new ReservationInterval(at, reservation.until()),
        at,
        checkedOutAt,
        endReason);
  }

  /** The departure corrected to {@code at}, not before the arrival. */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-01
  public RoomAssignment departedAt(Instant at, ZoneId businessZone) {
    require(AssignmentStatus.CHECKED_OUT);
    if (at.isBefore(checkedInAt)) {
      throw AccommodationError.EFFECTIVE_TIME_OUT_OF_ORDER.exception();
    }
    return with(
        status,
        previousAssignmentId,
        stayId,
        planned(businessZone).endingBy(at),
        checkedInAt,
        at,
        endReason);
  }

  /** ALLOCATED again, as if nobody had arrived. */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-04 AC-S2-F14-007-07
  public RoomAssignment undoArrival() {
    require(AssignmentStatus.CHECKED_IN);
    return with(AssignmentStatus.ALLOCATED, null, null, reservation, null, null, null);
  }

  /** CHECKED_IN again until the planned end, as if the resident had not left. */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-04 AC-S2-F14-007-06 AC-S2-F14-007-07
  public RoomAssignment undoDeparture(ZoneId businessZone) {
    require(AssignmentStatus.CHECKED_OUT);
    return with(
        AssignmentStatus.CHECKED_IN,
        previousAssignmentId,
        stayId,
        planned(businessZone),
        checkedInAt,
        null,
        null);
  }

  /** ALLOCATED again for the whole planned stay, as if it had not been cancelled. */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-05
  public RoomAssignment undoCancellation(ZoneId businessZone) {
    require(AssignmentStatus.CANCELLED);
    return with(
        AssignmentStatus.ALLOCATED,
        previousAssignmentId,
        null,
        planned(businessZone),
        null,
        null,
        null);
  }

  /** REVERSED: the transfer that created this assignment did not happen. Terminal. */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-06
  public RoomAssignment undoMove() {
    require(AssignmentStatus.CHECKED_IN);
    return with(
        AssignmentStatus.REVERSED,
        previousAssignmentId,
        stayId,
        reservation,
        checkedInAt,
        null,
        null);
  }

  private void requireNotAfterDeparture(Instant at) {
    if (checkedOutAt != null && at.isAfter(checkedOutAt)) {
      throw AccommodationError.EFFECTIVE_TIME_OUT_OF_ORDER.exception();
    }
  }

  /** This assignment in another state; none of the states it is used for is CANCELLED. */
  private RoomAssignment with(
      AssignmentStatus newStatus,
      UUID newPrevious,
      UUID newStay,
      ReservationInterval newReservation,
      Instant newCheckedIn,
      Instant newCheckedOut,
      EndReason newEndReason) {
    return new RoomAssignment(
        id,
        roomId,
        studentAccountId,
        applicationId,
        newPrevious,
        newStay,
        newStatus,
        startDate,
        expectedEndDate,
        newReservation,
        newCheckedIn,
        newCheckedOut,
        newEndReason,
        null,
        null);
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
