package vn.edu.hust.dmhust.modules.accommodation.application.roomassignment;

import java.util.List;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.CancellationRequestRow;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.OwnAssignmentRow;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;

/** One of the caller's assignments with its room label, {@code upcoming} and requests. */
public record OwnRoomAssignmentResult(
    OwnAssignmentRow assignment,
    RoomLabel room,
    boolean upcoming,
    List<CancellationRequestRow> cancellationRequests) {

  public OwnRoomAssignmentResult {
    cancellationRequests = List.copyOf(cancellationRequests);
  }
}
