package vn.edu.hust.dmhust.modules.housing.domain.repository.write;

import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.Building;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;

public interface BuildingWriteRepository {
  Optional<Versioned<Building>> findForUpdate(UUID id);

  Optional<Building> findForShare(UUID id);
}
