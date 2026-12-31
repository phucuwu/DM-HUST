package vn.edu.hust.dmhust.modules.accommodation.application.residency;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.accommodation.application.AccommodationAudit;
import vn.edu.hust.dmhust.modules.accommodation.application.allocation.CandidateEvaluator;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.AccommodationActor;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StaffScope;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.CancellationRequestReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffAssignmentRow;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.ResidencyLocks.Locked;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StaffAssignmentViews;
import vn.edu.hust.dmhust.modules.accommodation.domain.AccommodationError;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentOutcome;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequest;
import vn.edu.hust.dmhust.modules.accommodation.domain.Clearance;
import vn.edu.hust.dmhust.modules.accommodation.domain.EndReason;
import vn.edu.hust.dmhust.modules.accommodation.domain.OutcomeType;
import vn.edu.hust.dmhust.modules.accommodation.domain.ReservationInterval;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent.Type;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyStay;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.AssignmentOutcomeWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.ClearanceWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.ResidencyEventWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.ResidencyStayWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.RoomAssignmentWriteRepository;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock.RoomFacts;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Records what a resident does: arrive, go on to their next stay, move and leave (US-S2-F14-002,
 * 003 and 006; T-5 to T-7 of http-api.md). Each command runs in one transaction under {@link
 * ResidencyLocks}, checks everything again after its locks, and writes the rows, their residency
 * events, one audit entry and, last, one outcome. A business refusal rolls all of it back and
 * leaves only its REJECTED audit entry; NOT_FOUND leaves none.
 */
@Service
public class ManageResidencyHandler {

  private final AccommodationActor actor;
  private final StaffScope scope;
  private final StaffAssignmentReadRepository reads;
  private final CancellationRequestReadRepository requests;
  private final ResidencyLocks locks;
  private final PresenceRules presence;
  private final RoomAssignmentWriteRepository assignments;
  private final ResidencyStayWriteRepository stays;
  private final ResidencyEventWriteRepository events;
  private final ClearanceWriteRepository clearances;
  private final AssignmentOutcomeWriteRepository outcomes;
  private final StaffAssignmentViews views;
  private final AuditRecorder audit;
  private final AuditedOperations audited;
  private final BusinessCalendar calendar;

  public ManageResidencyHandler(
      AccommodationActor actor,
      StaffScope scope,
      StaffAssignmentReadRepository reads,
      CancellationRequestReadRepository requests,
      ResidencyLocks locks,
      PresenceRules presence,
      RoomAssignmentWriteRepository assignments,
      ResidencyStayWriteRepository stays,
      ResidencyEventWriteRepository events,
      ClearanceWriteRepository clearances,
      AssignmentOutcomeWriteRepository outcomes,
      StaffAssignmentViews views,
      AuditRecorder audit,
      AuditedOperations audited,
      BusinessCalendar calendar) {
    this.actor = actor;
    this.scope = scope;
    this.reads = reads;
    this.requests = requests;
    this.locks = locks;
    this.presence = presence;
    this.assignments = assignments;
    this.stays = stays;
    this.events = events;
    this.clearances = clearances;
    this.outcomes = outcomes;
    this.views = views;
    this.audit = audit;
    this.audited = audited;
    this.calendar = calendar;
  }

  /**
   * Records the arrival at {@code effectiveAt}, or now when null. For a student who is still
   * CHECKED_IN elsewhere it is a continuation: it ends that assignment at the same instant and
   * keeps its stay. A repeat of the recorded arrival changes nothing.
   */
  // TRACE: US-S2-F14-002 AC-S2-F14-002-01 AC-S2-F14-002-02 AC-S2-F14-002-03 AC-S2-F14-002-04
  // TRACE: US-S2-F14-002 AC-S2-F14-002-05 AC-S2-F14-002-06 AC-S2-F14-002-07 AC-S2-F14-002-08
  // TRACE: US-S2-F14-007 AC-S2-F14-007-03
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F14-009 AC-S2-F14-009-04
  public CheckInResult checkIn(UUID assignmentId, Instant effectiveAt) {
    UUID staff = actor.require(Operation.CHECK_IN_RECORD);
    RoomAssignment seen = inScope(staff, assignmentId);
    Optional<RoomAssignment> current = current(seen);
    return audited(
        staff,
        AccommodationAudit.CHECK_IN_RECORDED,
        assignmentId,
        attempt(effectiveAt),
        () -> {
          Set<UUID> rooms = new HashSet<>(Set.of(seen.roomId()));
          current.ifPresent(c -> rooms.add(c.roomId()));
          Locked locked = locks.acquire(staff, seen.studentAccountId(), rooms, seen.reservation());
          RoomAssignment next = lock(assignmentId);
          if (next.status() == AssignmentStatus.CHECKED_IN) {
            return repeated(next, effectiveAt);
          }
          if (!current(next).map(RoomAssignment::id).equals(current.map(RoomAssignment::id))) {
            // Arrived, moved or left since the unlocked read, so its room may not be locked.
            throw new CannotAcquireLockException("The student's current room changed meanwhile");
          }
          return arrive(staff, locked, next, current.map(c -> lock(c.id())), effectiveAt);
        });
  }

  private CheckInResult repeated(RoomAssignment assignment, Instant stated) {
    // A repeat that states no time claims no other arrival, so it is the same check-in.
    if (stated != null && !stated.truncatedTo(ChronoUnit.MICROS).equals(assignment.checkedInAt())) {
      throw AccommodationError.CHECK_IN_TIME_CONFLICT.exception();
    }
    return new CheckInResult(views.stored(assignment.id()), true);
  }

  private CheckInResult arrive(
      UUID staff,
      Locked locked,
      RoomAssignment next,
      Optional<RoomAssignment> previous,
      Instant stated) {
    UUID student = next.studentAccountId();
    if (next.status() != AssignmentStatus.ALLOCATED) {
      throw AccommodationError.ASSIGNMENT_STATE_CONFLICT.exception();
    }
    Instant at = locked.effective(stated);
    if (requests.hasPending(next.id())) {
      throw AccommodationError.CHECK_IN_PENDING_CANCELLATION.exception();
    }
    // The type may have become Inactive since the allocation; only the room's status counts.
    if (!"AVAILABLE".equals(locked.rooms().get(next.roomId()).status())) {
      throw AccommodationError.ROOM_UNAVAILABLE_FOR_ARRIVAL.exception();
    }
    UUID stayId = previous.map(RoomAssignment::stayId).orElseGet(UUID::randomUUID);
    RoomAssignment arrived =
        next.checkIn(at, stayId, previous.map(RoomAssignment::id).orElse(null));
    Optional<RoomAssignment> ended = previous.map(p -> p.leave(at, EndReason.CONTINUATION));
    Set<UUID> own = new HashSet<>(Set.of(next.id()));
    previous.ifPresent(p -> own.add(p.id()));
    presence.requireNoOtherResidence(student, new ReservationInterval(at, null), own);
    // The bed is reserved already, so only someone who stayed past their end can be in the way.
    ReservationInterval presenceFromNowOn =
        new ReservationInterval(at, arrived.reservation().until());
    if (!presence.fits(next.roomId(), student, presenceFromNowOn, locked.now())) {
      throw AccommodationError.OVERSTAY_CONFLICT.exception();
    }

    locks.guardBilling(student);
    return ended.isPresent()
        ? continueStay(staff, locked.now(), ended.get(), arrived)
        : openStay(staff, locked.now(), arrived);
  }

  private CheckInResult openStay(UUID staff, Instant now, RoomAssignment arrived) {
    Instant at = arrived.checkedInAt();
    ResidencyStay stay =
        ResidencyStay.open(arrived.stayId(), arrived.studentAccountId(), at).advance(1);
    stays.create(stay, staff, now);
    assignments.update(arrived, staff, now);
    ResidencyEvent event =
        ResidencyEvent.ofStay(
            UUID.randomUUID(), arrived.id(), stay, Type.CHECKED_IN, at, now, staff, null, null);
    events.create(event);
    audit.record(
        AccommodationAudit.assignmentChanged(
            staff,
            AccommodationAudit.CHECK_IN_RECORDED,
            arrived.id(),
            Map.of("status", AssignmentStatus.ALLOCATED.name()),
            AccommodationAudit.values(arrived),
            null,
            at));
    CheckInResult result = new CheckInResult(views.stored(arrived.id()), false);
    outcomes.create(AssignmentOutcome.of(OutcomeType.CHECKED_IN, event, arrived));
    return result;
  }

  private CheckInResult continueStay(
      UUID staff, Instant now, RoomAssignment ended, RoomAssignment arrived) {
    ResidencyEvent in =
        move(staff, now, ended, arrived, Type.CONTINUED_OUT, Type.CONTINUED_IN, null, false);
    audit.record(
        AccommodationAudit.moved(
            staff, AccommodationAudit.STAY_CONTINUED, in.id(), ended, arrived, null));
    CheckInResult result = new CheckInResult(views.stored(arrived.id()), false);
    outcomes.create(AssignmentOutcome.of(OutcomeType.CONTINUED, in, arrived));
    return result;
  }

  /**
   * Moves a resident to {@code targetRoomId} at {@code effectiveAt}, or now when null: both sides
   * at one instant and in one transaction, or neither.
   */
  // TRACE: US-S2-F14-003 AC-S2-F14-003-01 AC-S2-F14-003-02 AC-S2-F14-003-03 AC-S2-F14-003-04
  // TRACE: US-S2-F14-003 AC-S2-F14-003-05 BR-AUTH-04 BR-RM-01 BR-RM-52 BR-RT-11 BR-RT-22
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F14-009 AC-S2-F14-009-04
  public TransferResult transfer(
      UUID assignmentId,
      UUID targetRoomId,
      Instant effectiveAt,
      String reason,
      LocalDate revisedExpectedEndDate) {
    UUID staff = actor.require(Operation.ROOM_TRANSFER);
    String valid = CancellationRequest.validReason(reason);
    RoomAssignment seen = inScope(staff, assignmentId);
    scope.room(staff, targetRoomId);
    Map<String, Object> attempt = attempt(effectiveAt);
    attempt.put("targetRoomId", targetRoomId.toString());
    attempt.put("reason", valid);
    return audited(
        staff,
        AccommodationAudit.ROOM_TRANSFERRED,
        assignmentId,
        attempt,
        () -> {
          Set<UUID> rooms = new HashSet<>(Set.of(seen.roomId()));
          rooms.add(targetRoomId);
          Locked locked = locks.acquire(staff, seen.studentAccountId(), rooms, seen.reservation());
          RoomAssignment source = lock(assignmentId);
          Instant at = locked.effective(effectiveAt);
          RoomAssignment ended = source.leave(at, EndReason.TRANSFER);
          RoomAssignment created =
              source.moveTo(
                  UUID.randomUUID(), targetRoomId, at, revisedExpectedEndDate, calendar.zone());
          checkTarget(locked, source, created);

          locks.guardBilling(source.studentAccountId());
          ResidencyEvent in =
              move(
                  staff,
                  locked.now(),
                  ended,
                  created,
                  Type.TRANSFERRED_OUT,
                  Type.TRANSFERRED_IN,
                  valid,
                  true);
          audit.record(
              AccommodationAudit.moved(
                  staff, AccommodationAudit.ROOM_TRANSFERRED, in.id(), ended, created, valid));
          TransferResult result =
              new TransferResult(views.stored(ended.id()), views.stored(created.id()));
          outcomes.create(AssignmentOutcome.of(OutcomeType.TRANSFERRED, in, created));
          return result;
        });
  }

  private void checkTarget(Locked locked, RoomAssignment source, RoomAssignment created) {
    if (created.roomId().equals(source.roomId())) {
      throw AccommodationError.TRANSFER_TARGET_INVALID.exception();
    }
    RoomFacts target = locked.rooms().get(created.roomId());
    if (!CandidateEvaluator.allocatable(target, locked.now())) {
      throw AccommodationError.ROOM_NOT_ALLOCATABLE.exception();
    }
    UUID student = source.studentAccountId();
    presence.requireNoOtherReservation(student, created.reservation(), Set.of(source.id()));
    presence.requireNoOtherResidence(
        student, new ReservationInterval(created.checkedInAt(), null), Set.of(source.id()));
    if (!presence.fits(created.roomId(), student, created.reservation(), locked.now())) {
      throw AccommodationError.ROOM_CAPACITY_EXCEEDED.exception();
    }
  }

  /**
   * Stores both sides of a move and its two linked events, the ended side first so that the
   * student's reservations never overlap. Answers the arriving side's event, which names the move.
   */
  private ResidencyEvent move(
      UUID staff,
      Instant now,
      RoomAssignment ended,
      RoomAssignment arrived,
      Type out,
      Type in,
      String reason,
      boolean create) {
    ResidencyStay left = stays.lockById(ended.stayId()).orElseThrow().advance(1);
    ResidencyStay entered = left.advance(1);
    stays.update(entered, staff, now);
    assignments.update(ended, staff, now);
    if (create) {
      assignments.create(arrived, staff, now);
    } else {
      assignments.update(arrived, staff, now);
    }
    UUID outId = UUID.randomUUID();
    UUID inId = UUID.randomUUID();
    Instant at = arrived.checkedInAt();
    events.create(
        ResidencyEvent.ofStay(outId, ended.id(), left, out, at, now, staff, reason, inId));
    ResidencyEvent arrival =
        ResidencyEvent.ofStay(inId, arrived.id(), entered, in, at, now, staff, reason, outId);
    events.create(arrival);
    return arrival;
  }

  /**
   * Records the departure at {@code effectiveAt}, or now when null, whatever the room's status and
   * the student's balance. It ends the stay and opens its clearance PENDING; it changes no finance
   * record.
   */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-01 AC-S2-F14-006-02 AC-S2-F14-006-06 BR-RM-40
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F14-009 AC-S2-F14-009-04
  public CheckoutResult checkOut(UUID assignmentId, Instant effectiveAt, String reason) {
    UUID staff = actor.require(Operation.CHECK_OUT_RECORD);
    String valid = CancellationRequest.optionalReason(reason);
    RoomAssignment seen = inScope(staff, assignmentId);
    Map<String, Object> attempt = attempt(effectiveAt);
    if (valid != null) {
      attempt.put("reason", valid);
    }
    return audited(
        staff,
        AccommodationAudit.CHECK_OUT_RECORDED,
        assignmentId,
        attempt,
        () -> {
          Locked locked =
              locks.acquire(
                  staff, seen.studentAccountId(), Set.of(seen.roomId()), seen.reservation());
          RoomAssignment resident = lock(assignmentId);
          Instant now = locked.now();
          Instant at = locked.effective(effectiveAt);
          RoomAssignment left = resident.leave(at, EndReason.DEPARTURE);
          if (valid == null && resident.endsEarly(at, calendar.zone())) {
            throw AccommodationError.CHECKOUT_REASON_REQUIRED.exception();
          }
          ResidencyStay stay = stays.lockById(resident.stayId()).orElseThrow().advance(1).close(at);

          locks.guardBilling(resident.studentAccountId());
          stays.update(stay, staff, now);
          assignments.update(left, staff, now);
          ResidencyEvent event =
              ResidencyEvent.ofStay(
                  UUID.randomUUID(),
                  left.id(),
                  stay,
                  Type.CHECKED_OUT,
                  at,
                  now,
                  staff,
                  valid,
                  null);
          events.create(event);
          Clearance clearance = Clearance.pending(UUID.randomUUID(), stay.id(), event.id(), now);
          clearances.create(clearance, staff, now);
          Map<String, Object> values = AccommodationAudit.values(left);
          values.put("clearanceId", clearance.id().toString());
          values.put("clearanceStatus", clearance.status().name());
          audit.record(
              AccommodationAudit.assignmentChanged(
                  staff,
                  AccommodationAudit.CHECK_OUT_RECORDED,
                  left.id(),
                  AccommodationAudit.values(resident),
                  values,
                  valid,
                  at));
          CheckoutResult result = new CheckoutResult(views.stored(left.id()), clearance);
          outcomes.create(AssignmentOutcome.of(OutcomeType.CHECKED_OUT, event, left));
          return result;
        });
  }

  private RoomAssignment inScope(UUID staff, UUID assignmentId) {
    RoomAssignment assignment =
        reads
            .find(assignmentId)
            .map(StaffAssignmentRow::assignment)
            .orElseThrow(DomainException::notFound);
    scope.room(staff, assignment.roomId());
    return assignment;
  }

  /** The assignment a check-in of {@code next} would continue; none unless it is ALLOCATED. */
  private Optional<RoomAssignment> current(RoomAssignment next) {
    return next.status() == AssignmentStatus.ALLOCATED
        ? reads.currentOf(next.studentAccountId()).map(StaffAssignmentRow::assignment)
        : Optional.empty();
  }

  private RoomAssignment lock(UUID assignmentId) {
    return assignments.lockById(assignmentId).orElseThrow(DomainException::notFound);
  }

  private <T> T audited(
      UUID staff,
      String event,
      UUID assignmentId,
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
                        AccommodationAudit.TARGET_ASSIGNMENT,
                        assignmentId,
                        attempt,
                        ((DomainException) failure).code(),
                        locks.now()))
                : Optional.empty());
  }

  private static Map<String, Object> attempt(Instant effectiveAt) {
    Map<String, Object> attempt = new LinkedHashMap<>();
    if (effectiveAt != null) {
      attempt.put("effectiveAt", effectiveAt.toString());
    }
    return attempt;
  }
}
