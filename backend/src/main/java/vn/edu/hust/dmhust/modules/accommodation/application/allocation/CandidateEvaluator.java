package vn.edu.hust.dmhust.modules.accommodation.application.allocation;

import static vn.edu.hust.dmhust.modules.accommodation.application.allocation.ApplicationAllocations.held;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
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
    List<UUID> students =
        candidates.stream().map(RankedCandidate::studentAccountId).distinct().toList();
    Map<UUID, StudentEligibility.Facts> facts = new HashMap<>();
    Map<UUID, List<ReservationInterval>> reserved = new HashMap<>();
    for (int from = 0; from < students.size(); from += BATCH) {
      List<UUID> batch = students.subList(from, Math.min(students.size(), from + BATCH));
      facts.putAll(held(() -> eligibility.readAll(batch)));
      reserved.putAll(assignments.reservedBy(batch));
    }
    List<ReservationInterval> stays =
        candidates.stream().map(c -> stay(c.stayStart(), c.stayEnd())).toList();
    Instant first = stays.stream().map(ReservationInterval::from).min(Instant::compareTo).get();
    Instant last = stays.stream().map(ReservationInterval::until).max(Instant::compareTo).get();
    RoomFacts room = held(() -> rooms.read(Set.of(roomId), first, last)).rooms().get(roomId);
    List<CapacityPeriod> capacity = room == null ? List.of() : capacity(room);
    List<RoomReservation> reservations = assignments.reservationsOf(roomId, first);

    List<Optional<SkipReason>> results = new ArrayList<>(candidates.size());
    for (int i = 0; i < candidates.size(); i++) {
      UUID student = candidates.get(i).studentAccountId();
      ReservationInterval stay = stays.get(i);
      StudentEligibility.Facts known = facts.get(student);
      results.add(
          AllocationRules.skipReason(
              studying(known),
              known != null && known.accountActive(),
              reserved.getOrDefault(student, List.of()).stream().anyMatch(stay::overlaps),
              AllocationRules.fits(stay, student, now, reservations, capacity)));
    }
    return results;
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
