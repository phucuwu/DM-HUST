package vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.accommodation.application.AccommodationAudit;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.AccommodationActor;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StaffScope;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.CancellationRequestReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffAssignmentRow;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffRequestReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffRequestRow;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.ResidencyLocks;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.ResidencyLocks.Locked;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StaffAssignmentResult;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StaffAssignmentViews;
import vn.edu.hust.dmhust.modules.accommodation.domain.AccommodationError;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentOutcome;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationKind;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequest;
import vn.edu.hust.dmhust.modules.accommodation.domain.OutcomeType;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.AssignmentOutcomeWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.CancellationRequestWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.ResidencyEventWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.RoomAssignmentWriteRepository;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Ends an assignment before arrival: staff decide a student's request (US-S2-F14-004, T-10 and T-11
 * of http-api.md) or cancel a no-show or unusable assignment themselves (US-S2-F14-005, T-8).
 * Nothing here touches the application, which keeps its allocation and never re-enters 2.04's
 * queue, or any finance record: a cancelled reservation has no fee.
 */
@Service
public class ManageAssignmentCancellationHandler {

  private final AccommodationActor actor;
  private final StaffScope scope;
  private final StaffAssignmentReadRepository assignmentReads;
  private final StaffRequestReadRepository requestReads;
  private final CancellationRequestReadRepository pending;
  private final ResidencyLocks locks;
  private final RoomAssignmentWriteRepository assignments;
  private final CancellationRequestWriteRepository requests;
  private final ResidencyEventWriteRepository events;
  private final AssignmentOutcomeWriteRepository outcomes;
  private final StaffAssignmentViews assignmentViews;
  private final StaffRequestViews requestViews;
  private final AuditRecorder audit;
  private final AuditedOperations audited;

  public ManageAssignmentCancellationHandler(
      AccommodationActor actor,
      StaffScope scope,
      StaffAssignmentReadRepository assignmentReads,
      StaffRequestReadRepository requestReads,
      CancellationRequestReadRepository pending,
      ResidencyLocks locks,
      RoomAssignmentWriteRepository assignments,
      CancellationRequestWriteRepository requests,
      ResidencyEventWriteRepository events,
      AssignmentOutcomeWriteRepository outcomes,
      StaffAssignmentViews assignmentViews,
      StaffRequestViews requestViews,
      AuditRecorder audit,
      AuditedOperations audited) {
    this.actor = actor;
    this.scope = scope;
    this.assignmentReads = assignmentReads;
    this.requestReads = requestReads;
    this.pending = pending;
    this.locks = locks;
    this.assignments = assignments;
    this.requests = requests;
    this.events = events;
    this.outcomes = outcomes;
    this.assignmentViews = assignmentViews;
    this.requestViews = requestViews;
    this.audit = audit;
    this.audited = audited;
  }

  /** Cancels an ALLOCATED assignment from {@code effectiveAt}, or now when null. */
  // TRACE: US-S2-F14-005 AC-S2-F14-005-02 AC-S2-F14-005-03
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F14-009 AC-S2-F14-009-04
  public StaffAssignmentResult cancel(UUID assignmentId, String reason, Instant effectiveAt) {
    UUID staff = actor.require(Operation.ASSIGNMENT_CANCEL);
    String valid = CancellationRequest.validReason(reason);
    StaffAssignmentRow seen =
        assignmentReads.find(assignmentId).orElseThrow(DomainException::notFound);
    UUID roomId = seen.assignment().roomId();
    scope.room(staff, roomId);
    Map<String, Object> attempt = new LinkedHashMap<>();
    attempt.put("reason", valid);
    if (effectiveAt != null) {
      attempt.put("effectiveAt", effectiveAt.toString());
    }
    return audited(
        staff,
        AccommodationAudit.ASSIGNMENT_CANCELLED,
        AccommodationAudit.TARGET_ASSIGNMENT,
        assignmentId,
        attempt,
        () -> {
          Locked locked =
              locks.acquire(
                  staff,
                  seen.assignment().studentAccountId(),
                  Set.of(roomId),
                  seen.assignment().reservation());
          RoomAssignment current = lock(assignmentId);
          Instant at = locked.effective(effectiveAt);
          RoomAssignment cancelled = current.cancel(at, CancellationKind.STAFF);
          if (at.isBefore(seen.createdAt())) {
            throw AccommodationError.EFFECTIVE_TIME_OUT_OF_ORDER.exception();
          }
          if (pending.hasPending(assignmentId)) {
            throw AccommodationError.CANCELLATION_REQUEST_PENDING.exception();
          }
          ResidencyEvent event = store(staff, locked, cancelled, valid);
          audit.record(
              AccommodationAudit.assignmentChanged(
                  staff,
                  AccommodationAudit.ASSIGNMENT_CANCELLED,
                  assignmentId,
                  AccommodationAudit.values(current),
                  AccommodationAudit.values(cancelled),
                  valid,
                  at));
          StaffAssignmentResult result = assignmentViews.stored(assignmentId);
          outcomes.create(AssignmentOutcome.of(OutcomeType.CANCELLED, event, cancelled));
          return result;
        });
  }

  /** Approves a PENDING request; its assignment is CANCELLED from now. */
  // TRACE: US-S2-F14-004 AC-S2-F14-004-04 AC-S2-F14-004-05 BR-RM-40
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F14-009 AC-S2-F14-009-04
  public StaffRequestResult approve(UUID requestId, String reason) {
    return decide(requestId, reason, true);
  }

  /** Rejects a PENDING request; its assignment stays ALLOCATED and can be checked in. */
  // TRACE: US-S2-F14-004 AC-S2-F14-004-04 BR-RM-40
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F14-009 AC-S2-F14-009-04
  public StaffRequestResult reject(UUID requestId, String reason) {
    return decide(requestId, reason, false);
  }

  private StaffRequestResult decide(UUID requestId, String reason, boolean approved) {
    UUID staff = actor.require(Operation.ASSIGNMENT_CANCELLATION_DECIDE);
    String valid = CancellationRequest.optionalReason(reason);
    StaffRequestRow seen = requestReads.find(requestId).orElseThrow(DomainException::notFound);
    RoomLabel room = scope.room(staff, seen.roomId());
    UUID assignmentId = seen.request().assignmentId();
    RoomAssignment reserved =
        assignmentReads
            .find(assignmentId)
            .map(StaffAssignmentRow::assignment)
            .orElseThrow(DomainException::notFound);
    return audited(
        staff,
        approved
            ? AccommodationAudit.CANCELLATION_REQUEST_APPROVED
            : AccommodationAudit.CANCELLATION_REQUEST_REJECTED,
        AccommodationAudit.TARGET_REQUEST,
        requestId,
        valid == null ? Map.of() : Map.of("reason", valid),
        () -> {
          // Only an approval frees a bed, so only it locks the room (plan.md, lock order).
          Locked locked =
              approved
                  ? locks.acquire(
                      staff, seen.studentAccountId(), Set.of(seen.roomId()), reserved.reservation())
                  : locks.acquire(staff, seen.studentAccountId(), room.buildingId());
          CancellationRequest decided =
              requests
                  .lockById(requestId)
                  .orElseThrow(DomainException::notFound)
                  .decide(approved, staff, valid, locked.now());
          RoomAssignment assignment = lock(assignmentId);
          UUID eventId = UUID.randomUUID();
          if (approved) {
            assignment = assignment.cancel(locked.now(), CancellationKind.STUDENT_REQUEST);
          }
          requests.update(decided);
          if (approved) {
            eventId = store(staff, locked, assignment, valid).id();
          }
          audit.record(AccommodationAudit.decided(staff, decided, assignment));
          StaffRequestResult result = requestViews.stored(requestId);
          outcomes.create(AssignmentOutcome.decided(eventId, decided, assignment));
          return result;
        });
  }

  private ResidencyEvent store(UUID staff, Locked locked, RoomAssignment cancelled, String reason) {
    assignments.update(cancelled, staff, locked.now());
    ResidencyEvent event =
        ResidencyEvent.cancelled(
            UUID.randomUUID(),
            cancelled.id(),
            cancelled.cancelledAt(),
            locked.now(),
            staff,
            reason);
    events.create(event);
    return event;
  }

  private RoomAssignment lock(UUID assignmentId) {
    return assignments.lockById(assignmentId).orElseThrow(DomainException::notFound);
  }

  private <T> T audited(
      UUID staff,
      String event,
      String targetType,
      UUID targetId,
      Map<String, Object> attempt,
      Supplier<T> command) {
    return audited.run(
        command,
        failure ->
            AccommodationError.isAny(failure)
                ? Optional.of(
                    AccommodationAudit.refused(
                        staff,
                        event,
                        targetType,
                        targetId,
                        attempt,
                        ((DomainException) failure).code(),
                        locks.now()))
                : Optional.empty());
  }
}
