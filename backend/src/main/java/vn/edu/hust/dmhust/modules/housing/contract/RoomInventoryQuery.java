package vn.edu.hust.dmhust.modules.housing.contract;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The rooms of the dormitory with their type, beds and rent, for the occupancy dashboard (the
 * housing half of S2-F14 contract C-18, plan G-5; written by D in housing under
 * 03-approval-record-s2-f14 L-13 and 05-approval-record-s2-f14 L-17).
 *
 * <p>Read-only: takes no lock and joins the caller's transaction, or opens a read-only one. It
 * checks no permission; the caller has already read the scope it asks about. Rooms of a deleted
 * building are left out. Every list is ordered by building code, floor, room number and, for a
 * history, date. Statuses are the stored names, such as {@code UNDER_MAINTENANCE}.
 */
public interface RoomInventoryQuery {

  /**
   * Which rooms to read.
   *
   * @param buildings only rooms of these buildings; empty means the whole campus, while an empty
   *     set inside means no room at all
   * @param buildingCode only the building with exactly this code; {@code null} for every one
   */
  record Selection(Optional<Set<UUID>> buildings, String buildingCode) {

    public Selection {
      buildings = buildings.map(Set::copyOf);
    }

    public static Selection campus(String buildingCode) {
      return new Selection(Optional.empty(), buildingCode);
    }

    public static Selection within(Set<UUID> buildings, String buildingCode) {
      return new Selection(Optional.of(buildings), buildingCode);
    }
  }

  /** A room on a day; the last three are {@code null} when no type is in effect yet. */
  record InventoryRoom(
      UUID roomId,
      String building,
      int floor,
      String roomNumber,
      String roomStatus,
      String roomType,
      String typeStatus,
      Integer beds) {}

  /** The monthly rent in VND of a room from a day on. */
  record RoomRent(
      String building,
      int floor,
      String roomNumber,
      String roomType,
      LocalDate effectiveFrom,
      long monthlyRent) {}

  /** The beds of a room from a day on. */
  record RoomBeds(
      String building,
      int floor,
      String roomNumber,
      String roomType,
      LocalDate effectiveFrom,
      int beds) {}

  /**
   * The rooms with the type and beds in effect on {@code day}.
   *
   * @param roomStatus only rooms with this stored status; {@code null} for every status
   */
  List<InventoryRoom> rooms(Selection selection, String roomStatus, LocalDate day);

  /** Every rent that applied, applies or is scheduled to apply to the rooms. */
  List<RoomRent> rents(Selection selection);

  /** Every number of beds the rooms had, have or are scheduled to have. */
  List<RoomBeds> beds(Selection selection);
}
