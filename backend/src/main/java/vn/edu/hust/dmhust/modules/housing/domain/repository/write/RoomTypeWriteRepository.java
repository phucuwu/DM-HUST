package vn.edu.hust.dmhust.modules.housing.domain.repository.write;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.CapacityVersion;
import vn.edu.hust.dmhust.modules.housing.domain.RoomType;
import vn.edu.hust.dmhust.modules.housing.domain.Versioned;

public interface RoomTypeWriteRepository {
  Optional<Versioned<RoomType>> findForUpdate(UUID id);

  Optional<RoomType> findForShare(UUID id);

  Optional<CapacityVersion> latestCapacityVersion(UUID roomTypeId);

  boolean nameTaken(String name, UUID exceptId);

  boolean isReferenced(UUID roomTypeId, LocalDate today);

  boolean hasPendingIncoming(UUID roomTypeId, LocalDate today);
}
