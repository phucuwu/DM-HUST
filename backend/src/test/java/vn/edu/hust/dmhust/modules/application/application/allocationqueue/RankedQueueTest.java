package vn.edu.hust.dmhust.modules.application.application.allocationqueue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import vn.edu.hust.dmhust.modules.application.application.ApplicationActor;
import vn.edu.hust.dmhust.modules.application.application.port.read.AllocationQueueReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.QueueCandidateRow;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue.BlockReason;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue.RankedCandidate;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Enrollment;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Facts;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility.Subject;

/** The queue of the contract, whose eligibility is read when a candidate is first used. */
class RankedQueueTest {

  private static final Instant NOW = Instant.parse("2027-01-10T05:00:00Z");
  private static final LocalDate FEB_1 = LocalDate.of(2027, 2, 1);
  private static final int MAX_IDS = 1000;

  private final AllocationQueueReadRepository repository =
      mock(AllocationQueueReadRepository.class);
  private final StudentEligibility eligibility = mock(StudentEligibility.class);
  private final ReadAllocationQueueHandler queue =
      new ReadAllocationQueueHandler(
          repository, eligibility, mock(ApplicationActor.class), Clock.systemUTC());

  private final List<QueueCandidateRow> rows = new ArrayList<>();
  private final Map<UUID, Facts> facts = new HashMap<>();
  private final List<UUID> read = new ArrayList<>();
  private int reads;

  @BeforeEach
  void setUp() {
    when(repository.candidates(NOW)).thenReturn(rows);
    when(eligibility.readAll(any()))
        .thenAnswer(call -> {
          Collection<UUID> ids = call.getArgument(0);
          assertThat(ids).as("the limit of contract C-01").hasSizeLessThanOrEqualTo(MAX_IDS);
          read.addAll(ids);
          reads++;
          Map<UUID, Facts> found = new HashMap<>();
          ids.forEach(id -> found.put(id, facts.get(id)));
          return found;
        });
  }

  /** Adds the next in line and returns what the contract says about them. */
  private RankedCandidate next(Optional<BlockReason> blocked) {
    UUID student = UUID.randomUUID();
    int position = rows.size() + 1;
    boolean active = !blocked.equals(Optional.of(BlockReason.ACCOUNT_INACTIVE));
    Enrollment enrollment =
        blocked.equals(Optional.of(BlockReason.NOT_STUDYING))
            ? Enrollment.ON_LEAVE
            : Enrollment.STUDYING;
    facts.put(student, new Facts(student, Subject.STUDENT, active, true, Optional.of(enrollment)));
    QueueCandidateRow row =
        new QueueCandidateRow(
            UUID.randomUUID(),
            2,
            "A" + position,
            student,
            UUID.randomUUID(),
            FEB_1,
            FEB_1.plusDays(90),
            null,
            1,
            NOW.plusSeconds(position),
            position,
            NOW.plusSeconds(86_400));
    rows.add(row);
    return new RankedCandidate(
        row.applicationId(),
        row.revision(),
        row.reference(),
        student,
        row.intakeId(),
        row.stayStart(),
        row.stayEnd(),
        row.preferences(),
        row.score(),
        row.applicationTime(),
        position,
        row.allocationClosesAt(),
        blocked);
  }

  private void line(int size) {
    for (int i = 0; i < size; i++) {
      next(Optional.empty());
    }
  }

  @Test
  @Tag("AC-S2-F13-006-01")
  void everyCandidateIsTheSameInWhateverOrderTheyAreUsed() {
    for (int seed = 0; seed < 100; seed++) {
      Random random = new Random(seed);
      rows.clear();
      facts.clear();
      read.clear();
      List<RankedCandidate> expected = new ArrayList<>();
      int size = random.nextInt(3000);
      for (int i = 0; i < size; i++) {
        expected.add(
            next(
                switch (random.nextInt(4)) {
                  case 0 -> Optional.of(BlockReason.NOT_STUDYING);
                  case 1 -> Optional.of(BlockReason.ACCOUNT_INACTIVE);
                  default -> Optional.empty();
                }));
      }

      List<RankedCandidate> actual = queue.rankedCandidates(NOW);

      assertThat(actual).hasSize(size);
      for (int i = 0; i < random.nextInt(6); i++) {
        int from = random.nextInt(size + 1);
        int to = Math.min(size, from + random.nextInt(60));
        assertThat(actual.subList(from, to))
            .as("seed %d, %d to %d", seed, from, to)
            .isEqualTo(expected.subList(from, to));
      }
      assertThat(actual).as("seed %d", seed).isEqualTo(expected);
      assertThat(read).as("seed %d: each student once", seed).hasSize(size).doesNotHaveDuplicates();
    }
  }

  @Test
  @Tag("AC-S2-F13-006-01")
  void theTopOfTheQueueIsReadWithoutTheRest() {
    line(5000);

    List<RankedCandidate> ranked = queue.rankedCandidates(NOW);
    assertThat(ranked).hasSize(5000);
    assertThat(read).isEmpty();
    assertThat(ranked.stream().findFirst()).isPresent();
    List.copyOf(ranked.subList(0, 20));

    assertThat(read).hasSizeLessThan(100);
    verify(repository, times(1)).candidates(NOW);
  }

  @Test
  @Tag("AC-S2-F13-006-01")
  void theWholeQueueTakesFewReads() {
    line(5000);

    assertThat(List.copyOf(queue.rankedCandidates(NOW))).hasSize(5000);

    assertThat(reads).isLessThan(10);
  }

  @Test
  @Tag("AC-S2-F13-006-01")
  void aFailedReadReachesTheOneWhoUsesTheCandidateAndLeavesNoGap() {
    RankedCandidate only = next(Optional.of(BlockReason.NOT_STUDYING));
    doThrow(new DataAccessResourceFailureException("down"))
        .doReturn(facts)
        .when(eligibility)
        .readAll(any());

    List<RankedCandidate> ranked = queue.rankedCandidates(NOW);

    assertThatThrownBy(ranked::getFirst).isInstanceOf(DataAccessResourceFailureException.class);
    assertThat(ranked).containsExactly(only);
  }
}
