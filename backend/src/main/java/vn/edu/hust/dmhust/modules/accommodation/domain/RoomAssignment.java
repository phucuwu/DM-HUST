package vn.edu.hust.dmhust.modules.accommodation.domain;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import java.util.UUID;

/**
 * A student's reservation of one bed in a room (data-model §2). S3 only creates ALLOCATED rows; the
 * arrival, departure and cancellation facts come with the commands of S4.
 */
public record RoomAssignment(
    UUID id,
    UUID roomId,
    UUID studentAccountId,
    UUID applicationId,
    AssignmentStatus status,
    LocalDate startDate,
    LocalDate expectedEndDate,
    ReservationInterval reservation) {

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
        AssignmentStatus.ALLOCATED,
        stayStart,
        Objects.requireNonNull(stayEnd, "stayEnd"),
        ReservationInterval.ofStay(stayStart, stayEnd, businessZone));
  }
}
