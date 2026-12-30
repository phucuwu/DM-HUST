package vn.edu.hust.dmhust.modules.application.application.review;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.application.application.ApplicationActor;
import vn.edu.hust.dmhust.modules.application.application.ApplicationEvidence;
import vn.edu.hust.dmhust.modules.application.application.port.read.IntakeReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationRow;
import vn.edu.hust.dmhust.modules.application.domain.AppealStatus;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationError;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.student.contract.ProfileEvidence;
import vn.edu.hust.dmhust.modules.student.contract.ProfileEvidence.EvidenceContent;
import vn.edu.hust.dmhust.modules.student.contract.ProfileEvidence.EvidenceFile;

/**
 * Staff reads of an applicant's supporting files (analysis S7-H3). Contract C-02 leaves the access
 * check to its caller: the files are reached only through an application the caller may review.
 */
@Service
public class ReadApplicationEvidenceHandler {

  private final ApplicationActor actor;
  private final StaffApplicationReadRepository applications;
  private final IntakeReadRepository intakes;
  private final ProfileEvidence files;
  private final Clock clock;

  public ReadApplicationEvidenceHandler(
      ApplicationActor actor,
      StaffApplicationReadRepository applications,
      IntakeReadRepository intakes,
      ProfileEvidence files,
      Clock clock) {
    this.actor = actor;
    this.applications = applications;
    this.intakes = intakes;
    this.files = files;
    this.clock = clock;
  }

  /**
   * The versions the next decision may use: those of a review, or while an appeal is pending those
   * current now (005-05, 008-05). Not read-only: the contract locks the student row.
   */
  // TRACE: US-S2-F13-005 AC-S2-F13-005-03 AC-S2-F13-005-05
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02
  @Transactional
  public List<EvidenceFile> files(UUID applicationId) {
    StaffApplicationRow row = application(applicationId);
    Instant now = clock.instant();
    boolean appealed =
        row.appeal() != null && AppealStatus.PENDING.name().equals(row.appeal().status());
    Instant closesAt = intakes.intake(row.summary().intakeId()).orElseThrow().closesAt();
    return files.asOf(
        row.summary().studentAccountId(),
        appealed ? now : ApplicationEvidence.reviewCutoff(closesAt, now));
  }

  /** One version of the applicant's files; any other id answers as a missing one. */
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02
  @Transactional(readOnly = true)
  public EvidenceContent content(UUID applicationId, UUID fileId) {
    UUID student = application(applicationId).summary().studentAccountId();
    return files.content(student, fileId).orElseThrow(ApplicationError::notFound);
  }

  private StaffApplicationRow application(UUID id) {
    actor.require(Operation.ACCOMMODATION_APPLICATION_REVIEW);
    return applications.application(id).orElseThrow(ApplicationError::notFound);
  }
}
