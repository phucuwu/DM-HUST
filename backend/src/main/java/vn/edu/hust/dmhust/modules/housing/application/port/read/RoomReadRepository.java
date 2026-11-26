package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface RoomReadRepository {
  ReadSlice<RoomRow> rooms(
      UUID buildingId, String floor, String status, LocalDate today, ReadWindow page);

  Optional<RoomRow> room(UUID id, LocalDate today);

  Optional<RoomTypeAtRow> roomTypeAt(UUID roomId, LocalDate today);
}
