package vn.edu.hust.dmhust.modules.application.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationRows.Detail;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationRows.Review;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationRows.Revision;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationRows.Summary;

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
    List<RevisionResponse> revisions,
    List<ReviewResponse> reviews,
    AppealResponse appeal) {

  public static StaffApplicationResponse from(Detail d) {
    Summary s = d.summary();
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
        d.revisions().stream().map(RevisionResponse::from).toList(),
        d.reviews().stream().map(ReviewResponse::from).toList(),
        AppealResponse.from(d.appeal()));
  }

  /** What the student submitted at one revision. */
  @Schema(name = "ApplicationRevision")
  public record RevisionResponse(
      long revision,
      Instant changedAt,
      LocalDate stayStart,
      LocalDate stayEnd,
      String preferences,
      boolean claimsDisability,
      boolean claimsHardship) {

    static RevisionResponse from(Revision r) {
      return new RevisionResponse(
          r.revision(),
          r.changedAt(),
          r.stayStart(),
          r.stayEnd(),
          r.preferences(),
          r.claimsDisability(),
          r.claimsHardship());
    }
  }

  /** One review decision; {@code decidedBy} is null for the automatic rejection. */
  @Schema(name = "ApplicationReview")
  public record ReviewResponse(
      UUID id,
      long revision,
      String result,
      String reason,
      int disabilityPoint,
      int hardshipPoint,
      int score,
      List<EvidenceRefResponse> evidenceRefs,
      UUID decidedBy,
      Instant decidedAt,
      Instant appealOpenUntil,
      UUID viaAppealId) {

    static ReviewResponse from(Review r) {
      return new ReviewResponse(
          r.id(),
          r.revision(),
          r.result(),
          r.reason(),
          r.disabilityPoint(),
          r.hardshipPoint(),
          r.score(),
          r.evidenceRefs().stream()
              .map(e -> new EvidenceRefResponse(e.fileId(), e.version()))
              .toList(),
          r.decidedBy(),
          r.decidedAt(),
          r.appealOpenUntil(),
          r.viaAppealId());
    }
  }

  /** A profile evidence file version. */
  @Schema(name = "EvidenceRefView")
  public record EvidenceRefResponse(UUID fileId, int version) {}
}
