package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** The locks and facts of contract C-06, in the caller's transaction. */
public interface RoomCapacityReadRepository {

  /** Locks the buildings of these rooms {@code FOR SHARE}, in ascending id. */
  void lockBuildingsOf(Collection<UUID> roomIds);

  /** Locks these room types {@code FOR SHARE}, in ascending id. */
  void lockTypes(Collection<UUID> roomTypeIds);

  /**
   * Locks these rooms {@code FOR NO KEY UPDATE}, in ascending id: against every other lock and
   * change of the room, but not against a new row that only references it.
   */
  void lockRooms(Collection<UUID> roomIds);

  /**
   * One row per room and type association in effect on any day of {@code [first, last]}, by room
   * and then effective date. A room without such an association has one row without a type.
   */
  List<RoomCapacityRow> associations(Collection<UUID> roomIds, LocalDate first, LocalDate last);
}
