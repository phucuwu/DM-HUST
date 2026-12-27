package vn.edu.hust.dmhust.modules.accommodation.application.roomassignment;

import java.util.List;
import vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest.StaffRequestResult;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;

/** An assignment with its residency history and every cancellation request on it. */
public record AssignmentHistoryResult(
    StaffAssignmentResult assignment,
    List<ResidencyEvent> events,
    List<StaffRequestResult> cancellationRequests) {
  public AssignmentHistoryResult {
    events = List.copyOf(events);
    cancellationRequests = List.copyOf(cancellationRequests);
  }
}
