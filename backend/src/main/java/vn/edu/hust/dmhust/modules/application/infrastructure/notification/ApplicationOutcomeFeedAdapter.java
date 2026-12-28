package vn.edu.hust.dmhust.modules.application.infrastructure.notification;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.application.application.port.read.ApplicationOutcomeReadRepository;
import vn.edu.hust.dmhust.modules.notification.contract.ApplicationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.contract.OutcomeEvent;
import vn.edu.hust.dmhust.modules.notification.contract.OutcomePage;

/** 2.04's outcomes for 2.08 (S2-F17 contract N-01): a snapshot read that takes no lock. */
@Component
public class ApplicationOutcomeFeedAdapter implements ApplicationOutcomeFeed {

  private final ApplicationOutcomeReadRepository outcomes;

  public ApplicationOutcomeFeedAdapter(ApplicationOutcomeReadRepository outcomes) {
    this.outcomes = outcomes;
  }

  // TRACE: US-S2-F13-009 AC-S2-F13-009-04
  @Override
  public OutcomePage readAfter(long position, int limit) {
    if (position < 0 || limit < 1) {
      throw new IllegalArgumentException(
          "position must not be negative and limit must be positive");
    }
    List<OutcomeEvent> events =
        outcomes.readAfter(position, limit).stream()
            .map(o ->
                new OutcomeEvent(
                    o.position(),
                    o.eventId().toString(),
                    o.kind(),
                    o.studentAccountId(),
                    o.recordType(),
                    o.recordRef(),
                    o.recordedAt(),
                    Optional.empty()))
            .toList();
    return new OutcomePage(events, events.isEmpty() ? position : events.getLast().position());
  }
}
