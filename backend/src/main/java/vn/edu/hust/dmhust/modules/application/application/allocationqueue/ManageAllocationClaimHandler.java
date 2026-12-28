package vn.edu.hust.dmhust.modules.application.application.allocationqueue;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.application.application.ApplicationActor;
import vn.edu.hust.dmhust.modules.application.contract.AllocationClaim;
import vn.edu.hust.dmhust.modules.application.domain.Application;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationError;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.ApplicationWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Enrollment;
import vn.edu.hust.dmhust.platform.audit.AuditContext;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * The claim 2.05 makes inside its allocating transaction (US-S2-F13-007; contract
 * allocation-queue.md r2 §3). It has no transaction of its own, so a later failure of the caller
 * restores the application. The caller already holds the student's eligibility rows; the claim only
 * reads them, because locking them after {@code application} would break the global lock order.
 */
@Service
public class ManageAllocationClaimHandler implements AllocationClaim {

  private final ApplicationActor actor;
  private final ApplicationWriteRepository applications;
  private final StudentEligibility eligibility;
  private final AuditRecorder audit;
  private final Clock clock;

  public ManageAllocationClaimHandler(
      ApplicationActor actor,
      ApplicationWriteRepository applications,
      StudentEligibility eligibility,
      AuditRecorder audit,
      Clock clock) {
    this.actor = actor;
    this.applications = applications;
    this.eligibility = eligibility;
    this.audit = audit;
    this.clock = clock;
  }

  // TRACE: US-S2-F13-007 AC-S2-F13-007-01 AC-S2-F13-007-02 AC-S2-F13-007-03 AC-S2-F13-007-04
  // TRACE: US-S2-F13-006 AC-S2-F13-006-06 AC-S2-F13-006-07
  // TRACE: US-S2-F13-004 AC-S2-F13-004-03 AC-S2-F13-004-05 AC-S2-F13-004-07
  @Override
  public ClaimedApplication claim(UUID applicationId, long expectedRevision) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()) {
      throw new IllegalStateException("A claim needs the caller's transaction");
    }
    UUID by = actor.require(Operation.ROOM_ALLOCATE);
    Application application =
        applications
            .findForUpdate(applicationId)
            .orElseThrow(() ->
                DomainException.notFound(
                    "APPLICATION_NOT_FOUND", "The application was not found."));
    Instant now = clock.instant(); // after the lock: a wait cannot carry a claim past the cutoff
    application.requireRevision(expectedRevision);
    application.claim(now);
    Instant closesAt = applications.allocationClosesAt(application.intakeId()).orElse(null);
    if (closesAt == null || !now.isBefore(closesAt)) {
      throw ApplicationError.ALLOCATION_CLOSED.exception();
    }
    requireEligible(eligibility.read(application.studentAccountId()));

    applications.save(application, by, false);
    audit.record(
        AuditEntry.byUser(
                by,
                "APPLICATION_CLAIMED",
                "APPLICATION",
                applicationId.toString(),
                Map.of("allocated", false, "revision", expectedRevision),
                Map.of(
                    "allocated",
                    true,
                    "revision",
                    application.revision(),
                    "allocatedAt",
                    now.toString()))
            .withContext(new AuditContext("APPLICATION", "ACCOMMODATION_STAFF", null, null)));
    return new ClaimedApplication(
        applicationId,
        application.revision(),
        application.studentAccountId(),
        application.intakeId(),
        application.details().stay().start(),
        application.details().stay().end(),
        now);
  }

  private static void requireEligible(StudentEligibility.Facts facts) {
    if (!facts.accountActive()) {
      throw ApplicationError.ACCOUNT_INACTIVE.exception();
    }
    if (facts.enrollment().filter(e -> e == Enrollment.STUDYING).isEmpty()) {
      throw ApplicationError.STUDENT_NOT_STUDYING.exception();
    }
  }
}
