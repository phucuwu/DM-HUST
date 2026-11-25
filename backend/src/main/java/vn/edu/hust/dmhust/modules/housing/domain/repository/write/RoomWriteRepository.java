package vn.edu.hust.dmhust.modules.housing.domain.repository.write;

import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.Room;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;

public interface RoomWriteRepository {
  Optional<Versioned<Room>> findForUpdate(UUID id);

  Optional<UUID> buildingOf(UUID id);

  boolean numberTaken(UUID buildingId, String number, UUID exceptId);
}
