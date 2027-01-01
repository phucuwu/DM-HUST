package vn.edu.hust.dmhust.modules.application.application.appeal;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.application.application.ApplicationActor;
import vn.edu.hust.dmhust.modules.application.application.ApplicationAudit;
import vn.edu.hust.dmhust.modules.application.application.ApplicationEvidence;
import vn.edu.hust.dmhust.modules.application.application.allocationqueue.ManageQueueCalculationHandler;
import vn.edu.hust.dmhust.modules.application.application.port.read.AppealRow;
import vn.edu.hust.dmhust.modules.application.application.port.read.ApplicationReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.OwnApplicationRow;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationReadRepository;
import vn.edu.hust.dmhust.modules.application.domain.Appeal;
import vn.edu.hust.dmhust.modules.application.domain.AppealFile;
import vn.edu.hust.dmhust.modules.application.domain.Application;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationError;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationOutcome;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationStatus;
import vn.edu.hust.dmhust.modules.application.domain.QueueTrigger;
import vn.edu.hust.dmhust.modules.application.domain.ReviewDecision;
import vn.edu.hust.dmhust.modules.application.domain.ReviewDecision.Points;
import vn.edu.hust.dmhust.modules.application.domain.ReviewResult;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.ApplicationWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.audit.AuditSearch;
import vn.edu.hust.dmhust.platform.audit.AuditSearchView;

/**
 * Appeals against a rejection: the student files one, any Accommodation Staff member decides it
 * once (US-S2-F13-008). Locks: {@code application} FOR UPDATE, then the appeal FOR UPDATE; an
 * uphold takes the student's eligibility rows first (plan.md "Decide appeal", S4-H3).
 */
@Service
public class ManageAppealHandler {

  private final ApplicationActor actor;
  private final ApplicationWriteRepository applications;
  private final ApplicationReadRepository ownReads;
  private final StaffApplicationReadRepository staffReads;
  private final StudentEligibility eligibility;
  private final ApplicationEvidence evidence;
  private final ManageQueueCalculationHandler calculations;
  private final AuditRecorder audit;
  private final AuditQuery auditHistory;
  private final TransactionTemplate transaction;
  private final Clock clock;

  public ManageAppealHandler(
      ApplicationActor actor,
      ApplicationWriteRepository applications,
      ApplicationReadRepository ownReads,
      StaffApplicationReadRepository staffReads,
      StudentEligibility eligibility,
      ApplicationEvidence evidence,
      ManageQueueCalculationHandler calculations,
      AuditRecorder audit,
      AuditQuery auditHistory,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.actor = actor;
    this.applications = applications;
    this.ownReads = ownReads;
    this.staffReads = staffReads;
    this.eligibility = eligibility;
    this.evidence = evidence;
    this.calculations = calculations;
    this.audit = audit;
    this.auditHistory = auditHistory;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /**
   * The student's appeal against the latest rejection of an own application; the application stays
   * Rejected and out of the queue (008-01, 008-03). Files are optional and stored with it (008-02).
   */
  // TRACE: US-S2-F13-008 AC-S2-F13-008-01 AC-S2-F13-008-02 AC-S2-F13-008-03
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02 AC-S2-F13-009-03
  public OwnApplicationRow file(
      UUID applicationId, String reason, List<AppealFile.Source> contents) {
    UUID student = actor.requireStudent();
    applications
        .owner(applicationId)
        .filter(o -> o.studentAccountId().equals(student))
        .orElseThrow(ApplicationError::notFound);
    List<AppealFile> files = AppealFile.all(contents);
    return transaction.execute(status -> {
      Application application =
          applications.findForUpdate(applicationId).orElseThrow(ApplicationError::notFound);
      ReviewDecision rejection =
          applications
              .latestReview(applicationId)
              .filter(r -> r.result() == ReviewResult.REJECTED)
              .filter(r -> application.status() == ApplicationStatus.REJECTED)
              .orElseThrow(ApplicationError.APPLICATION_STATE_CONFLICT::exception);
      if (applications.appealExists(rejection.id())) {
        throw ApplicationError.APPEAL_EXISTS.exception();
      }
      Appeal appeal = Appeal.file(rejection, reason, clock.instant());
      applications.createAppeal(appeal);
      applications.createAppealFiles(appeal, files);
      Map<String, Object> values = new LinkedHashMap<>();
      values.put("applicationId", applicationId.toString());
      values.put("rejectionReviewId", rejection.id().toString());
      values.put("reason", appeal.reason());
      values.put("status", appeal.status().name());
      if (!files.isEmpty()) {
        values.put("fileIds", files.stream().map(f -> f.id().toString()).toList());
      }
      audit.record(
          ApplicationAudit.byStudent(
              student, "APPEAL_FILED", ApplicationAudit.TARGET_APPEAL, appeal.id(), null, values));
      return ownReads.ownApplication(student, applicationId).orElseThrow();
    });
  }

  /**
   * Upholds a pending appeal: a new approval through the appeal, the rejection and the appeal kept.
   * The student must be STUDYING (008-07).
   */
  // TRACE: US-S2-F13-008 AC-S2-F13-008-04 AC-S2-F13-008-05 AC-S2-F13-008-07
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02 AC-S2-F13-009-03
  public AppealRow uphold(UUID appealId, String note, Points points) {
    UUID by = actor.require(Operation.ACCOMMODATION_APPEAL_REVIEW);
    Owner owner = ownerOf(appealId);
    return transaction.execute(status -> {
      var facts = eligibility.readLocked(owner.studentAccountId());
      Instant now = clock.instant();
      // An appeal may rely on files saved after the window closed (008-05).
      var files = evidence.asOf(owner.studentAccountId(), now);
      Application application = applications.findForUpdate(owner.applicationId()).orElseThrow();
      Appeal appeal = applications.findAppealForUpdate(appealId).orElseThrow();
      appeal.uphold(note, by, now);
      long seen = application.revision();
      application.applyUpheldAppeal();
      if (!facts
          .enrollment()
          .filter(e -> e == StudentEligibility.Enrollment.STUDYING)
          .isPresent()) {
        throw ApplicationError.STUDENT_NOT_STUDYING.exception();
      }
      ReviewDecision review =
          ReviewDecision.approve(application, seen, points, by, now, appeal.id());
      ApplicationEvidence.requireReferences(points, files);
      applications.save(application, by, false);
      applications.createReview(review);
      applications.saveAppeal(appeal);
      Map<String, Object> values = decision(appeal);
      values.put("applicationStatus", application.status().name());
      values.put("reviewId", review.id().toString());
      values.put("disabilityPoint", review.disabilityPoint());
      values.put("hardshipPoint", review.hardshipPoint());
      audit.record(
          ApplicationAudit.correcting(
              by,
              "APPEAL_UPHELD",
              ApplicationAudit.TARGET_APPEAL,
              appealId,
              Map.of("status", "PENDING"),
              values,
              rejectionEntry(owner.applicationId())));
      calculations.recordDecision(application, QueueTrigger.APPEAL_UPHELD, now);
      applications.createOutcomes(List.of(ApplicationOutcome.appealDecided(application, appeal)));
      return staffReads.appeal(appealId).orElseThrow();
    });
  }

  /** Dismisses a pending appeal with a note; the rejection stands (008-04). */
  // TRACE: US-S2-F13-008 AC-S2-F13-008-04
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02 AC-S2-F13-009-03
  public AppealRow dismiss(UUID appealId, String note) {
    UUID by = actor.require(Operation.ACCOMMODATION_APPEAL_REVIEW);
    Owner owner = ownerOf(appealId);
    return transaction.execute(status -> {
      Application application = applications.findForUpdate(owner.applicationId()).orElseThrow();
      Appeal appeal = applications.findAppealForUpdate(appealId).orElseThrow();
      appeal.dismiss(note, by, clock.instant());
      applications.saveAppeal(appeal);
      audit.record(
          ApplicationAudit.byStaff(
              by,
              "APPEAL_DISMISSED",
              ApplicationAudit.TARGET_APPEAL,
              appealId,
              Map.of("status", "PENDING"),
              decision(appeal)));
      applications.createOutcomes(List.of(ApplicationOutcome.appealDecided(application, appeal)));
      return staffReads.appeal(appealId).orElseThrow();
    });
  }

  private Owner ownerOf(UUID appealId) {
    UUID applicationId =
        applications.appealApplication(appealId).orElseThrow(ApplicationError::notFound);
    UUID student = applications.owner(applicationId).orElseThrow().studentAccountId();
    return new Owner(applicationId, student);
  }

  private static Map<String, Object> decision(Appeal appeal) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("status", appeal.status().name());
    values.put("decisionNote", appeal.decisionNote());
    values.put("decidedAt", appeal.decidedAt().toString());
    return values;
  }

  /** The application of an appeal and its student. */
  private record Owner(UUID applicationId, UUID studentAccountId) {}

  /**
   * The audit row of the rejection an uphold overturns: the application's latest one, because a
   * rejected application cannot be rejected again. Null for a rejection audited before the rows
   * carried their domain.
   */
  private UUID rejectionEntry(UUID applicationId) {
    return auditHistory
        .search(
            new AuditSearch(
                Set.of(ApplicationAudit.DOMAIN),
                ApplicationAudit.TARGET_APPLICATION,
                applicationId.toString(),
                ApplicationAudit.APPLICATION_REJECTED,
                null,
                null,
                null,
                null,
                0,
                1))
        .stream()
        .findFirst()
        .map(AuditSearchView::id)
        .orElse(null);
  }
}
