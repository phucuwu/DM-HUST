package vn.edu.hust.dmhust.modules.application.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.application.port.read.ApplicationSummaryRow;

/** One application in the staff list (http-api.md, "Staff DTOs (S4)", frozen 2026-12-20). */
@Schema(name = "ApplicationSummary")
public record ApplicationSummaryResponse(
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
    long revision) {

  public static ApplicationSummaryResponse from(ApplicationSummaryRow s) {
    return new ApplicationSummaryResponse(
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
        s.revision());
  }
}
