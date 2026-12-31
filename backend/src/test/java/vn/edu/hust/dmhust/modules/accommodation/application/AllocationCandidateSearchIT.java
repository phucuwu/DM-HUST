package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.accommodation.application.allocation.AllocationCandidatesResult;
import vn.edu.hust.dmhust.modules.accommodation.application.allocation.ReadAllocationCandidateHandler;
import vn.edu.hust.dmhust.modules.accommodation.support.AllocationIT;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** The candidate list and the allocation when a long run of the queue's top is blocked. */
class AllocationCandidateSearchIT extends AllocationIT {

  private static final int PAGE = 20;

  /** More than the first page and the first batch of the search together. */
  private static final int BLOCKED = 84;

  private static final String QUALIFIES = "QUALIFIES";

  @Autowired private ReadAllocationCandidateHandler candidates;

  private final List<Applied> line = new ArrayList<>();
  private final List<String> expected = new ArrayList<>();

  private AllocationCandidatesResult page(int page) {
    return asStaff(staff, () -> candidates.candidates(room, page, PAGE));
  }

  private void add(Applied application, String result) {
    line.add(application);
    expected.add(result);
  }

  /** The next in line, blocked for one of the four reasons in turn. */
  private void addBlocked() {
    switch (line.size() % 4) {
      case 0 -> {
        Applied a = apply();
        enrollment(a.student(), "ON_LEAVE");
        add(a, "NOT_STUDYING");
      }
      case 1 -> {
        Applied a = apply();
        jdbc.update(
            "UPDATE user_account SET is_active = false, deactivated_at = now() WHERE id = ?",
            a.student());
        add(a, "ACCOUNT_INACTIVE");
      }
      case 2 -> {
        Applied a = apply();
        fixtures.assignment(elsewhere, a.student(), "ALLOCATED", FEB_1, FEB_1);
        add(a, "OVERLAPPING_ASSIGNMENT");
      }
      default -> add(apply(studying(), 0, FEB_1, JUL_1), "NO_CAPACITY_FOR_STAY");
    }
  }

  private static final LocalDate JUL_1 = JUN_30.plusDays(1);

  private UUID elsewhere;

  /** The room is full from 1 July; the first {@link #BLOCKED} in line do not qualify. */
  private void blockedTop() {
    elsewhere = room(1);
    fixtures.assignment(room, fixtures.student(), "ALLOCATED", JUL_1, null);
    fixtures.assignment(room, fixtures.student(), "ALLOCATED", JUL_1, null);
    for (int i = 0; i < BLOCKED; i++) {
      addBlocked();
    }
  }

  private void assertEveryPage(UUID first) {
    int pages = (line.size() + PAGE - 1) / PAGE;
    for (int p = 0; p <= pages; p++) { // the last one is past the end
      AllocationCandidatesResult result = page(p);
      int from = Math.min(line.size(), p * PAGE);
      int to = Math.min(line.size(), from + PAGE);
      assertThat(result.firstQualifying()).as("page %d", p).isEqualTo(first);
      assertThat(result.items())
          .as("page %d", p)
          .extracting(i -> i.ranked().applicationId())
          .containsExactlyElementsOf(line.subList(from, to).stream().map(Applied::id).toList());
      assertThat(result.items())
          .as("page %d", p)
          .extracting(i -> i.skipReason().map(Enum::name).orElse(QUALIFIES))
          .containsExactlyElementsOf(expected.subList(from, to));
    }
  }

  @Test
  @Tag("AC-S2-F14-001-02")
  void everyPageShowsItsOwnReasonsAndTheFirstWhoQualifiesBehindALongBlockedRun() {
    blockedTop();
    assertEveryPage(null);

    Applied first = apply();
    add(first, QUALIFIES);
    addBlocked();
    Applied next = apply();
    add(next, QUALIFIES);
    assertEveryPage(first.id());

    assertRefused(room, next, "CANDIDATE_OUT_OF_ORDER");
    List<Map<String, Object>> skips = skipsOf(allocate(room, first).assignment().id());
    assertThat(skips)
        .extracting(s -> s.get("skipped_application_id"))
        .containsExactlyElementsOf(line.subList(0, BLOCKED).stream().map(Applied::id).toList());
    assertThat(skips)
        .extracting(s -> s.get("reason_code"))
        .containsExactlyElementsOf(expected.subList(0, BLOCKED));
    for (int i = 0; i < BLOCKED; i++) {
      assertThat(skips.get(i)).containsEntry("queue_position", i + 1);
    }
  }

  @Test
  @Tag("AC-S2-F14-001-02")
  void aChangeCommittedAfterTheQueueWasReadIsNotMixedIntoTheList() {
    blockedTop();
    Applied first = apply();
    add(first, QUALIFIES);
    Applied next = apply();
    add(next, QUALIFIES);
    TransactionTemplate other = new TransactionTemplate(transactions);
    other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    queue.afterNextRead(() ->
        other.executeWithoutResult(status -> {
          enrollment(line.getFirst().student(), "STUDYING");
          enrollment(first.student(), "ON_LEAVE");
        }));

    AllocationCandidatesResult during = page(0);

    assertThat(during.firstQualifying()).isEqualTo(first.id());
    assertThat(during.items().getFirst().skipReason()).map(Enum::name).contains("NOT_STUDYING");
    AllocationCandidatesResult after = page(0);
    assertThat(after.firstQualifying()).isEqualTo(line.getFirst().id());
    assertThat(after.items().getFirst().skipReason()).isEmpty();
  }

  @Test
  @Tag("AC-S2-F14-001-02")
  void anAllocationUsesTheQueueOnlyAsFarAsItsCandidate() {
    Applied first = apply();
    Applied second = apply();
    Applied third = apply();

    // Each is first when their turn comes: the next one shows that nobody else is above.
    queue.failAfter(1);
    allocate(room, first);
    allocate(room, second);

    queue.failAfter(0);
    assertRefused(room(1), third, "ALLOCATION_HELD");
  }

  @Test
  @Tag("AC-S2-F14-001-10")
  void aProducerThatFailsWhileTheQueueIsUsedHoldsTheAllocation() {
    Applied first = apply();
    Applied second = apply();
    enrollment(first.student(), "ON_LEAVE");

    queue.failAfter(1);
    assertRefused(room, second, "ALLOCATION_HELD");
    assertThatThrownBy(() -> page(0))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.code()).isEqualTo("ALLOCATION_HELD"));
  }

  @Test
  @Tag("AC-S2-F14-001-10")
  void aProducerThatFailsBelowThePageHoldsTheSearchForTheFirst() {
    blockedTop();

    queue.failAfter(PAGE);

    assertThatThrownBy(() -> page(0))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.code()).isEqualTo("ALLOCATION_HELD"));
  }
}
