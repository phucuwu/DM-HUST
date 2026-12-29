package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery;

public interface RoomReadRepository {
  ReadSlice<RoomRow> rooms(
      UUID buildingId, String floor, String status, LocalDate today, ReadWindow page);

  Optional<RoomRow> room(UUID id, LocalDate today);

  Optional<RoomTypeAtRow> roomTypeAt(UUID roomId, LocalDate today);

  /** Labels of these rooms, whatever their status; takes no lock (contract C-17). */
  List<RoomDirectoryQuery.RoomLabel> labels(Collection<UUID> roomIds);

  /** The rooms of these buildings, whatever their status; takes no lock (contract C-17). */
  Set<UUID> roomIdsIn(Collection<UUID> buildingIds);
}
