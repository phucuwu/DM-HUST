package vn.edu.hust.dmhust.modules.accommodation.application.allocation;

import static vn.edu.hust.dmhust.modules.accommodation.application.allocation.ApplicationAllocations.held;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.RoomAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationRules;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationRules.CapacityPeriod;
import vn.edu.hust.dmhust.modules.accommodation.domain.ReservationInterval;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomReservation;
import vn.edu.hust.dmhust.modules.accommodation.domain.SkipReason;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue.RankedCandidate;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock.RoomFacts;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Enrollment;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Evaluates queue candidates for one room with fresh reads and no lock of its own. The candidate
 * list uses it on a snapshot; the allocation uses it after its locks are held.
 */
@Component
public class CandidateEvaluator {

  /** The most ids one eligibility read accepts. */
  private static final int BATCH = 1000;

  /** How many candidates the search for the first qualifying one reads at first. */
  private static final int FIRST_BATCH = 50;

  private final StudentEligibility eligibility;
  private final RoomCapacityLock rooms;
  private final RoomAssignmentReadRepository assignments;
  private final BusinessCalendar calendar;

  public CandidateEvaluator(
      StudentEligibility eligibility,
      RoomCapacityLock rooms,
      RoomAssignmentReadRepository assignments,
      BusinessCalendar calendar) {
    this.eligibility = eligibility;
    this.rooms = rooms;
    this.assignments = assignments;
    this.calendar = calendar;
  }

  /**
   * Whether the room takes new allocations at {@code now}: Available, with an Active type in effect
   * now. A later type never counts before it takes effect.
   */
  // TRACE: US-S2-F14-001 AC-S2-F14-001-06 BR-RM-05 BR-RM-52 BR-RM-53 BR-RT-22
  public static boolean allocatable(RoomFacts room, Instant now) {
    return "AVAILABLE".equals(room.status())
        && room.types().stream()
            .filter(t -> !now.isBefore(t.from()) && now.isBefore(t.until()))
            .anyMatch(t -> "ACTIVE".equals(t.status()));
  }

  /** Why each candidate does not qualify for the room, in the given order; empty when it does. */
  // TRACE: US-S2-F14-001 AC-S2-F14-001-02 AC-S2-F14-001-03 AC-S2-F14-001-07
  public List<Optional<SkipReason>> evaluate(
      UUID roomId, List<RankedCandidate> candidates, Instant now) {
    if (candidates.isEmpty()) {
      return List.of();
    }
    Students students = students(candidates);
    Beds beds = beds(roomId, candidates);
    return candidates.stream().map(c -> reason(c, students, fits(c, beds, now))).toList();
  }

  /**
   * The first candidate, in the given order, for whom {@link #evaluate} gives no reason. It reads
   * the students in growing batches from the top, and only those the room has a bed for, so it
   * costs little when somebody near the top qualifies. The batches see one state of the database
   * only inside a REPEATABLE READ transaction.
   */
  // TRACE: US-S2-F14-001 AC-S2-F14-001-02
  public Optional<RankedCandidate> firstQualifying(
      UUID roomId, List<RankedCandidate> candidates, Instant now) {
    if (candidates.isEmpty()) {
      return Optional.empty();
    }
    Beds beds = beds(roomId, candidates);
    int size = FIRST_BATCH;
    for (int from = 0; from < candidates.size(); from += size, size = Math.min(BATCH, size * 4)) {
      List<RankedCandidate> fitting =
          candidates.subList(from, Math.min(candidates.size(), from + size)).stream()
              .filter(c -> fits(c, beds, now))
              .toList();
      Students students = students(fitting);
      Optional<RankedCandidate> first =
          fitting.stream().filter(c -> reason(c, students, true).isEmpty()).findFirst();
      if (first.isPresent()) {
        return first;
      }
    }
    return Optional.empty();
  }

  /** What the candidates' students are and have reserved. */
  private record Students(
      Map<UUID, StudentEligibility.Facts> facts, Map<UUID, List<ReservationInterval>> reserved) {}

  private Students students(List<RankedCandidate> candidates) {
    List<UUID> ids = candidates.stream().map(RankedCandidate::studentAccountId).distinct().toList();
    Students students = new Students(new HashMap<>(), new HashMap<>());
    for (int from = 0; from < ids.size(); from += BATCH) {
      List<UUID> batch = ids.subList(from, Math.min(ids.size(), from + BATCH));
      students.facts().putAll(held(() -> eligibility.readAll(batch)));
      students.reserved().putAll(assignments.reservedBy(batch));
    }
    return students;
  }

  /** The room's beds and reservations over every stay of the candidates it was read for. */
  private record Beds(List<RoomReservation> reservations, List<CapacityPeriod> capacity) {}

  private boolean fits(RankedCandidate c, Beds beds, Instant now) {
    return AllocationRules.fits(
        stay(c), c.studentAccountId(), now, beds.reservations(), beds.capacity());
  }

  private Beds beds(UUID roomId, List<RankedCandidate> candidates) {
    List<ReservationInterval> stays = candidates.stream().map(this::stay).toList();
    Instant first = stays.stream().map(ReservationInterval::from).min(Instant::compareTo).get();
    Instant last = stays.stream().map(ReservationInterval::until).max(Instant::compareTo).get();
    RoomFacts room = held(() -> rooms.read(Set.of(roomId), first, last)).rooms().get(roomId);
    List<CapacityPeriod> capacity = room == null ? List.of() : capacity(room);
    return new Beds(assignments.reservationsOf(roomId, first), capacity);
  }

  private Optional<SkipReason> reason(RankedCandidate candidate, Students students, boolean fits) {
    UUID student = candidate.studentAccountId();
    ReservationInterval stay = stay(candidate);
    StudentEligibility.Facts known = students.facts().get(student);
    return AllocationRules.skipReason(
        studying(known),
        known != null && known.accountActive(),
        students.reserved().getOrDefault(student, List.of()).stream().anyMatch(stay::overlaps),
        fits);
  }

  private ReservationInterval stay(RankedCandidate candidate) {
    return stay(candidate.stayStart(), candidate.stayEnd());
  }

  /** The reservation interval of a requested stay. */
  ReservationInterval stay(LocalDate start, LocalDate endInclusive) {
    return ReservationInterval.ofStay(start, endInclusive, calendar.zone());
  }

  /** An approved profile with enrollment STUDYING. */
  private static boolean studying(StudentEligibility.Facts facts) {
    return facts != null
        && facts.profileApproved()
        && facts.enrollment().filter(e -> e == Enrollment.STUDYING).isPresent();
  }

  private static List<CapacityPeriod> capacity(RoomFacts room) {
    return room.capacity().stream()
        .map(c -> new CapacityPeriod(c.beds(), new ReservationInterval(c.from(), c.until())))
        .toList();
  }
}
