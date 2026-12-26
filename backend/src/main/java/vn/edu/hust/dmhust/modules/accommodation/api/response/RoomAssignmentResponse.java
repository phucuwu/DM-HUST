package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.application.allocation.AllocatedRoomResult;

/** {@code RoomAssignment} of http-api.md: the staff view of an assignment. */
public record RoomAssignmentResponse(
    UUID id,
    long version,
    String status,
    RoomLabelResponse room,
    StudentLabelResponse student,
    UUID applicationId,
    UUID previousAssignmentId,
    LocalDate startDate,
    LocalDate expectedEndDate,
    Instant reservedFrom,
    Instant reservedUntil,
    Instant checkedInAt,
    Instant checkedOutAt,
    Instant cancelledAt,
    String endReason,
    String cancellationKind,
    List<AllocationSkipResponse> skips,
    Instant createdAt) {

  public RoomAssignmentResponse {
    skips = List.copyOf(skips);
  }

  /** A new allocation: nothing has arrived, ended or been cancelled yet. */
  public static RoomAssignmentResponse from(AllocatedRoomResult result) {
    var row = result.assignment();
    return new RoomAssignmentResponse(
        row.id(),
        result.version(),
        row.status().name(),
        RoomLabelResponse.from(result.room()),
        StudentLabelResponse.from(result.student()),
        row.applicationId(),
        null,
        row.startDate(),
        row.expectedEndDate(),
        row.reservation().from(),
        row.reservation().until(),
        null,
        null,
        null,
        null,
        null,
        result.skips().stream().map(AllocationSkipResponse::from).toList(),
        result.createdAt());
  }
}
