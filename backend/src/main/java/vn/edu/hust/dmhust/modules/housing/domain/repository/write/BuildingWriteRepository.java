package vn.edu.hust.dmhust.modules.housing.domain.repository.write;

import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.entity.BuildingEntity;

public interface BuildingWriteRepository {
  Optional<BuildingEntity> findForUpdate(UUID id);

  Optional<BuildingEntity> findForShare(UUID id);
}
