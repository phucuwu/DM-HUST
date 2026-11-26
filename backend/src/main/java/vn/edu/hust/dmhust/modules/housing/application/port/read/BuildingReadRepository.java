package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.util.Optional;
import java.util.UUID;

public interface BuildingReadRepository {
  ReadSlice<BuildingRow> buildings(String status, ReadWindow page);

  Optional<BuildingRow> building(UUID id);

  Optional<String> buildingCode(UUID buildingId);
}
