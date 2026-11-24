package vn.edu.hust.dmhust.modules.student.contract;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Service-provider interface for the student's current room (US-S1-F03-006). The accommodation
 * module implements it in S1-F05 (Sprint 2): an ALLOCATED or CHECKED_IN assignment covering {@code
 * today} on the business calendar (ERD v1 Â§8). In Sprint 1 no implementation exists, and the
 * student home reports the room state as UNASSIGNED; it never invents a room, building or rent.
 */
public interface CurrentRoomProvider {

  /** A current assignment of the student's own account. */
  record CurrentRoom(String building, String room) {}

  /** The assignment of {@code accountId} covering {@code today}, if any. */
  Optional<CurrentRoom> forAccount(UUID accountId, LocalDate today);
}
