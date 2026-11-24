package vn.edu.hust.dmhust.modules.housing.domain.repository.write;

import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.entity.CapacityVersionEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.RoomTypeEntity;

public interface RoomTypeWriteRepository {
  Optional<RoomTypeEntity> findForUpdate(UUID id);

  Optional<RoomTypeEntity> findForShare(UUID id);

  Optional<CapacityVersionEntity> latestCapacityVersion(UUID roomTypeId);
}
