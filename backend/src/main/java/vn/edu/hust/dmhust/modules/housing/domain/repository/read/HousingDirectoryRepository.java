package vn.edu.hust.dmhust.modules.housing.domain.repository.read;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.repository.read.DirectoryViews.*;

public interface HousingDirectoryRepository {
  record Window(long offset, int size, boolean descending) {}

  record Slice<T>(List<T> items, long total) {
    public Slice {
      items = List.copyOf(items);
    }
  }

  Slice<BuildingView> buildings(String status, Window page);

  Optional<BuildingView> building(UUID id);

  Slice<RoomTypeView> roomTypes(String status, LocalDate today, Window page);

  Optional<RoomTypeView> roomType(UUID id, LocalDate today);

  Slice<RoomView> rooms(UUID buildingId, String floor, String status, LocalDate today, Window page);

  Optional<RoomView> room(UUID id, LocalDate today);
}
