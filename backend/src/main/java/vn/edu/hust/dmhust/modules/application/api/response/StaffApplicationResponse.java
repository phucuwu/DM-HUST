package vn.edu.hust.dmhust.modules.application.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.application.port.read.ApplicationSummaryRow;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationRow;

/**
 * One application with its revisions, reviews and latest appeal (http-api.md, "Staff DTOs (S4)",
 * frozen 2026-12-20).
 */
@Schema(name = "StaffApplication")
public record StaffApplicationResponse(
    UUID id,
    String reference,
    UUID intakeId,
    String intakeName,
    UUID studentAccountId,
    String studentId,
    String studentName,
    String status,
    boolean allocated,
    LocalDate stayStart,
    LocalDate stayEnd,
    boolean claimsDisability,
    boolean claimsHardship,
    Instant submittedAt,
    Instant applicationTime,
    long revision,
    String preferences,
    Instant withdrawnAt,
    String withdrawalReason,
    List<ApplicationRevisionResponse> revisions,
    List<ApplicationReviewResponse> reviews,
    AppealResponse appeal) {

  public StaffApplicationResponse {
    revisions = List.copyOf(revisions);
    reviews = List.copyOf(reviews);
  }

  public static StaffApplicationResponse from(StaffApplicationRow d) {
    ApplicationSummaryRow s = d.summary();
    return new StaffApplicationResponse(
        s.id(),
        s.reference(),
        s.intakeId(),
        s.intakeName(),
        s.studentAccountId(),
        s.studentId(),
        s.studentName(),
        s.status(),
        s.allocated(),
        s.stayStart(),
        s.stayEnd(),
        s.claimsDisability(),
        s.claimsHardship(),
        s.submittedAt(),
        s.applicationTime(),
        s.revision(),
        d.preferences(),
        d.withdrawnAt(),
        d.withdrawalReason(),
        d.revisions().stream().map(ApplicationRevisionResponse::from).toList(),
        d.reviews().stream().map(ApplicationReviewResponse::from).toList(),
        AppealResponse.from(d.appeal()));
  }
}
