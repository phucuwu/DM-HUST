package vn.edu.hust.dmhust.modules.notification.contract;

import java.util.List;

/**
 * Outcomes after a position, in ascending position order.
 *
 * @param highestPosition the highest position the producer read: at least the last event's, higher
 *     when the page ends with outcomes the producer does not send to 2.08, and the requested
 *     position when it read none. A consumer stores it as its new position.
 */
public record OutcomePage(List<OutcomeEvent> events, long highestPosition) {

  public OutcomePage {
    events = List.copyOf(events);
  }
}
