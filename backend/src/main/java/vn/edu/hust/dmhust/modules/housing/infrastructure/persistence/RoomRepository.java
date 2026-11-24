package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.edu.hust.dmhust.modules.housing.domain.entity.RoomEntity;

/** Rooms. No delete method: rooms are never deleted (BR-RM-13). */
public interface RoomRepository
    extends vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomWriteRepository,
        Repository<RoomEntity, UUID> {

  Optional<RoomEntity> findById(UUID id);

  /** {@code SELECT ... FOR UPDATE}: number update and status change. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from RoomEntity r where r.id = :id")
  Optional<RoomEntity> findForUpdate(@Param("id") UUID id);

  /** The building of a room, without a lock: it never changes (BR-RM-35). */
  @Query("select r.buildingId from RoomEntity r where r.id = :id")
  Optional<UUID> buildingOf(@Param("id") UUID id);
}
