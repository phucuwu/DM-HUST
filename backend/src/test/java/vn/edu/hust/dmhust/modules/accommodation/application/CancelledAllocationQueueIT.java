package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue;
import vn.edu.hust.dmhust.modules.application.contract.AllocationQueue.RankedCandidate;

/**
 * S2-F14 T100: AC-S2-F14-004-05 read through 2.04's real {@link AllocationQueue}. The claim is
 * still the test double, which sets the same {@code allocated_at} marker, so this is no evidence of
 * the real claim (T065).
 */
class CancelledAllocationQueueIT extends ResidencyIT {

  @Autowired
  @Qualifier("readAllocationQueueHandler")
  private AllocationQueue realQueue;

  @Test
  @Tag("AC-S2-F14-004-05")
  void anApprovedCancellationKeepsTheApplicationOutOfTheRealQueue() {
    Applied first = ranked(apply(), 1);
    Applied second = ranked(apply(), 0);
    Applied third = ranked(apply(), 0);
    assertThat(realOrder(first, second, third))
        .containsExactly(first.id(), second.id(), third.id());

    UUID assignment = allocate(room, first).assignment().id();
    assertThat(realOrder(first, second, third)).containsExactly(second.id(), third.id());
    Map<String, Object> application = application(first);
    UUID request = request(assignment);
    clock.advance(Duration.ofHours(1));

    asStaff(staff, () -> cancellations.approve(request, null));

    assertThat(status(assignment)).isEqualTo("CANCELLED");
    assertThat(application(first)).as("the application is preserved").isEqualTo(application);
    assertThat(realOrder(first, second, third))
        .as("the others keep their order and the cancelled one does not come back")
        .containsExactly(second.id(), third.id());

    clock.set(CLOSES.minusSeconds(1));
    assertThat(realOrder(first, second, third))
        .as("nor at any time before the allocation closes")
        .containsExactly(second.id(), third.id());
  }

  /** Adds what 2.04's queue needs: a ranked intake and the approval with its points. */
  private Applied ranked(Applied application, int hardship) {
    jdbc.update(
        "UPDATE intake SET closes_at = ?, review_deadline = ? WHERE id ="
            + " (SELECT intake_id FROM accommodation_application WHERE id = ?)",
        Timestamp.from(NOW.minus(Duration.ofDays(8))),
        Timestamp.from(NOW.minus(Duration.ofDays(1))),
        application.id());
    jdbc.update(
        "INSERT INTO application_review (id, application_id, application_revision, decision,"
            + " disability_point, hardship_point, decided_by, decided_at)"
            + " VALUES (?, ?, ?, 'APPROVED', 0, ?, ?, ?)",
        UUID.randomUUID(),
        application.id(),
        application.revision() - 1,
        hardship,
        staff,
        Timestamp.from(NOW.minus(Duration.ofDays(2))));
    return application;
  }

  /** The given applications in the order of the real queue; other tests share the database. */
  private List<UUID> realOrder(Applied... applications) {
    Set<UUID> ids = Set.of(List.of(applications).stream().map(Applied::id).toArray(UUID[]::new));
    return realQueue.rankedCandidates(clock.instant()).stream()
        .map(RankedCandidate::applicationId)
        .filter(ids::contains)
        .toList();
  }

  private Map<String, Object> application(Applied application) {
    return jdbc.queryForMap(
        "SELECT * FROM accommodation_application WHERE id = ?", application.id());
  }
}
