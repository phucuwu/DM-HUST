package vn.edu.hust.dmhust.modules.housing.domain.repository.write;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.Building;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;

public interface BuildingWriteRepository {
  Optional<Versioned<Building>> findForUpdate(UUID id);

  Optional<Building> findForShare(UUID id);

  long highestUsedFloor(UUID buildingId);

  boolean hasNonInactiveRoom(UUID buildingId);

  boolean hasAnyRoom(UUID buildingId);

  boolean codeTaken(String code, UUID exceptId);

  long create(Building building, UUID actor, Instant now);

  long update(Building building, UUID actor, Instant now);

  void softDelete(UUID id, UUID actor, Instant now);
}
