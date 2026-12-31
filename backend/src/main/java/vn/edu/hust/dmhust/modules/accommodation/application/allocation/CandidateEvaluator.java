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
import java.util.function.Function;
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
    Map<UUID, StudentEligibility.Facts> facts = facts(candidates);
    Map<UUID, List<ReservationInterval>> reserved = reserved(candidates);
    Beds beds = beds(roomId, stays(candidates));
    return candidates.stream()
        .map(c -> reason(c, facts, overlaps(c, reserved), fits(c, beds, now)))
        .toList();
  }

  /**
   * The first candidate, in the given order, for whom {@link #evaluate} gives no reason. It takes
   * the candidates in growing batches from the top, and reads less about those the queue marks as
   * blocked, the room has no bed for, or who have a reservation already. The marks and the batches
   * show one state of the database only inside the REPEATABLE READ transaction that read the queue.
   */
  // TRACE: US-S2-F14-001 AC-S2-F14-001-02
  public Optional<RankedCandidate> firstQualifying(
      UUID roomId, List<RankedCandidate> candidates, Instant now) {
    Beds beds = null;
    int size = FIRST_BATCH;
    for (int from = 0; from < candidates.size(); from += size, size = Math.min(BATCH, size * 4)) {
      List<RankedCandidate> part =
          candidates.subList(from, Math.min(candidates.size(), from + size));
      List<RankedCandidate> batch = held(() -> List.copyOf(part));
      ReservationInterval stays = stays(batch);
      if (beds == null || !beds.cover(stays)) {
        beds = beds(roomId, stays);
      }
      Beds known = beds;
      List<RankedCandidate> fitting =
          batch.stream().filter(c -> c.blocked().isEmpty() && fits(c, known, now)).toList();
      Map<UUID, List<ReservationInterval>> reserved = reserved(fitting);
      List<RankedCandidate> open = fitting.stream().filter(c -> !overlaps(c, reserved)).toList();
      Map<UUID, StudentEligibility.Facts> facts = facts(open);
      Optional<RankedCandidate> first =
          open.stream().filter(c -> reason(c, facts, false, true).isEmpty()).findFirst();
      if (first.isPresent()) {
        return first;
      }
    }
    return Optional.empty();
  }

  private Map<UUID, StudentEligibility.Facts> facts(List<RankedCandidate> candidates) {
    return ofStudents(candidates, ids -> held(() -> eligibility.readAll(ids)));
  }

  private Map<UUID, List<ReservationInterval>> reserved(List<RankedCandidate> candidates) {
    return ofStudents(candidates, assignments::reservedBy);
  }

  /** What {@code read} knows about the candidates' students, read in batches. */
  private static <T> Map<UUID, T> ofStudents(
      List<RankedCandidate> candidates, Function<List<UUID>, Map<UUID, T>> read) {
    List<UUID> ids = candidates.stream().map(RankedCandidate::studentAccountId).distinct().toList();
    Map<UUID, T> found = new HashMap<>();
    for (int from = 0; from < ids.size(); from += BATCH) {
      found.putAll(read.apply(ids.subList(from, Math.min(ids.size(), from + BATCH))));
    }
    return found;
  }

  private boolean overlaps(RankedCandidate c, Map<UUID, List<ReservationInterval>> reserved) {
    return reserved.getOrDefault(c.studentAccountId(), List.of()).stream()
        .anyMatch(stay(c)::overlaps);
  }

  /** The room's beds and reservations over the period it was read for. */
  private record Beds(
      ReservationInterval period,
      List<RoomReservation> reservations,
      List<CapacityPeriod> capacity) {

    boolean cover(ReservationInterval stays) {
      return !stays.from().isBefore(period.from()) && !stays.until().isAfter(period.until());
    }
  }

  private boolean fits(RankedCandidate c, Beds beds, Instant now) {
    return AllocationRules.fits(
        stay(c), c.studentAccountId(), now, beds.reservations(), beds.capacity());
  }

  /** From the start of the earliest stay to the end of the latest one. */
  private ReservationInterval stays(List<RankedCandidate> candidates) {
    List<ReservationInterval> stays = candidates.stream().map(this::stay).toList();
    return new ReservationInterval(
        stays.stream().map(ReservationInterval::from).min(Instant::compareTo).get(),
        stays.stream().map(ReservationInterval::until).max(Instant::compareTo).get());
  }

  private Beds beds(UUID roomId, ReservationInterval period) {
    RoomFacts room =
        held(() -> rooms.read(Set.of(roomId), period.from(), period.until())).rooms().get(roomId);
    List<CapacityPeriod> capacity = room == null ? List.of() : capacity(room);
    return new Beds(period, assignments.reservationsOf(roomId, period.from()), capacity);
  }

  private static Optional<SkipReason> reason(
      RankedCandidate candidate,
      Map<UUID, StudentEligibility.Facts> facts,
      boolean overlaps,
      boolean fits) {
    StudentEligibility.Facts known = facts.get(candidate.studentAccountId());
    return AllocationRules.skipReason(
        studying(known), known != null && known.accountActive(), overlaps, fits);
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
