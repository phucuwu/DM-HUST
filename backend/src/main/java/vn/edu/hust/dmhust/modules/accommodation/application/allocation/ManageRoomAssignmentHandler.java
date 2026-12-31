package vn.edu.hust.dmhust.modules.accommodation.application.allocation;

import static vn.edu.hust.dmhust.modules.accommodation.application.allocation.ApplicationAllocations.held;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.accommodation.application.AccommodationAudit;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.AccommodationActor;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StaffAssignmentResult;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StudentLabel;
import vn.edu.hust.dmhust.modules.accommodation.domain.AccommodationError;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationSkip;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentOutcome;
import vn.edu.hust.dmhust.modules.accommodation.domain.OutcomeType;
import vn.edu.hust.dmhust.modules.accommodation.domain.ReservationInterval;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;
import vn.edu.hust.dmhust.modules.accommodation.domain.SkipReason;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.AssignmentOutcomeWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.ResidencyEventWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.RoomAssignmentWriteRepository;
import vn.edu.hust.dmhust.modules.application.contract.AllocationClaim.ClaimedApplication;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue.RankedCandidate;
import vn.edu.hust.dmhust.modules.housing.contract.AccommodationScope;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock.RoomFacts;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.modules.student.contract.StudentLabels;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.persistence.lock.TransactionKeyLock;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Allocates a room to a queued applicant (US-S2-F14-001, T-2 of http-api.md). One transaction takes
 * its locks in the global order (constitution §V): the student's eligibility rows, the actor's
 * building scope, 2.04's application claim, the room's building, types and row, the per-student key
 * and last the outcome counter. Every check runs as a fresh query after the locks, and the clock is
 * read after them, so a lock wait cannot carry an allocation past the cutoff.
 *
 * <p>A refusal rolls everything back, 2.04's claim included, and leaves only its REJECTED audit
 * row. Validation errors and NOT_FOUND leave none, so no record outside the caller's scope enters
 * the trail.
 */
@Service
public class ManageRoomAssignmentHandler {

  /** The per-student key shared with 2.04 (contract C-14). */
  private static final String STUDENT_KEY = "student-residency";

  private static final Comparator<RankedCandidate> SCORE_AND_TIME =
      Comparator.comparingInt(RankedCandidate::score)
          .reversed()
          .thenComparing(RankedCandidate::applicationTime);

  /** 2.04's queue order (contract r2 §2): the claimed application has left the queue itself. */
  private static final Comparator<RankedCandidate> QUEUE_ORDER =
      SCORE_AND_TIME.thenComparing(RankedCandidate::reference);

  private final AccommodationActor actor;
  private final RoomDirectoryQuery directory;
  private final AccommodationScope scopes;
  private final StudentEligibility eligibility;
  private final ApplicationAllocations applications;
  private final RoomCapacityLock rooms;
  private final TransactionKeyLock keyLock;
  private final CandidateEvaluator evaluator;
  private final StudentLabels labels;
  private final RoomAssignmentWriteRepository assignments;
  private final ResidencyEventWriteRepository events;
  private final AssignmentOutcomeWriteRepository outcomes;
  private final AuditRecorder audit;
  private final AuditedOperations audited;
  private final BusinessCalendar calendar;
  private final Clock clock;

  public ManageRoomAssignmentHandler(
      AccommodationActor actor,
      RoomDirectoryQuery directory,
      AccommodationScope scopes,
      StudentEligibility eligibility,
      ApplicationAllocations applications,
      RoomCapacityLock rooms,
      TransactionKeyLock keyLock,
      CandidateEvaluator evaluator,
      StudentLabels labels,
      RoomAssignmentWriteRepository assignments,
      ResidencyEventWriteRepository events,
      AssignmentOutcomeWriteRepository outcomes,
      AuditRecorder audit,
      AuditedOperations audited,
      BusinessCalendar calendar,
      Clock clock) {
    this.actor = actor;
    this.directory = directory;
    this.scopes = scopes;
    this.eligibility = eligibility;
    this.applications = applications;
    this.rooms = rooms;
    this.keyLock = keyLock;
    this.evaluator = evaluator;
    this.labels = labels;
    this.assignments = assignments;
    this.events = events;
    this.outcomes = outcomes;
    this.audit = audit;
    this.audited = audited;
    this.calendar = calendar;
    this.clock = clock;
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-01 AC-S2-F14-001-02 AC-S2-F14-001-04 AC-S2-F14-001-05
  // TRACE: US-S2-F14-001 AC-S2-F14-001-06 AC-S2-F14-001-07 AC-S2-F14-001-08 AC-S2-F14-001-09
  // TRACE: US-S2-F14-001 AC-S2-F14-001-10 AC-S2-F14-001-11 AC-S2-F14-001-12 BR-RM-01 BR-RM-40
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F14-009 AC-S2-F14-009-04
  public StaffAssignmentResult allocate(UUID roomId, UUID applicationId, long applicationRevision) {
    UUID staff = actor.require(Operation.ROOM_ALLOCATE);
    RoomLabel room = directory.labels(Set.of(roomId)).get(roomId);
    if (room == null || !scopes.of(staff).includes(room.buildingId())) {
      throw DomainException.notFound();
    }
    return audited.run(
        () -> allocateLocked(staff, room, applicationId, applicationRevision),
        failure ->
            AccommodationError.isAny(failure)
                ? Optional.of(
                    AccommodationAudit.allocationRefused(
                        staff, roomId, applicationId, ((DomainException) failure).code(), now()))
                : Optional.empty());
  }

  private StaffAssignmentResult allocateLocked(
      UUID staff, RoomLabel room, UUID applicationId, long applicationRevision) {
    UUID roomId = room.roomId();
    Instant started = now();
    // Unlocked: names the student whose rows are locked first. The claim proves the rest.
    Optional<RankedCandidate> listed =
        held(() ->
            applications.queue(started).stream()
                .filter(c -> c.applicationId().equals(applicationId))
                .findFirst());
    listed.ifPresent(c -> held(() -> eligibility.readLocked(c.studentAccountId())));
    if (!scopes.lockedOf(staff).includes(room.buildingId())) {
      throw DomainException.notFound();
    }
    ClaimedApplication claimed = applications.claim(applicationId, applicationRevision);
    RankedCandidate candidate =
        listed.orElseThrow(
            // It entered the queue after the read above, so its student is not locked.
            () -> new CannotAcquireLockException("The application joined the queue meanwhile"));

    ReservationInterval stay = evaluator.stay(claimed.stayStart(), claimed.stayEnd());
    RoomFacts facts = lockRoom(roomId, stay, started);
    keyLock.lock(STUDENT_KEY, claimed.studentAccountId());

    Instant now = now();
    if (!now.isBefore(candidate.allocationClosesAt())) {
      throw AccommodationError.ALLOCATION_CLOSED.exception();
    }
    if (!CandidateEvaluator.allocatable(facts, now)) {
      throw AccommodationError.ROOM_NOT_ALLOCATABLE.exception();
    }
    List<AllocationSkip> skips = check(roomId, candidate, now);

    RoomAssignment assignment =
        RoomAssignment.allocate(
            UUID.randomUUID(),
            roomId,
            claimed.studentAccountId(),
            applicationId,
            claimed.stayStart(),
            claimed.stayEnd(),
            calendar.zone());
    long version = assignments.create(assignment, staff, now);
    assignments.recordSkips(assignment.id(), skips);
    ResidencyEvent event = ResidencyEvent.allocated(UUID.randomUUID(), assignment.id(), now, staff);
    events.create(event);
    audit.record(AccommodationAudit.allocated(staff, assignment, skips, now));
    StudentLabel student =
        StudentLabel.of(
            labels.of(List.of(claimed.studentAccountId())).get(claimed.studentAccountId()));
    outcomes.create(AssignmentOutcome.of(OutcomeType.ALLOCATED, event, assignment));
    return new StaffAssignmentResult(assignment, version, now, room, student, skips);
  }

  /** Locks the room and its types over the stay and today, whose type decides allocatability. */
  private RoomFacts lockRoom(UUID roomId, ReservationInterval stay, Instant started) {
    Instant tomorrow = started.plus(1, ChronoUnit.DAYS);
    Instant from = started.isBefore(stay.from()) ? started : stay.from();
    Instant until = tomorrow.isAfter(stay.until()) ? tomorrow : stay.until();
    RoomFacts facts = held(() -> rooms.lock(Set.of(roomId), from, until)).rooms().get(roomId);
    if (facts == null) {
      throw DomainException.notFound();
    }
    return facts;
  }

  /**
   * The candidates ranked above {@code candidate}, each with the reason it does not qualify. A
   * qualifying one, or a reason that disqualifies {@code candidate} itself, refuses the allocation.
   */
  private List<AllocationSkip> check(UUID roomId, RankedCandidate candidate, Instant now) {
    List<RankedCandidate> evaluated =
        new ArrayList<>(
            held(() ->
                applications.queue(now).stream()
                    .takeWhile(c -> SCORE_AND_TIME.compare(c, candidate) <= 0)
                    .filter(c -> !c.applicationId().equals(candidate.applicationId()))
                    .filter(c -> QUEUE_ORDER.compare(c, candidate) < 0)
                    .toList()));
    int higher = evaluated.size();
    evaluated.add(candidate);
    List<Optional<SkipReason>> reasons = evaluator.evaluate(roomId, evaluated, now);
    Optional<SkipReason> own = reasons.get(higher);
    if (own.isPresent()
        && (own.get() == SkipReason.NOT_STUDYING || own.get() == SkipReason.ACCOUNT_INACTIVE)) {
      throw refusal(own.get()).exception();
    }
    List<AllocationSkip> skips = new ArrayList<>(higher);
    for (int i = 0; i < higher; i++) {
      RankedCandidate above = evaluated.get(i);
      SkipReason reason =
          reasons.get(i).orElseThrow(AccommodationError.CANDIDATE_OUT_OF_ORDER::exception);
      skips.add(new AllocationSkip(above.applicationId(), above.position(), reason));
    }
    if (own.isPresent()) {
      throw refusal(own.get()).exception();
    }
    return skips;
  }

  private static AccommodationError refusal(SkipReason reason) {
    return switch (reason) {
      case NOT_STUDYING -> AccommodationError.STUDENT_NOT_STUDYING;
      case ACCOUNT_INACTIVE -> AccommodationError.STUDENT_ACCOUNT_INACTIVE;
      case OVERLAPPING_ASSIGNMENT -> AccommodationError.STUDENT_ASSIGNMENT_OVERLAP;
      case NO_CAPACITY_FOR_STAY -> AccommodationError.ROOM_CAPACITY_EXCEEDED;
    };
  }

  /** The recording instant at the database's precision (http-api.md §2, "Time"). */
  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }
}
