package vn.edu.hust.dmhust.modules.student.contract;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Service-provider interface for the student's current room (US-S1-F03-006). The accommodation
 * module implements it in Sprint 2 (2.05). A current room is an ALLOCATED assignment covering
 * {@code today} on the business calendar (ERD v1 §8), or a CHECKED_IN assignment that has not been
 * checked out or transferred, even after its expected end date: an expected end alone never
 * establishes departure (2.05 Allocation and residency BSP §1.4; S2-F12 contract C-10, [DEC12]
 * A-5). Without an implementation the student home reports the room state as UNASSIGNED; it never
 * invents a room, building or rent.
 */
public interface CurrentRoomProvider {

  /** A current assignment of the student's own account. */
  record CurrentRoom(String building, String room) {}

  /** The current room of {@code accountId} on {@code today}, by the rule above, if any. */
  Optional<CurrentRoom> forAccount(UUID accountId, LocalDate today);
}
