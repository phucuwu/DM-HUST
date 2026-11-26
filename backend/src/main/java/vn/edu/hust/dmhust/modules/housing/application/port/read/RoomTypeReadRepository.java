package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface RoomTypeReadRepository {
  ReadSlice<RoomTypeRow> roomTypes(String status, LocalDate today, ReadWindow page);

  Optional<RoomTypeRow> roomType(UUID id, LocalDate today);

  Optional<RoomTypeFiguresRow> typeFigures(UUID roomTypeId, LocalDate today);
}
