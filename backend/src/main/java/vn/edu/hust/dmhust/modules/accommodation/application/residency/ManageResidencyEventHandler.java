package vn.edu.hust.dmhust.modules.accommodation.application.residency;

import java.time.Instant;
import java.time.ZoneId;
import java.util.HashSet;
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
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ResidencyEventReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffAssignmentRow;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.ResidencyLocks.Locked;
import vn.edu.hust.dmhust.modules.accommodation.domain.AccommodationError;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentOutcome;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequest;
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
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Corrects the time of a recorded residency event, or reverses the event. The event itself is never
 * changed: a CORRECTED or REVERSED event keeps the values before and after, and the assignments and
 * the stay take the new ones.
 *
 * <p>The two events of a move are one fact. Either id names it, and it is recorded on its arriving
 * side.
 */
@Service
public class ManageResidencyEventHandler {

  private final AccommodationActor actor;
  private final StaffScope scope;
  private final StaffAssignmentReadRepository reads;
  private final ResidencyEventReadRepository history;
  private final ResidencyLocks locks;
  private final PresenceRules presence;
  private final RoomAssignmentWriteRepository assignments;
  private final ResidencyStayWriteRepository stays;
  private final ResidencyEventWriteRepository events;
  private final ClearanceWriteRepository clearances;
  private final AssignmentOutcomeWriteRepository outcomes;
  private final AuditRecorder audit;
  private final AuditedOperations audited;
  private final BusinessCalendar calendar;

  public ManageResidencyEventHandler(
      AccommodationActor actor,
      StaffScope scope,
      StaffAssignmentReadRepository reads,
      ResidencyEventReadRepository history,
      ResidencyLocks locks,
      PresenceRules presence,
      RoomAssignmentWriteRepository assignments,
      ResidencyStayWriteRepository stays,
      ResidencyEventWriteRepository events,
      ClearanceWriteRepository clearances,
      AssignmentOutcomeWriteRepository outcomes,
      AuditRecorder audit,
      AuditedOperations audited,
      BusinessCalendar calendar) {
    this.actor = actor;
    this.scope = scope;
    this.reads = reads;
    this.history = history;
    this.locks = locks;
    this.presence = presence;
    this.assignments = assignments;
    this.stays = stays;
    this.events = events;
    this.clearances = clearances;
    this.outcomes = outcomes;
    this.audit = audit;
    this.audited = audited;
    this.calendar = calendar;
  }

  /**
   * A recorded event and the assignments it is about. {@code ended} is the side a move left, null
   * for every other event.
   */
  private record Fact(ResidencyEvent event, RoomAssignment assignment, RoomAssignment ended) {

    Fact with(RoomAssignment newAssignment, RoomAssignment newEnded) {
      return new Fact(event, newAssignment, newEnded);
    }

    Set<UUID> assignmentIds() {
      Set<UUID> ids = new HashSet<>(Set.of(assignment.id()));
      if (ended != null) {
        ids.add(ended.id());
      }
      return ids;
    }

    Set<UUID> roomIds() {
      Set<UUID> ids = new HashSet<>(Set.of(assignment.roomId()));
      if (ended != null) {
        ids.add(ended.roomId());
      }
      return ids;
    }

    /** When the event is in effect now; an earlier correction may have moved it. */
    Instant effectiveAt() {
      return switch (event.type()) {
        case CHECKED_OUT -> assignment.checkedOutAt();
        case CANCELLED -> assignment.cancelledAt();
        default -> assignment.checkedInAt();
      };
    }

    /** What the history keeps of both sides. */
    Map<String, String> values() {
      Map<String, String> values = new LinkedHashMap<>();
      put(values, "effectiveAt", effectiveAt());
      put(values, "status", assignment.status());
      put(values, "reservedUntil", assignment.reservation().until());
      if (ended != null) {
        put(values, "previousAssignmentId", ended.id());
        put(values, "previousStatus", ended.status());
        put(values, "previousReservedUntil", ended.reservation().until());
      }
      return values;
    }

    private static void put(Map<String, String> values, String key, Object value) {
      if (value != null) {
        values.put(key, value.toString());
      }
    }
  }

  /**
   * Moves the event to {@code correctedAt}. The new time stays between the events around it, and
   * the presence it adds must fit the room and the student's other assignments.
   */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-01 AC-S2-F14-007-02 BR-RM-01
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 AC-S2-F14-009-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F14-009 AC-S2-F14-009-04
  public ResidencyEvent correct(UUID eventId, Instant correctedAt, String reason) {
    UUID staff = actor.require(Operation.RESIDENCY_CORRECT);
    String valid = CancellationRequest.validReason(reason);
    Fact seen = inScope(staff, eventId);
    Map<String, Object> attempt = new LinkedHashMap<>();
    attempt.put("effectiveAt", correctedAt.toString());
    attempt.put("reason", valid);
    return audited(
        staff,
        AccommodationAudit.RESIDENCY_EVENT_CORRECTED,
        eventId,
        attempt,
        () -> {
          Locked locked = acquire(staff, seen, correctedAt);
          Fact before = lock(seen);
          Instant was = before.effectiveAt();
          Instant at = locked.effective(correctedAt);
          Fact after = moved(before, at);
          if (at.equals(was)) {
            throw AccommodationError.CORRECTION_UNCHANGED.exception();
          }
          boolean earlier = at.isBefore(was);
          requireRoomFor(before, after, was, at, locked.now());

          ResidencyStay stay = lockStay(before.event()).advance(1);
          locks.guardBilling(after.assignment().studentAccountId());
          stays.update(
              switch (before.event().type()) {
                case CHECKED_IN -> stay.openedFrom(at);
                case CHECKED_OUT -> stay.close(at);
                default -> stay;
              },
              staff,
              locked.now());
          // The side that gets shorter goes first, so that the two never overlap.
          if (earlier && after.ended() != null) {
            assignments.update(after.ended(), staff, locked.now());
          }
          assignments.update(after.assignment(), staff, locked.now());
          if (!earlier && after.ended() != null) {
            assignments.update(after.ended(), staff, locked.now());
          }
          return record(staff, locked.now(), Type.CORRECTED, before, after, stay, at, valid);
        });
  }

  private Fact moved(Fact fact, Instant at) {
    ZoneId zone = calendar.zone();
    RoomAssignment assignment = fact.assignment();
    return switch (fact.event().type()) {
      case CHECKED_IN -> fact.with(assignment.arrivedAt(at, zone), null);
      case CHECKED_OUT -> fact.with(assignment.departedAt(at, zone), null);
      case CONTINUED_IN ->
          fact.with(assignment.arrivedAt(at, zone), fact.ended().departedAt(at, zone));
      case TRANSFERRED_IN ->
          fact.with(assignment.movedInAt(at, zone), fact.ended().departedAt(at, zone));
      default -> throw AccommodationError.RESIDENCY_EVENT_NOT_CORRECTABLE.exception();
    };
  }

  /** Checks the presence that a correction from {@code was} to {@code at} adds, and only that. */
  private void requireRoomFor(Fact before, Fact after, Instant was, Instant at, Instant now) {
    boolean departure = before.event().type() == Type.CHECKED_OUT;
    // An earlier arrival, or a later departure, adds presence; a move adds it on one of its sides.
    RoomAssignment longer;
    if (at.isBefore(was)) {
      longer = departure ? null : after.assignment();
    } else {
      longer = departure ? after.assignment() : after.ended();
    }
    if (longer == null) {
      return;
    }
    UUID student = longer.studentAccountId();
    ReservationInterval added =
        at.isBefore(was) ? new ReservationInterval(at, was) : new ReservationInterval(was, at);
    presence.requireNoOtherReservation(student, longer.reservation(), after.assignmentIds());
    presence.requireNoOtherResidence(student, added, after.assignmentIds());
    if (!presence.fits(longer.roomId(), student, added, now)) {
      throw AccommodationError.ROOM_CAPACITY_EXCEEDED.exception();
    }
  }

  /**
   * Reverses an arrival, move, departure or cancellation that never happened: its assignments
   * return to the state before it. Refused while a later event of the stay stands (DR-38).
   */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-02 AC-S2-F14-007-04 AC-S2-F14-007-05 AC-S2-F14-007-06
  // TRACE: US-S2-F14-007 AC-S2-F14-007-07
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 AC-S2-F14-009-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F14-009 AC-S2-F14-009-04
  public ResidencyEvent reverse(UUID eventId, String reason) {
    UUID staff = actor.require(Operation.RESIDENCY_CORRECT);
    String valid = CancellationRequest.validReason(reason);
    Fact seen = inScope(staff, eventId);
    return audited(
        staff,
        AccommodationAudit.RESIDENCY_EVENT_REVERSED,
        eventId,
        new LinkedHashMap<>(Map.of("reason", valid)),
        () -> {
          Locked locked = acquire(staff, seen, locks.now());
          Fact before = lock(seen);
          if (history.hasLaterEvent(before.event())) {
            throw AccommodationError.REVERSAL_BLOCKED_BY_LATER_EVENT.exception();
          }
          Instant at = before.effectiveAt();
          Fact after = undone(before);
          requireRoomForRestored(before.event().type(), after, at, locked.now());

          UUID student = after.assignment().studentAccountId();
          ResidencyStay stay = null;
          if (before.event().type() != Type.CANCELLED) {
            stay = lockStay(before.event()).advance(1);
          }
          if (before.event().type() == Type.CHECKED_OUT) {
            clearances
                .lockCurrentOf(stay.id())
                .ifPresent(
                    c -> clearances.update(c.voided(locked.now(), valid), staff, locked.now()));
          }
          locks.guardBilling(student);
          if (stay != null) {
            stays.update(
                switch (before.event().type()) {
                  // Nobody arrived, so the stay is over where it began.
                  case CHECKED_IN -> stay.close(stay.openedAt());
                  case CHECKED_OUT -> stay.reopen();
                  default -> stay;
                },
                staff,
                locked.now());
          }
          assignments.update(after.assignment(), staff, locked.now());
          if (after.ended() != null) {
            assignments.update(after.ended(), staff, locked.now());
          }
          return record(staff, locked.now(), Type.REVERSED, before, after, stay, at, valid);
        });
  }

  private Fact undone(Fact fact) {
    ZoneId zone = calendar.zone();
    RoomAssignment assignment = fact.assignment();
    return switch (fact.event().type()) {
      case CHECKED_IN -> fact.with(assignment.undoArrival(), null);
      case CHECKED_OUT -> fact.with(assignment.undoDeparture(zone), null);
      case CANCELLED -> fact.with(assignment.undoCancellation(zone), null);
      case CONTINUED_IN -> fact.with(assignment.undoArrival(), fact.ended().undoDeparture(zone));
      case TRANSFERRED_IN -> fact.with(assignment.undoMove(), fact.ended().undoDeparture(zone));
      default -> throw AccommodationError.RESIDENCY_EVENT_NOT_CORRECTABLE.exception();
    };
  }

  /** Checks the reservation or presence that a reversal of the event at {@code at} restores. */
  private void requireRoomForRestored(Type type, Fact after, Instant at, Instant now) {
    if (type == Type.CHECKED_IN) {
      return; // The bed stays reserved for the same student; nothing is added.
    }
    RoomAssignment restored = after.ended() == null ? after.assignment() : after.ended();
    UUID student = restored.studentAccountId();
    ReservationInterval reservation = restored.reservation();
    presence.requireNoOtherReservation(student, reservation, after.assignmentIds());
    ReservationInterval added = reservation;
    if (type != Type.CANCELLED) {
      presence.requireNoOtherResidence(
          student, new ReservationInterval(at, null), after.assignmentIds());
      // A resident past the planned end is there until they leave, whenever that is.
      boolean overstaying = reservation.until() != null && !reservation.until().isAfter(now);
      added = new ReservationInterval(at, overstaying ? null : reservation.until());
    }
    if (!presence.fits(restored.roomId(), student, added, now)) {
      throw AccommodationError.ROOM_CAPACITY_EXCEEDED.exception();
    }
  }

  /** Appends the event, its audit entry and, last, its one outcome. */
  private ResidencyEvent record(
      UUID staff,
      Instant now,
      Type type,
      Fact before,
      Fact after,
      ResidencyStay stay,
      Instant at,
      String reason) {
    Map<String, String> newValues = after.values();
    ResidencyEvent event =
        ResidencyEvent.about(
            UUID.randomUUID(),
            before.event(),
            stay,
            type,
            at,
            now,
            staff,
            reason,
            before.values(),
            newValues);
    events.create(event);
    boolean correction = type == Type.CORRECTED;
    audit.record(
        AccommodationAudit.eventAmended(
            staff,
            correction
                ? AccommodationAudit.RESIDENCY_EVENT_CORRECTED
                : AccommodationAudit.RESIDENCY_EVENT_REVERSED,
            event));
    outcomes.create(
        AssignmentOutcome.amending(
            correction ? OutcomeType.CORRECTED : OutcomeType.REVERSED, event, after.assignment()));
    return event;
  }

  /** The locks of every affected room, over the whole time the change can reach. */
  private Locked acquire(UUID staff, Fact fact, Instant stated) {
    Instant from = fact.assignment().reservation().from();
    Instant until = fact.assignment().planned(calendar.zone()).until();
    if (fact.ended() != null) {
      from = earlier(from, fact.ended().reservation().from());
      Instant ended = fact.ended().planned(calendar.zone()).until();
      until = until == null || ended == null ? null : later(until, ended);
    }
    ReservationInterval reach =
        new ReservationInterval(earlier(from, stated), until == null ? null : later(until, stated));
    return locks.acquire(staff, fact.assignment().studentAccountId(), fact.roomIds(), reach);
  }

  private static Instant earlier(Instant a, Instant b) {
    return a.isBefore(b) ? a : b;
  }

  private static Instant later(Instant a, Instant b) {
    return a.isAfter(b) ? a : b;
  }

  /** The fact an event id names, when every room it is about is in the actor's scope. */
  private Fact inScope(UUID staff, UUID eventId) {
    ResidencyEvent event = history.find(eventId).orElseThrow(DomainException::notFound);
    if (event.type() == Type.TRANSFERRED_OUT || event.type() == Type.CONTINUED_OUT) {
      event = history.find(event.linkedEventId()).orElseThrow(DomainException::notFound);
    }
    RoomAssignment ended = null;
    if (event.linkedEventId() != null) {
      ended =
          assignment(
              history
                  .find(event.linkedEventId())
                  .orElseThrow(DomainException::notFound)
                  .assignmentId());
    }
    Fact fact = new Fact(event, assignment(event.assignmentId()), ended);
    // An amendment of a move is about both rooms, although it is recorded on one side.
    history
        .roomsOf(Set.of(event.id()))
        .getOrDefault(event.id(), fact.roomIds())
        .forEach(room -> scope.room(staff, room));
    return fact;
  }

  private RoomAssignment assignment(UUID id) {
    return reads
        .find(id)
        .map(StaffAssignmentRow::assignment)
        .orElseThrow(DomainException::notFound);
  }

  /** The current state of the fact's rows, locked; refused for an event that cannot be amended. */
  private Fact lock(Fact seen) {
    boolean amendable =
        switch (seen.event().type()) {
          case ALLOCATED, CORRECTED, REVERSED -> false;
          default -> !history.isReversed(seen.event().id());
        };
    if (!amendable) {
      throw AccommodationError.RESIDENCY_EVENT_NOT_CORRECTABLE.exception();
    }
    return seen.with(
        lockAssignment(seen.assignment().id()),
        seen.ended() == null ? null : lockAssignment(seen.ended().id()));
  }

  private RoomAssignment lockAssignment(UUID id) {
    return assignments.lockById(id).orElseThrow(DomainException::notFound);
  }

  private ResidencyStay lockStay(ResidencyEvent event) {
    return stays.lockById(event.stayId()).orElseThrow();
  }

  private ResidencyEvent audited(
      UUID staff,
      String event,
      UUID eventId,
      Map<String, Object> attempt,
      Supplier<ResidencyEvent> command) {
    return audited.run(
        command,
        failure ->
            AccommodationError.isAny(failure)
                ? Optional.of(
                    AccommodationAudit.refused(
                        staff,
                        event,
                        AccommodationAudit.TARGET_EVENT,
                        eventId,
                        attempt,
                        ((DomainException) failure).code(),
                        locks.now()))
                : Optional.empty());
  }
}
