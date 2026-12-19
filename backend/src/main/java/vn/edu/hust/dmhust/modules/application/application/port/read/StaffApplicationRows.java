package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.domain.EvidenceRef;

/** The rows staff read about applications and appeals (contracts/http-api.md "Staff DTOs (S4)"). */
public final class StaffApplicationRows {

  private StaffApplicationRows() {}

  /** One application in the staff list. */
  public record Summary(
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
      long revision) {}

  /** One application with its history. */
  public record Detail(
      Summary summary,
      String preferences,
      Instant withdrawnAt,
      String withdrawalReason,
      List<Revision> revisions,
      List<Review> reviews,
      Appeal appeal) {

    public Detail {
      revisions = List.copyOf(revisions);
      reviews = List.copyOf(reviews);
    }
  }

  /** What the student submitted at one revision. */
  public record Revision(
      long revision,
      Instant changedAt,
      LocalDate stayStart,
      LocalDate stayEnd,
      String preferences,
      boolean claimsDisability,
      boolean claimsHardship) {}

  /** One review decision. */
  public record Review(
      UUID id,
      long revision,
      String result,
      String reason,
      int disabilityPoint,
      int hardshipPoint,
      List<EvidenceRef> evidenceRefs,
      UUID decidedBy,
      Instant decidedAt,
      Instant appealOpenUntil,
      UUID viaAppealId) {

    public Review {
      evidenceRefs = List.copyOf(evidenceRefs);
    }

    public int score() {
      return disabilityPoint + hardshipPoint;
    }
  }

  /** One appeal. */
  public record Appeal(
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
      Instant decidedAt) {}
}
