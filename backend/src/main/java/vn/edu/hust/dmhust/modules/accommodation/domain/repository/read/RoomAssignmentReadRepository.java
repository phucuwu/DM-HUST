package vn.edu.hust.dmhust.modules.accommodation.domain.repository.read;

import java.time.LocalDate;
import java.util.UUID;

/** Reads room assignments in the caller transaction. */
public interface RoomAssignmentReadRepository {

  /** Whether a checked-in or current allocated assignment blocks making the room inactive. */
  boolean blocksInactive(UUID roomId, LocalDate today);
}
