package vn.edu.hust.dmhust.modules.accommodation.application.allocation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.RoomAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus;
import vn.edu.hust.dmhust.modules.accommodation.domain.ReservationInterval;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomReservation;
import vn.edu.hust.dmhust.modules.accommodation.domain.SkipReason;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue.BlockReason;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue.RankedCandidate;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock.CapacitySegment;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock.RoomCapacityFacts;
import vn.edu.hust.dmhust.modules.housing.contract.RoomCapacityLock.RoomFacts;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Enrollment;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Facts;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Subject;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/** The search for the first qualifying candidate against the evaluation of the whole queue. */
class CandidateEvaluatorTest {

  private static final Instant NOW = Instant.parse("2027-01-10T05:00:00Z");
  private static final LocalDate FEB_1 = LocalDate.of(2027, 2, 1);
  private static final LocalDate JUN_30 = LocalDate.of(2027, 6, 30);
  private static final UUID ROOM = UUID.randomUUID();
  private static final int MAX_IDS = 1000;

  private final StudentEligibility eligibility = mock(StudentEligibility.class);
  private final RoomCapacityLock rooms = mock(RoomCapacityLock.class);
  private final RoomAssignmentReadRepository assignments = mock(RoomAssignmentReadRepository.class);
  private final BusinessCalendar calendar = new BusinessCalendar(Clock.systemUTC());
  private final CandidateEvaluator evaluator =
      new CandidateEvaluator(eligibility, rooms, assignments, calendar);

  private final Map<UUID, Facts> facts = new HashMap<>();
  private final Map<UUID, List<ReservationInterval>> reserved = new HashMap<>();
  private final List<RoomReservation> taken = new ArrayList<>();
  private final List<Set<UUID>> reads = new ArrayList<>();
  private int beds = 1;

  @BeforeEach
  void setUp() {
    when(eligibility.readAll(any()))
        .thenAnswer(call -> {
          Set<UUID> ids = new HashSet<>(call.<Collection<UUID>>getArgument(0));
          assertThat(ids).as("the limit of contract C-01").hasSizeLessThanOrEqualTo(MAX_IDS);
          reads.add(ids);
          Map<UUID, Facts> found = new HashMap<>();
          ids.forEach(id -> found.put(id, facts.get(id)));
          return found;
        });
    when(assignments.reservedBy(any()))
        .thenAnswer(call -> {
          Map<UUID, List<ReservationInterval>> found = new HashMap<>(reserved);
          found.keySet().retainAll(call.<Collection<UUID>>getArgument(0));
          return found;
        });
    when(assignments.reservationsOf(any(), any()))
        .thenAnswer(call ->
            taken.stream()
                .filter(r -> r.interval().until().isAfter(call.<Instant>getArgument(1)))
                .toList());
    when(rooms.read(any(), any(), any()))
        .thenAnswer(call ->
            new RoomCapacityFacts(
                Map.of(
                    ROOM,
                    new RoomFacts(
                        ROOM,
                        UUID.randomUUID(),
                        "AVAILABLE",
                        List.of(),
                        List.of(
                            new CapacitySegment(
                                beds, call.getArgument(1), call.getArgument(2)))))));
  }

  private UUID student(boolean active, Enrollment enrollment) {
    UUID id = UUID.randomUUID();
    facts.put(id, new Facts(id, Subject.STUDENT, active, true, Optional.of(enrollment)));
    return id;
  }

  private UUID qualifying() {
    return student(true, Enrollment.STUDYING);
  }

  private UUID overlapping() {
    UUID id = qualifying();
    reserved.put(id, List.of(stay(FEB_1, FEB_1)));
    return id;
  }

  private ReservationInterval stay(LocalDate start, LocalDate end) {
    return ReservationInterval.ofStay(start, end, calendar.zone());
  }

  /** As 2.04's queue marks a student: an Inactive account before enrollment. */
  private Optional<BlockReason> mark(UUID student) {
    Facts known = facts.get(student);
    if (!known.accountActive()) {
      return Optional.of(BlockReason.ACCOUNT_INACTIVE);
    }
    return known.enrollment().equals(Optional.of(Enrollment.STUDYING))
        ? Optional.empty()
        : Optional.of(BlockReason.NOT_STUDYING);
  }

  private static RankedCandidate candidate(int position, UUID student, LocalDate from) {
    return candidate(position, student, from, Optional.empty());
  }

  private static RankedCandidate candidate(
      int position, UUID student, LocalDate from, Optional<BlockReason> blocked) {
    return new RankedCandidate(
        UUID.randomUUID(),
        1,
        "A" + position,
        student,
        UUID.randomUUID(),
        from,
        JUN_30,
        null,
        0,
        NOW,
        position,
        NOW.plusSeconds(60),
        blocked);
  }

  private static List<RankedCandidate> queue(int size, IntFunction<UUID> student) {
    List<RankedCandidate> queue = new ArrayList<>(size);
    for (int i = 0; i < size; i++) {
      queue.add(candidate(i + 1, student.apply(i), FEB_1));
    }
    return queue;
  }

  /** What the list showed when it evaluated everybody: the first without a reason. */
  private Optional<RankedCandidate> firstOfAll(List<RankedCandidate> queue) {
    List<Optional<SkipReason>> reasons = evaluator.evaluate(ROOM, queue, NOW);
    for (int i = 0; i < queue.size(); i++) {
      if (reasons.get(i).isEmpty()) {
        return Optional.of(queue.get(i));
      }
    }
    return Optional.empty();
  }

  @Test
  @Tag("AC-S2-F14-001-02")
  void theSearchFindsTheFirstOfTheWholeQueueAndAPageHasTheSameReasons() {
    for (int seed = 0; seed < 200; seed++) {
      Random random = new Random(seed);
      facts.clear();
      reserved.clear();
      taken.clear();
      beds = random.nextInt(3);
      for (int i = 0; i < random.nextInt(4); i++) {
        LocalDate from = FEB_1.plusDays(random.nextInt(140) - 20);
        taken.add(
            new RoomReservation(
                UUID.randomUUID(),
                AssignmentStatus.ALLOCATED,
                stay(from, from.plusDays(random.nextInt(60)))));
      }
      int blockedOf100 = List.of(0, 60, 95, 99, 100).get(random.nextInt(5));
      List<RankedCandidate> queue = new ArrayList<>();
      int size = random.nextInt(1500);
      for (int i = 0; i < size; i++) {
        UUID student =
            random.nextInt(100) >= blockedOf100
                ? qualifying()
                : switch (random.nextInt(3)) {
                  case 0 -> student(true, Enrollment.ON_LEAVE);
                  case 1 -> student(false, Enrollment.STUDYING);
                  default -> overlapping();
                };
        Optional<BlockReason> marked = seed % 2 == 0 ? mark(student) : Optional.empty();
        queue.add(candidate(i + 1, student, FEB_1.plusDays(random.nextInt(90)), marked));
      }

      assertThat(evaluator.firstQualifying(ROOM, queue, NOW))
          .as("seed %d", seed)
          .isEqualTo(firstOfAll(queue));
      int from = random.nextInt(size + 1);
      int to = Math.min(size, from + 20);
      assertThat(evaluator.evaluate(ROOM, queue.subList(from, to), NOW))
          .as("seed %d, page at %d", seed, from)
          .isEqualTo(evaluator.evaluate(ROOM, queue, NOW).subList(from, to));
    }
  }

  @Test
  @Tag("AC-S2-F14-001-02")
  void theSearchStopsReadingStudentsOnceSomebodyQualifies() {
    List<RankedCandidate> queue = queue(5000, i -> qualifying());

    assertThat(evaluator.firstQualifying(ROOM, queue, NOW)).contains(queue.getFirst());

    assertThat(reads).singleElement().satisfies(ids -> assertThat(ids).hasSizeLessThan(100));
  }

  @Test
  @Tag("AC-S2-F14-001-02")
  void aQueueWhereNobodyQualifiesIsReadOnceInFewBatches() {
    List<RankedCandidate> queue = queue(5000, i -> student(true, Enrollment.ON_LEAVE));

    assertThat(evaluator.firstQualifying(ROOM, queue, NOW)).isEmpty();

    assertThat(reads.stream().mapToInt(Set::size).sum()).isEqualTo(5000);
    assertThat(reads).hasSizeLessThan(10);
  }

  @Test
  @Tag("AC-S2-F14-001-02")
  void thoseMarkedBlockedOrWithAReservationNeedNoEligibility() {
    List<RankedCandidate> queue = new ArrayList<>();
    for (int i = 0; i < 3000; i++) {
      UUID student = i % 2 == 0 ? student(true, Enrollment.ON_LEAVE) : overlapping();
      queue.add(candidate(i + 1, student, FEB_1, mark(student)));
    }

    assertThat(evaluator.firstQualifying(ROOM, queue, NOW)).isEmpty();

    assertThat(reads).isEmpty();
  }

  @Test
  @Tag("AC-S2-F14-001-02")
  void aFullRoomNeedsNoStudent() {
    beds = 0;

    assertThat(evaluator.firstQualifying(ROOM, queue(5000, i -> qualifying()), NOW)).isEmpty();

    assertThat(reads.stream().mapToInt(Set::size).sum()).isZero();
    verify(rooms, times(1)).read(any(), any(), any()); // every stay is the same
  }
}
