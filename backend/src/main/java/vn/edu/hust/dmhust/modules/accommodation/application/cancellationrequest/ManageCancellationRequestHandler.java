package vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.accommodation.application.AccommodationAudit;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.CancellationRequestReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.CancellationRequestRow;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.OwnAssignmentRow;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.RoomAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.AccommodationError;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequest;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.CancellationRequestWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.persistence.lock.TransactionKeyLock;

/**
 * A student's own pre-arrival cancellation requests (US-S2-F14-004). Each command runs in the
 * transaction of {@link AuditedOperations}: a success records its audit row with the change, and a
 * business refusal (409) records a REJECTED row after the rollback. Validation errors and NOT_FOUND
 * write no audit row, so no other student's record id enters the trail.
 *
 * <p>Locks follow the global order (constitution §V): the per-student key {@code student-residency}
 * first (contract C-14), then the request row. The key serializes every residency write of one
 * student, so two concurrent submits leave exactly one PENDING request.
 */
@Service
public class ManageCancellationRequestHandler {

  /** The per-student key shared with 2.04 (contract C-14). */
  static final String STUDENT_KEY = "student-residency";

  private final IdentityQueries identity;
  private final RoomAssignmentReadRepository assignments;
  private final CancellationRequestReadRepository requests;
  private final CancellationRequestWriteRepository writes;
  private final TransactionKeyLock keyLock;
  private final AuditRecorder audit;
  private final AuditedOperations audited;
  private final Clock clock;

  public ManageCancellationRequestHandler(
      IdentityQueries identity,
      RoomAssignmentReadRepository assignments,
      CancellationRequestReadRepository requests,
      CancellationRequestWriteRepository writes,
      TransactionKeyLock keyLock,
      AuditRecorder audit,
      AuditedOperations audited,
      Clock clock) {
    this.identity = identity;
    this.assignments = assignments;
    this.requests = requests;
    this.writes = writes;
    this.keyLock = keyLock;
    this.audit = audit;
    this.audited = audited;
    this.clock = clock;
  }

  /**
   * Files a reasoned request on the caller's own ALLOCATED assignment. The reason is checked first,
   * so an invalid reason is a 400 whatever the assignment (http-api.md §2).
   */
  // TRACE: US-S2-F14-004 AC-S2-F14-004-01 AC-S2-F14-004-02 AC-S2-F14-009-03 BR-AUTH-04
  public CancellationRequestRow submit(UUID assignmentId, String reason) {
    UUID student = student();
    String valid = CancellationRequest.validReason(reason);
    return audited.run(
        () -> {
          keyLock.lock(STUDENT_KEY, student);
          OwnAssignmentRow assignment =
              assignments.findOwn(assignmentId, student).orElseThrow(DomainException::notFound);
          if (assignment.status() != AssignmentStatus.ALLOCATED) {
            throw AccommodationError.ASSIGNMENT_STATE_CONFLICT.exception();
          }
          if (requests.hasPending(assignmentId)) {
            throw AccommodationError.CANCELLATION_REQUEST_PENDING.exception();
          }
          CancellationRequest request =
              CancellationRequest.submit(UUID.randomUUID(), assignmentId, valid, now());
          CancellationRequest stored = writes.create(request);
          audit.record(AccommodationAudit.submitted(student, stored));
          return row(stored);
        },
        failure ->
            AccommodationError.ASSIGNMENT_STATE_CONFLICT.is(failure)
                    || AccommodationError.CANCELLATION_REQUEST_PENDING.is(failure)
                ? Optional.of(
                    AccommodationAudit.submitRefused(
                        student, assignmentId, valid, ((DomainException) failure).code(), now()))
                : Optional.empty());
  }

  /** Withdraws the caller's own PENDING request; the row stays, WITHDRAWN, with its time. */
  // TRACE: US-S2-F14-004 AC-S2-F14-004-03 AC-S2-F14-004-02 AC-S2-F14-009-03 BR-AUTH-04
  public CancellationRequestRow withdraw(UUID requestId) {
    UUID student = student();
    return audited.run(
        () -> {
          keyLock.lock(STUDENT_KEY, student);
          requests.findOwnRequest(requestId, student).orElseThrow(DomainException::notFound);
          CancellationRequest current =
              writes.lockById(requestId).orElseThrow(DomainException::notFound);
          CancellationRequest withdrawn = current.withdraw(now());
          CancellationRequest stored = writes.update(withdrawn);
          audit.record(AccommodationAudit.withdrawn(student, stored));
          return row(stored);
        },
        failure ->
            AccommodationError.CANCELLATION_REQUEST_STATE_CONFLICT.is(failure)
                ? Optional.of(
                    AccommodationAudit.withdrawRefused(
                        student, requestId, ((DomainException) failure).code(), now()))
                : Optional.empty());
  }

  /** The signed-in Student; the web interceptor has already refused anyone else. */
  private UUID student() {
    CurrentAccount account =
        identity
            .current()
            .filter(CurrentAccount::isStudent)
            .orElseThrow(() ->
                DomainException.unauthenticated("AUTH_REQUIRED", "Authentication is required."));
    return account.accountId();
  }

  /** The recording instant at the database's precision (http-api.md §2, "Time"). */
  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  private static CancellationRequestRow row(CancellationRequest request) {
    return new CancellationRequestRow(
        request.id(),
        request.assignmentId(),
        request.status(),
        request.reason(),
        request.submittedAt(),
        request.withdrawnAt(),
        request.decidedAt(),
        request.decisionReason());
  }
}
