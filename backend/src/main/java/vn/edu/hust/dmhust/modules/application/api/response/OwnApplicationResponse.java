package vn.edu.hust.dmhust.modules.application.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.application.port.read.OwnApplicationRow;

/**
 * One of the student's own applications (http-api.md, "Student DTOs (S3)", frozen 2026-12-19). It
 * carries no other applicant's data, no reviewer identity, no evidence and no points per category.
 * The queue position is {@code null} while the application is not in the shared queue.
 */
@Schema(name = "OwnApplication", description = "One of the student's own applications.")
public record OwnApplicationResponse(
    UUID id,
    String reference,
    UUID intakeId,
    String intakeName,
    String status,
    boolean allocated,
    LocalDate stayStart,
    LocalDate stayEnd,
    String preferences,
    boolean claimsDisability,
    boolean claimsHardship,
    Instant submittedAt,
    Instant applicationTime,
    long revision,
    Instant withdrawnAt,
    String withdrawalReason,
    Decision decision,
    Appeal appeal,
    Integer queuePosition,
    boolean positionMayChange) {

  /** The latest review. */
  @Schema(name = "OwnApplicationDecision")
  public record Decision(
      String result, String reason, Integer score, Instant decidedAt, Instant appealOpenUntil) {}

  /** The latest appeal. */
  @Schema(name = "OwnApplicationAppeal")
  public record Appeal(String status, Instant filedAt, String decisionNote, Instant decidedAt) {}

  // TRACE: US-S2-F13-003 AC-S2-F13-003-01 AC-S2-F13-003-02
  public static OwnApplicationResponse from(OwnApplicationRow r) {
    Decision decision =
        r.decision() == null
            ? null
            : new Decision(
                r.decision(), r.decisionReason(), r.score(), r.decidedAt(), r.appealOpenUntil());
    Appeal appeal =
        r.appealStatus() == null
            ? null
            : new Appeal(
                r.appealStatus(), r.appealFiledAt(), r.appealDecisionNote(), r.appealDecidedAt());
    return new OwnApplicationResponse(
        r.id(),
        r.reference(),
        r.intakeId(),
        r.intakeName(),
        r.status(),
        r.allocated(),
        r.stayStart(),
        r.stayEnd(),
        r.preferences(),
        r.claimsDisability(),
        r.claimsHardship(),
        r.submittedAt(),
        r.applicationTime(),
        r.revision(),
        r.withdrawnAt(),
        r.withdrawalReason(),
        decision,
        appeal,
        r.queuePosition(),
        true);
  }
}
