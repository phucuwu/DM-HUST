package vn.edu.hust.dmhust.modules.accommodation.contract;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Contract C-18: who takes a bed of a room at an instant, for the occupancy dashboard. It answers
 * the dated facts of each assignment and not two counts, so that the counting rules of S1-F05 stay
 * in one place (occupancy's domain). It names no student.
 *
 * <p>Read-only: takes no lock and joins the caller's transaction, or opens a read-only one. It
 * checks no permission; the caller has already restricted the rooms to its scope.
 */
public interface ResidencyOccupancyQuery {

  /**
   * An assignment to a room.
   *
   * @param start when the bed is reserved from; for a transfer, the instant of the move
   * @param expectedEnd the last reserved day, {@code null} when open. A resident who stays longer
   *     keeps the bed until the actual departure
   * @param checkedIn the arrival in this room, {@code null} before it
   * @param checkedOut the departure from this room, by checkout or by transfer
   */
  record RoomStay(
      Instant start,
      LocalDate expectedEnd,
      Instant checkedIn,
      Instant checkedOut,
      Instant cancelled) {}

  /**
   * The assignments of these rooms that had started and not ended at {@code at}. An assignment
   * undone by a reversed transfer never took effect and is left out. A room without any is absent
   * from the map: its beds are known to be free.
   */
  Map<UUID, List<RoomStay>> staysAt(Set<UUID> roomIds, Instant at);
}
