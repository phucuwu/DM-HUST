package vn.edu.hust.dmhust.modules.accommodation.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.accommodation.support.RealQueueIT;

/** S2-F14 T100: AC-S2-F14-004-05 on 2.04's real queue and claim. */
class CancelledAllocationQueueIT extends RealQueueIT {

  @Test
  @Tag("AC-S2-F14-004-05")
  void anApprovedCancellationKeepsTheApplicationOutOfTheRealQueue() {
    Applied first = ranked(1);
    Applied second = ranked(0);
    Applied third = ranked(0);
    assertThat(queued(first, second, third)).containsExactly(first.id(), second.id(), third.id());

    UUID assignment = allocate(room, first).assignment().id();
    assertThat(queued(first, second, third)).containsExactly(second.id(), third.id());
    Map<String, Object> application = application(first);
    UUID request = request(assignment);
    clock.advance(Duration.ofHours(1));

    asStaff(staff, () -> cancellations.approve(request, null));

    assertThat(status(assignment)).isEqualTo("CANCELLED");
    assertThat(application(first)).as("the application is preserved").isEqualTo(application);
    assertThat(queued(first, second, third))
        .as("the others keep their order and the cancelled one does not come back")
        .containsExactly(second.id(), third.id());

    clock.set(CLOSES.minusSeconds(1));
    assertThat(queued(first, second, third))
        .as("nor at any time before the allocation closes")
        .containsExactly(second.id(), third.id());
  }

  private Map<String, Object> application(Applied application) {
    return jdbc.queryForMap(
        "SELECT * FROM accommodation_application WHERE id = ?", application.id());
  }
}
