package vn.edu.hust.dmhust.modules.accommodation.domain.repository.write;

import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;

/** Appends to the outcome feed (data-model §3, DM-3) in the caller's transaction. */
public interface AssignmentOutcomeWriteRepository {

  /**
   * Records the outcome of {@code event} under the event's id. It locks the feed's counter until
   * the transaction ends, the last tier of the global lock order, so call it after every other
   * write: sequence numbers are then gapless and in commit order.
   */
  void append(ResidencyEvent event, RoomAssignment assignment);
}
