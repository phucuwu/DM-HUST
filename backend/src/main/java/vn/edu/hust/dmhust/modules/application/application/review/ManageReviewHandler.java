package vn.edu.hust.dmhust.modules.application.application.review;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.application.application.ApplicationActor;
import vn.edu.hust.dmhust.modules.application.application.ApplicationAudit;
import vn.edu.hust.dmhust.modules.application.application.ApplicationEvidence;
import vn.edu.hust.dmhust.modules.application.application.allocationqueue.ManageQueueCalculationHandler;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationRow;
import vn.edu.hust.dmhust.modules.application.domain.Application;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationError;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationOutcome;
import vn.edu.hust.dmhust.modules.application.domain.QueueTrigger;
import vn.edu.hust.dmhust.modules.application.domain.ReviewDecision;
import vn.edu.hust.dmhust.modules.application.domain.ReviewDecision.Points;
import vn.edu.hust.dmhust.modules.application.domain.ReviewResult;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.ApplicationWriteRepository;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.ApplicationWriteRepository.Overdue;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.ApplicationWriteRepository.Owner;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Staff review decisions and the automatic rejection at the review deadline (US-S2-F13-005). Locks
 * follow contract r2 §5: an approval takes the student's eligibility rows, then {@code
 * application}; a rejection takes only {@code application}. A refused decision rolls back and
 * records nothing.
 */
@Service
public class ManageReviewHandler {

  private final ApplicationActor actor;
  private final ApplicationWriteRepository applications;
  private final StaffApplicationReadRepository reads;
  private final StudentEligibility eligibility;
  private final ApplicationEvidence evidence;
  private final ManageQueueCalculationHandler calculations;
  private final AuditRecorder audit;
  private final TransactionTemplate transaction;
  private final Clock clock;
  private final BusinessCalendar calendar;

  public ManageReviewHandler(
      ApplicationActor actor,
      ApplicationWriteRepository applications,
      StaffApplicationReadRepository reads,
      StudentEligibility eligibility,
      ApplicationEvidence evidence,
      ManageQueueCalculationHandler calculations,
      AuditRecorder audit,
      PlatformTransactionManager transactions,
      Clock clock,
      BusinessCalendar calendar) {
    this.actor = actor;
    this.applications = applications;
    this.reads = reads;
    this.eligibility = eligibility;
    this.evidence = evidence;
    this.calculations = calculations;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
    this.calendar = calendar;
  }

  // TRACE: US-S2-F13-005 AC-S2-F13-005-01 AC-S2-F13-005-03 AC-S2-F13-005-05
  // TRACE: US-S2-F13-005 AC-S2-F13-005-02 AC-S2-F13-005-06 AC-S2-F13-005-07
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02 AC-S2-F13-009-03
  public StaffApplicationRow approve(UUID id, Long revision, Points points) {
    UUID by = actor.require(Operation.ACCOMMODATION_APPLICATION_REVIEW);
    Owner owner = owner(id);
    return transaction.execute(status -> {
      var facts = eligibility.readLocked(owner.studentAccountId());
      Instant now = clock.instant();
      Instant closesAt = applications.closesAt(owner.intakeId()).orElseThrow();
      var files =
          evidence.asOf(owner.studentAccountId(), ApplicationEvidence.reviewCutoff(closesAt, now));
      Application application = open(id, owner, revision, now);
      long seen = application.revision();
      String before = application.status().name();
      application.decide(ReviewResult.APPROVED);
      if (!studying(facts)) {
        throw ApplicationError.STUDENT_NOT_STUDYING.exception();
      }
      ReviewDecision review = ReviewDecision.approve(application, seen, points, by, now, null);
      ApplicationEvidence.requireReferences(points, files);
      record(application, review, before, by, "APPLICATION_APPROVED");
      calculations.recordDecision(application, QueueTrigger.REVIEW_DECISION, now);
      applications.createOutcomes(List.of(ApplicationOutcome.reviewed(application, review)));
      return reads.application(id).orElseThrow();
    });
  }

  // TRACE: US-S2-F13-005 AC-S2-F13-005-01 AC-S2-F13-005-02 AC-S2-F13-005-06 AC-S2-F13-005-07
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02 AC-S2-F13-009-03
  public StaffApplicationRow reject(UUID id, Long revision, String reason) {
    UUID by = actor.require(Operation.ACCOMMODATION_APPLICATION_REVIEW);
    Owner owner = owner(id);
    return transaction.execute(status -> {
      Instant now = clock.instant();
      Application application = open(id, owner, revision, now);
      long seen = application.revision();
      String before = application.status().name();
      application.decide(ReviewResult.REJECTED);
      ReviewDecision review = ReviewDecision.reject(application, seen, reason, by, now, calendar);
      record(application, review, before, by, "APPLICATION_REJECTED");
      applications.createOutcomes(List.of(ApplicationOutcome.reviewed(application, review)));
      return reads.application(id).orElseThrow();
    });
  }

  /**
   * Rejects up to {@code limit} applications left unreviewed at their intake's review deadline,
   * with the system as actor (005-08).
   *
   * @return how many were rejected
   */
  // TRACE: US-S2-F13-005 AC-S2-F13-005-08
  // TRACE: US-S2-F13-009 AC-S2-F13-009-03
  public int rejectOverdue(int limit) {
    Integer done =
        transaction.execute(status -> {
          List<Overdue> due = applications.overdueForUpdate(clock.instant(), limit);
          if (due.isEmpty()) {
            return 0;
          }
          List<Application> rejected = new ArrayList<>(due.size());
          List<ReviewDecision> reviews = new ArrayList<>(due.size());
          List<AuditEntry> entries = new ArrayList<>(due.size());
          List<ApplicationOutcome> outcomes = new ArrayList<>(due.size());
          for (Overdue o : due) {
            Application application = o.application();
            long seen = application.revision();
            String before = application.status().name();
            application.decide(ReviewResult.REJECTED);
            ReviewDecision review =
                ReviewDecision.rejectAtDeadline(application, seen, o.reviewDeadline(), calendar);
            rejected.add(application);
            reviews.add(review);
            entries.add(
                ApplicationAudit.bySystem(
                    "APPLICATION_REJECTED",
                    ApplicationAudit.TARGET_APPLICATION,
                    application.id(),
                    Map.of("status", before),
                    values(application, review),
                    o.reviewDeadline()));
            outcomes.add(ApplicationOutcome.reviewed(application, review));
          }
          applications.saveRejectedBatch(rejected);
          applications.createReviewsBatch(reviews);
          audit.recordBatch(entries);
          applications.createOutcomes(outcomes);
          return due.size();
        });
    return done == null ? 0 : done;
  }

  private Owner owner(UUID id) {
    return applications.owner(id).orElseThrow(ApplicationError::notFound);
  }

  /**
   * The locked application at the revision the reviewer saw, while ordinary review is open: from
   * the deadline on, only the automatic rejection decides (005-06).
   */
  private Application open(UUID id, Owner owner, Long revision, Instant now) {
    Application application =
        applications.findForUpdate(id).orElseThrow(ApplicationError::notFound);
    application.requireRevision(revision);
    Instant deadline = applications.reviewDeadline(owner.intakeId()).orElse(null);
    if (deadline != null && !now.isBefore(deadline)) {
      throw ApplicationError.REVIEW_CLOSED.exception();
    }
    return application;
  }

  /** Enrollment STUDYING at review time (005-02). */
  // TRACE: US-S2-F13-005 AC-S2-F13-005-02
  static boolean studying(StudentEligibility.Facts facts) {
    return facts.enrollment().filter(e -> e == StudentEligibility.Enrollment.STUDYING).isPresent();
  }

  private void record(
      Application application, ReviewDecision review, String before, UUID by, String event) {
    applications.save(application, by, false);
    applications.createReview(review);
    audit.record(
        ApplicationAudit.byStaff(
            by,
            event,
            ApplicationAudit.TARGET_APPLICATION,
            application.id(),
            Map.of("status", before),
            values(application, review)));
  }

  static Map<String, Object> values(Application application, ReviewDecision review) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("status", application.status().name());
    values.put("revision", application.revision());
    values.put("reviewId", review.id().toString());
    values.put("reviewedRevision", review.applicationRevision());
    values.put("reason", review.reason());
    values.put("disabilityPoint", review.disabilityPoint());
    values.put("hardshipPoint", review.hardshipPoint());
    values.put("decidedAt", review.decidedAt().toString());
    values.put(
        "appealOpenUntil",
        review.appealOpenUntil() == null ? null : review.appealOpenUntil().toString());
    if (review.viaAppealId() != null) {
      values.put("viaAppealId", review.viaAppealId().toString());
    }
    return values;
  }
}
