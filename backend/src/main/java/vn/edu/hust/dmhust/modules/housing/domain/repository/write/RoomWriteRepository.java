package vn.edu.hust.dmhust.modules.housing.domain.repository.write;

import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.entity.RoomEntity;

public interface RoomWriteRepository {
  Optional<RoomEntity> findForUpdate(UUID id);

  Optional<UUID> buildingOf(UUID id);
}
