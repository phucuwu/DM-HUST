package vn.edu.hust.dmhust.modules.accommodation.api.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StaffAssignmentResult;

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

  public static RoomAssignmentResponse from(StaffAssignmentResult result) {
    var row = result.assignment();
    return new RoomAssignmentResponse(
        row.id(),
        result.version(),
        row.status().name(),
        RoomLabelResponse.from(result.room()),
        StudentLabelResponse.from(result.student()),
        row.applicationId(),
        row.previousAssignmentId(),
        row.startDate(),
        row.expectedEndDate(),
        row.reservation().from(),
        row.reservation().until(),
        row.checkedInAt(),
        row.checkedOutAt(),
        row.cancelledAt(),
        row.endReason() == null ? null : row.endReason().name(),
        row.cancellationKind() == null ? null : row.cancellationKind().name(),
        result.skips().stream().map(AllocationSkipResponse::from).toList(),
        result.createdAt());
  }
}
