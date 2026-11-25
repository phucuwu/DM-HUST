package vn.edu.hust.dmhust.modules.housing.domain.repository.write;

import java.time.Instant;
import java.util.UUID;
import java.util.function.Supplier;
import vn.edu.hust.dmhust.modules.housing.domain.Building;
import vn.edu.hust.dmhust.modules.housing.domain.CapacityVersion;
import vn.edu.hust.dmhust.modules.housing.domain.RentPrice;
import vn.edu.hust.dmhust.modules.housing.domain.Room;
import vn.edu.hust.dmhust.modules.housing.domain.RoomType;
import vn.edu.hust.dmhust.modules.housing.domain.TypeAssociation;

/** Transaction and persistence boundary, using the housing datasource and transaction manager. */
public interface HousingWrite {
  <T> T run(Supplier<T> work);

  long create(Building building, UUID actor, Instant now);

  long update(Building building, UUID actor, Instant now);

  void softDeleteBuilding(UUID id, UUID actor, Instant now);

  long create(Room room, UUID actor, Instant now);

  long update(Room room, UUID actor, Instant now);

  long create(RoomType type, UUID actor, Instant now);

  long update(RoomType type, UUID actor, Instant now);

  void persist(CapacityVersion version, UUID actor, Instant now);

  void persist(RentPrice rent, UUID actor, Instant now);

  void persist(TypeAssociation association, UUID actor, Instant now);

  void flush();
}
