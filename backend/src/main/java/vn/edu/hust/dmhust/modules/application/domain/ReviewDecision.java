package vn.edu.hust.dmhust.modules.application.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * One review decision on an application (data-model.md, {@code application_review}). A rejection
 * carries a reason and the end of its appeal period; an approval carries the priority points.
 *
 * @param applicationRevision the revision the reviewer saw (005-07)
 * @param decidedBy {@code null} only for the automatic rejection at the review deadline (005-08)
 * @param viaAppealId the upheld appeal that made this decision, or {@code null}
 */
public record ReviewDecision(
    UUID id,
    UUID applicationId,
    long applicationRevision,
    ReviewResult result,
    String reason,
    int disabilityPoint,
    int hardshipPoint,
    List<EvidenceRef> evidenceRefs,
    UUID viaAppealId,
    UUID decidedBy,
    Instant decidedAt,
    Instant appealOpenUntil) {

  public static final int REASON_MAX = 1000;

  /** The reason of the automatic rejection (005-08, F13-BA-09). */
  public static final String DEADLINE_REASON = "Quá hạn xét duyệt";

  public ReviewDecision {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(applicationId, "applicationId");
    Objects.requireNonNull(result, "result");
    Objects.requireNonNull(decidedAt, "decidedAt");
    evidenceRefs = evidenceRefs == null ? List.of() : List.copyOf(evidenceRefs);
  }

  /** The total priority score, 0 to 2 (005-03). */
  public int score() {
    return disabilityPoint + hardshipPoint;
  }

  /**
   * An approval of revision {@code revision}; a point is 0 or 1, and 1 only for a claimed category
   * (005-01, 005-03).
   */
  // TRACE: US-S2-F13-005 AC-S2-F13-005-07
  public static ReviewDecision approve(
      Application application,
      long revision,
      Points points,
      UUID by,
      Instant now,
      UUID viaAppealId) {
    points.requireFor(application.details());
    return new ReviewDecision(
        UUID.randomUUID(),
        application.id(),
        revision,
        ReviewResult.APPROVED,
        null,
        points.disability(),
        points.hardship(),
        points.evidenceRefs(),
        viaAppealId,
        Objects.requireNonNull(by, "by"),
        now,
        null);
  }

  /** A rejection with a nonblank reason; the appeal period follows the decision date (008-01). */
  // TRACE: US-S2-F13-008 AC-S2-F13-008-01
  public static ReviewDecision reject(
      Application application,
      long revision,
      String reason,
      UUID by,
      Instant now,
      BusinessCalendar calendar) {
    return new ReviewDecision(
        UUID.randomUUID(),
        application.id(),
        revision,
        ReviewResult.REJECTED,
        requireReason(reason),
        0,
        0,
        List.of(),
        null,
        Objects.requireNonNull(by, "by"),
        now,
        AppealDeadline.openUntil(now, calendar));
  }

  /**
   * The automatic rejection: no reviewer, recorded at the deadline, appealable from the deadline's
   * date (005-08).
   */
  // TRACE: US-S2-F13-005 AC-S2-F13-005-08
  public static ReviewDecision rejectAtDeadline(
      Application application, long revision, Instant deadline, BusinessCalendar calendar) {
    return new ReviewDecision(
        UUID.randomUUID(),
        application.id(),
        revision,
        ReviewResult.REJECTED,
        DEADLINE_REASON,
        0,
        0,
        List.of(),
        null,
        null,
        deadline,
        AppealDeadline.openUntil(deadline, calendar));
  }

  private static String requireReason(String reason) {
    if (reason == null || reason.isBlank()) {
      throw DomainException.validation(
          List.of(new ValidationError("reason", "REQUIRED", "A rejection needs a reason.")));
    }
    String text = reason.strip();
    if (text.length() > REASON_MAX) {
      throw DomainException.validation(
          List.of(new ValidationError("reason", "TOO_LONG", "At most 1000 characters.")));
    }
    return text;
  }

  /** The priority inputs of an approval. */
  public record Points(int disability, int hardship, List<EvidenceRef> evidenceRefs) {

    public Points {
      evidenceRefs = evidenceRefs == null ? List.of() : List.copyOf(evidenceRefs);
    }

    /** A point is 0 or 1, and 1 only for a category the application claims (005-03). */
    void requireFor(ApplicationDetails details) {
      List<ValidationError> errors = new ArrayList<>();
      check(errors, "disabilityPoint", disability, details.claimsDisability());
      check(errors, "hardshipPoint", hardship, details.claimsHardship());
      if (!errors.isEmpty()) {
        throw DomainException.validation(errors);
      }
    }

    private static void check(
        List<ValidationError> errors, String field, int point, boolean claimed) {
      if (point != 0 && point != 1) {
        errors.add(new ValidationError(field, "OUT_OF_RANGE", "Must be 0 or 1."));
      } else if (point == 1 && !claimed) {
        errors.add(new ValidationError(field, "NOT_CLAIMED", "The category is not claimed."));
      }
    }
  }
}
