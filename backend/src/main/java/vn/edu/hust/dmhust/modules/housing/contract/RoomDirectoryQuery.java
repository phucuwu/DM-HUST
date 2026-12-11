package vn.edu.hust.dmhust.modules.housing.contract;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Room labels for other modules: contract C-17 of S2-F14 (written by D in housing under
 * 03-approval-record-s2-f14 L-13, design accepted in 05-approval-record-s2-f14 L-15).
 *
 * <p>Read-only: takes no lock and joins the caller's transaction, or opens a read-only one.
 * Inactive rooms keep their label; unknown ids are absent from the answer. A label carries no
 * capacity, rent or resident.
 */
public interface RoomDirectoryQuery {

  /**
   * The label of each known room among {@code roomIds}. An empty set answers an empty map without a
   * query.
   *
   * @throws NullPointerException for a {@code null} set or element
   */
  Map<UUID, RoomLabel> labels(Set<UUID> roomIds);

  /**
   * A room as housing names it: the building's code, the floor and room number as entered, and the
   * room's status ({@code AVAILABLE}, {@code UNDER_MAINTENANCE} or {@code INACTIVE}).
   */
  record RoomLabel(
      UUID roomId,
      UUID buildingId,
      String buildingCode,
      String floor,
      String roomNumber,
      String status) {}
}
