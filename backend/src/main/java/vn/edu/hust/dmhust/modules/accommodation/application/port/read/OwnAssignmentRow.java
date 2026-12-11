package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;

/** One of the caller's own room assignments, as a student may see it (US-S2-F14-008). */
public record OwnAssignmentRow(
    UUID id,
    UUID roomId,
    AssignmentStatus status,
    LocalDate startDate,
    LocalDate expectedEndDate,
    Instant checkedInAt,
    Instant checkedOutAt,
    Instant cancelledAt) {}
