package vn.edu.hust.dmhust.modules.notification.contract;

import java.util.List;

/**
 * Outcomes after a position, in ascending position order.
 *
 * @param highestPosition the highest position in {@code events}, or the requested position when
 *     there are none
 */
public record OutcomePage(List<OutcomeEvent> events, long highestPosition) {

  public OutcomePage {
    events = List.copyOf(events);
  }
}
