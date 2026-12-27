package vn.edu.hust.dmhust.modules.application.application.application;

import java.time.Clock;
import java.time.Instant;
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
import vn.edu.hust.dmhust.modules.application.application.port.read.ApplicationReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.OwnApplicationRow;
import vn.edu.hust.dmhust.modules.application.contract.AssignmentOverlapProbe;
import vn.edu.hust.dmhust.modules.application.domain.Application;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationDetails;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationError;
import vn.edu.hust.dmhust.modules.application.domain.Intake;
import vn.edu.hust.dmhust.modules.application.domain.StayRange;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.ApplicationWriteRepository;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.ApplicationWriteRepository.Owner;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.IntakeWriteRepository;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;
import vn.edu.hust.dmhust.platform.error.ValidationError;
import vn.edu.hust.dmhust.platform.persistence.lock.TransactionKeyLock;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * A student's submit, edit and withdraw commands (US-S2-F13-002 and 004). Locks follow plan.md
 * "Transactions and locks" and the global order of contract r2 §5: eligibility ({@code
 * user_account}, {@code student}), then {@code intake}, then {@code application}, then the shared
 * per-student key. Every check that guards a write is a fresh query after those locks. A refused
 * command rolls back and leaves nothing.
 */
@Service
public class ManageApplicationHandler {

  /** The per-student key shared with 2.05 (C-14, B-3). */
  static final String STUDENT_KEY = "student-residency";

  private final ApplicationActor actor;
  private final ApplicationWriteRepository applications;
  private final ApplicationReadRepository reads;
  private final IntakeWriteRepository intakes;
  private final StudentEligibility eligibility;
  private final ApplicationEvidence evidence;
  private final AssignmentOverlapProbe probe;
  private final TransactionKeyLock keyLock;
  private final AuditRecorder audit;
  private final TransactionTemplate transaction;
  private final Clock clock;
  private final BusinessCalendar calendar;

  public ManageApplicationHandler(
      ApplicationActor actor,
      ApplicationWriteRepository applications,
      ApplicationReadRepository reads,
      IntakeWriteRepository intakes,
      StudentEligibility eligibility,
      ApplicationEvidence evidence,
      AssignmentOverlapProbe probe,
      TransactionKeyLock keyLock,
      AuditRecorder audit,
      PlatformTransactionManager transactions,
      Clock clock,
      BusinessCalendar calendar) {
    this.actor = actor;
    this.applications = applications;
    this.reads = reads;
    this.intakes = intakes;
    this.eligibility = eligibility;
    this.evidence = evidence;
    this.probe = probe;
    this.keyLock = keyLock;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
    this.calendar = calendar;
  }

  // TRACE: US-S2-F13-002 AC-S2-F13-002-01 AC-S2-F13-002-02 AC-S2-F13-002-03 AC-S2-F13-002-04
  // TRACE: US-S2-F13-002 AC-S2-F13-002-05 AC-S2-F13-002-06 AC-S2-F13-002-07 AC-S2-F13-002-08
  // TRACE: US-S2-F13-002 AC-S2-F13-002-09
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02 AC-S2-F13-009-03
  public OwnApplicationRow submit(UUID intakeId, ApplicationInput input, boolean declaration) {
    UUID student = actor.requireStudent();
    ApplicationDetails details = input.details();
    if (!declaration) {
      throw DomainException.validation(
          List.of(new ValidationError("declarationAccepted", "REQUIRED", "Must be accepted.")));
    }
    return transaction.execute(status -> {
      requireEligible(eligibility.readLocked(student));
      var files = evidence.asOf(student, clock.instant());
      Intake intake = intakes.findForShare(intakeId).orElseThrow(ApplicationError::notFound);
      Instant now = clock.instant();
      requireOpen(intake, now);
      requireInside(intake, details.stay());
      ApplicationEvidence.requireClaims(details, files);
      keyLock.lock(STUDENT_KEY, student);
      requireNoConflict(intakeId, student, null, details.stay());
      int year = now.atZone(calendar.zone()).getYear();
      Application application =
          Application.submit(
              UUID.randomUUID(),
              applications.nextReference(year),
              intakeId,
              student,
              details,
              true,
              now);
      applications.create(application, student);
      audit.record(
          ApplicationAudit.byStudent(
              student,
              "APPLICATION_SUBMITTED",
              ApplicationAudit.TARGET_APPLICATION,
              application.id(),
              null,
              values(application)));
      return reads.ownApplication(student, application.id()).orElseThrow();
    });
  }

  // TRACE: US-S2-F13-004 AC-S2-F13-004-01 AC-S2-F13-004-02 AC-S2-F13-004-03
  // TRACE: US-S2-F13-002 AC-S2-F13-002-04 AC-S2-F13-002-06 AC-S2-F13-002-08
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02 AC-S2-F13-009-03
  public OwnApplicationRow edit(UUID id, Long revision, ApplicationInput input) {
    UUID student = actor.requireStudent();
    ApplicationDetails details = input.details();
    Owner owner = own(id, student);
    return transaction.execute(status -> {
      var facts = eligibility.readLocked(student);
      var files = evidence.asOf(student, clock.instant());
      Intake intake = intakes.findForShare(owner.intakeId()).orElseThrow();
      Application application = locked(id, student, revision);
      Map<String, Object> before = values(application);
      Instant now = clock.instant();
      application.edit(details, now);
      requireOpen(intake, now);
      requireEligible(facts);
      requireInside(intake, details.stay());
      ApplicationEvidence.requireClaims(details, files);
      keyLock.lock(STUDENT_KEY, student);
      requireNoConflict(owner.intakeId(), student, id, details.stay());
      applications.save(application, student, true);
      audit.record(
          ApplicationAudit.byStudent(
              student,
              "APPLICATION_EDITED",
              ApplicationAudit.TARGET_APPLICATION,
              id,
              before,
              values(application)));
      return reads.ownApplication(student, id).orElseThrow();
    });
  }

  // TRACE: US-S2-F13-004 AC-S2-F13-004-04 AC-S2-F13-004-05 AC-S2-F13-004-06
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02 AC-S2-F13-009-03
  public OwnApplicationRow withdraw(UUID id, Long revision, String reason) {
    UUID student = actor.requireStudent();
    own(id, student);
    return transaction.execute(status -> {
      Application application = locked(id, student, revision);
      String before = application.status().name();
      application.withdraw(reason, clock.instant());
      applications.save(application, student, false);
      Map<String, Object> newValues = new LinkedHashMap<>();
      newValues.put("status", application.status().name());
      newValues.put("withdrawalReason", application.withdrawalReason());
      audit.record(
          ApplicationAudit.byStudent(
              student,
              "APPLICATION_WITHDRAWN",
              ApplicationAudit.TARGET_APPLICATION,
              id,
              Map.of("status", before),
              newValues));
      return reads.ownApplication(student, id).orElseThrow();
    });
  }

  /** The application's owner; a foreign id answers as a missing one (003-02). */
  private Owner own(UUID id, UUID student) {
    return applications
        .owner(id)
        .filter(o -> o.studentAccountId().equals(student))
        .orElseThrow(ApplicationError::notFound);
  }

  private Application locked(UUID id, UUID student, Long revision) {
    Application application =
        applications
            .findForUpdate(id)
            .filter(a -> a.studentAccountId().equals(student))
            .orElseThrow(ApplicationError::notFound);
    application.requireRevision(revision);
    return application;
  }

  /** Active account, approved profile, enrollment STUDYING; the failed gate is named (002-02). */
  // TRACE: US-S2-F13-002 AC-S2-F13-002-02 BR-AUTH-03
  private static void requireEligible(StudentEligibility.Facts facts) {
    String gate = null;
    if (!facts.accountActive()) {
      gate = "ACCOUNT_INACTIVE";
    } else if (!facts.profileApproved()) {
      gate = "PROFILE_NOT_APPROVED";
    } else if (!facts.eligibleForAccommodation()) {
      gate = "NOT_STUDYING";
    }
    if (gate != null) {
      ApplicationError error = ApplicationError.STUDENT_NOT_ELIGIBLE;
      throw new DomainException(
          ErrorKind.CONFLICT,
          error.name(),
          error.message(),
          List.of(new ValidationError("eligibility", gate, error.message())),
          null);
    }
  }

  // TRACE: US-S2-F13-002 AC-S2-F13-002-03 AC-S2-F13-001-03
  private static void requireOpen(Intake intake, Instant now) {
    if (!intake.isOpenAt(now)) {
      throw ApplicationError.INTAKE_NOT_OPEN.exception();
    }
  }

  // TRACE: US-S2-F13-002 AC-S2-F13-002-04
  private static void requireInside(Intake intake, StayRange stay) {
    StayRange outer = new StayRange(intake.draft().stayStart(), intake.draft().stayEnd());
    if (!stay.within(outer)) {
      throw ApplicationError.STAY_OUTSIDE_INTAKE.exception();
    }
  }

  /** The checks under the per-student key, each a fresh query (002-05, 002-06, 002-09). */
  // TRACE: US-S2-F13-002 AC-S2-F13-002-06
  private void requireNoConflict(UUID intakeId, UUID student, UUID exceptId, StayRange stay) {
    if (applications.activeExists(intakeId, student, exceptId)) {
      throw ApplicationError.APPLICATION_ACTIVE_EXISTS.exception();
    }
    if (applications.pendingAppealExists(intakeId, student)) {
      throw ApplicationError.APPEAL_PENDING.exception();
    }
    if (probe.hasOverlappingAssignment(student, stay.start(), stay.end())) {
      throw ApplicationError.ASSIGNMENT_STAY_OVERLAP.exception();
    }
  }

  private static Map<String, Object> values(Application a) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("reference", a.reference());
    values.put("intakeId", a.intakeId().toString());
    values.put("status", a.status().name());
    values.put("stayStart", a.details().stay().start().toString());
    values.put("stayEnd", a.details().stay().end().toString());
    values.put("preferences", a.details().preferences());
    values.put("claimsDisability", a.details().claimsDisability());
    values.put("claimsHardship", a.details().claimsHardship());
    values.put("applicationTime", a.applicationTime().toString());
    values.put("revision", a.revision());
    return values;
  }
}
