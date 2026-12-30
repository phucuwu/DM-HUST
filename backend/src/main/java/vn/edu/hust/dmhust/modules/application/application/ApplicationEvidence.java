package vn.edu.hust.dmhust.modules.application.application;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationDetails;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationError;
import vn.edu.hust.dmhust.modules.application.domain.EvidenceRef;
import vn.edu.hust.dmhust.modules.application.domain.PriorityCategory;
import vn.edu.hust.dmhust.modules.application.domain.ReviewDecision.Points;
import vn.edu.hust.dmhust.modules.student.contract.ProfileEvidence;
import vn.edu.hust.dmhust.modules.student.contract.ProfileEvidence.EvidenceFile;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * The student's supporting files behind a priority claim, read through contract C-02. The slot
 * names the category (analysis S7-H1). {@link #asOf} takes the student row {@code FOR SHARE}, so a
 * command calls it right after {@code StudentEligibility.readLocked}, which already holds that row.
 */
@Component
public class ApplicationEvidence {

  private final ProfileEvidence files;

  public ApplicationEvidence(ProfileEvidence files) {
    this.files = files;
  }

  /** The student's files current at {@code at}. */
  public List<EvidenceFile> asOf(UUID student, Instant at) {
    return files.asOf(student, at);
  }

  /** Each claimed category needs at least one of {@code files} (002-08). */
  // TRACE: US-S2-F13-002 AC-S2-F13-002-08
  public static void requireClaims(ApplicationDetails details, List<EvidenceFile> files) {
    if (details.claimsDisability()) {
      require(PriorityCategory.DISABILITY, files);
    }
    if (details.claimsHardship()) {
      require(PriorityCategory.FINANCIAL_HARDSHIP, files);
    }
  }

  private static void require(PriorityCategory category, List<EvidenceFile> files) {
    if (files.stream().noneMatch(f -> category.supportedBy(f.slot()))) {
      throw ApplicationError.EVIDENCE_REQUIRED.exception("Missing: " + category.name() + ".");
    }
  }

  /**
   * The instant up to which files count in a review: now while the window is open, and after it the
   * last instant before {@code closesAt}, at the database's precision (005-05).
   */
  // TRACE: US-S2-F13-005 AC-S2-F13-005-05
  public static Instant reviewCutoff(Instant closesAt, Instant now) {
    return now.isBefore(closesAt) ? now : closesAt.minus(1, ChronoUnit.MICROS);
  }

  /**
   * Every reference names one of {@code files}, the versions current at the cutoff, and a point
   * needs a reference of its category (005-01, 005-03; analysis S7-H2).
   */
  // TRACE: US-S2-F13-005 AC-S2-F13-005-01 AC-S2-F13-005-03 AC-S2-F13-005-05
  public static void requireReferences(Points points, List<EvidenceFile> files) {
    List<EvidenceRef> refs = points.evidenceRefs();
    List<EvidenceFile> used =
        files.stream()
            .filter(f -> refs.contains(new EvidenceRef(f.fileId(), f.version())))
            .toList();
    if (used.size() != refs.stream().distinct().count()) {
      throw DomainException.validation(
          List.of(
              new ValidationError(
                  "evidenceRefs",
                  "NOT_CURRENT",
                  "A file version is not available for this review.")));
    }
    List<ValidationError> errors = new ArrayList<>();
    check(errors, "disabilityPoint", points.disability(), PriorityCategory.DISABILITY, used);
    check(errors, "hardshipPoint", points.hardship(), PriorityCategory.FINANCIAL_HARDSHIP, used);
    if (!errors.isEmpty()) {
      throw DomainException.validation(errors);
    }
  }

  private static void check(
      List<ValidationError> errors,
      String field,
      int point,
      PriorityCategory category,
      List<EvidenceFile> used) {
    if (point == 1 && used.stream().noneMatch(f -> category.supportedBy(f.slot()))) {
      errors.add(
          new ValidationError(field, "EVIDENCE_REQUIRED", "A point needs a file of its category."));
    }
  }
}
