package vn.edu.hust.dmhust.modules.accommodation.application.roomassignment;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.RoomAssignmentReadRepository;

/** Answers the room reservation guard within the caller transaction. */
@Service
@Transactional(readOnly = true)
public class ReadRoomAssignmentHandler {

  private final RoomAssignmentReadRepository assignments;

  public ReadRoomAssignmentHandler(RoomAssignmentReadRepository assignments) {
    this.assignments = assignments;
  }

  public boolean hasBlockingReservation(UUID roomId, LocalDate today) {
    return assignments.blocksInactive(roomId, today);
  }
}
