package vn.edu.hust.dmhust.modules.application.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationDetails;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationError;
import vn.edu.hust.dmhust.modules.application.domain.PriorityCategory;
import vn.edu.hust.dmhust.modules.student.contract.ProfileEvidence;
import vn.edu.hust.dmhust.modules.student.contract.ProfileEvidence.EvidenceFile;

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
}
