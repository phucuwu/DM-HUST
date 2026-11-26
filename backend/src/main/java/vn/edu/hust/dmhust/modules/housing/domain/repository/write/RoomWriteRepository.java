package vn.edu.hust.dmhust.modules.housing.domain.repository.write;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.Room;
import vn.edu.hust.dmhust.modules.housing.domain.TypeAssociation;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;

public interface RoomWriteRepository {
  Optional<Versioned<Room>> findForUpdate(UUID id);

  Optional<UUID> buildingOf(UUID id);

  boolean numberTaken(UUID buildingId, String number, UUID exceptId);

  long create(Room room, UUID actor, Instant now);

  long update(Room room, UUID actor, Instant now);

  void persist(TypeAssociation association, UUID actor, Instant now);
}
