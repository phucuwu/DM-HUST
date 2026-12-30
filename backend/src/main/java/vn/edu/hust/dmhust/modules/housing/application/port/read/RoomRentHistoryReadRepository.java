package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The immutable effective rows behind a room's type and rent history (FC-6). Plain reads in the
 * caller's transaction; no lock.
 */
public interface RoomRentHistoryReadRepository {

  /** Which of these rooms exist. */
  Set<UUID> existingRooms(Collection<UUID> roomIds);

  /** Every type association of these rooms, by room and then effective date. */
  List<RoomTypeHistoryRow> associations(Collection<UUID> roomIds);

  /** Every rent price of these room types, by type and then effective date. */
  List<RentHistoryRow> rentPrices(Collection<UUID> roomTypeIds);
}
