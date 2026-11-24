package vn.edu.hust.dmhust.modules.accommodation.application.reservation.query;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.read.RoomAssignmentReadRepository;

/** Answers the room reservation guard within the caller transaction. */
@Service
public class BlockingReservationQueryHandler {

  private final RoomAssignmentReadRepository assignments;

  public BlockingReservationQueryHandler(RoomAssignmentReadRepository assignments) {
    this.assignments = assignments;
  }

  public boolean hasBlockingReservation(UUID roomId, LocalDate today) {
    return assignments.blocksInactive(roomId, today);
  }
}
