package vn.edu.hust.dmhust.modules.housing.contract;

import java.util.Set;
import java.util.UUID;

/**
 * The rooms of buildings, for a module that lists its own records within a building scope (S2-F14,
 * beside contract C-17 and written by D in housing under 03-approval-record-s2-f14 L-13).
 *
 * <p>Read-only: takes no lock and joins the caller's transaction, or opens a read-only one. It
 * checks no permission; the caller has already read the scope it asks about.
 */
public interface BuildingRoomsQuery {

  /**
   * The ids of every room of these buildings, whatever its status. An empty set answers an empty
   * set without a query.
   *
   * @throws NullPointerException for a {@code null} set or element
   */
  Set<UUID> roomsIn(Set<UUID> buildingIds);
}
