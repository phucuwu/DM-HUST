package vn.edu.hust.dmhust.modules.application.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationRows;

/** One appeal (http-api.md, "Staff DTOs (S4)", frozen 2026-12-20). */
@Schema(name = "Appeal")
public record AppealResponse(
    UUID id,
    UUID applicationId,
    String reference,
    String studentName,
    UUID rejectionReviewId,
    String reason,
    Instant filedAt,
    String status,
    String decisionNote,
    UUID decidedBy,
    Instant decidedAt) {

  public static AppealResponse from(StaffApplicationRows.Appeal a) {
    return a == null
        ? null
        : new AppealResponse(
            a.id(),
            a.applicationId(),
            a.reference(),
            a.studentName(),
            a.rejectionReviewId(),
            a.reason(),
            a.filedAt(),
            a.status(),
            a.decisionNote(),
            a.decidedBy(),
            a.decidedAt());
  }
}
