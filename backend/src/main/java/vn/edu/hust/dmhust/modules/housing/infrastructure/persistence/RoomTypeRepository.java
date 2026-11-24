package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.edu.hust.dmhust.modules.housing.domain.entity.CapacityVersionEntity;
import vn.edu.hust.dmhust.modules.housing.domain.entity.RoomTypeEntity;

/** Room types and their capacity versions. No delete method: types are never deleted (BR-RT-27). */
public interface RoomTypeRepository
    extends vn.edu.hust.dmhust.modules.housing.domain.repository.write.RoomTypeWriteRepository,
        Repository<RoomTypeEntity, UUID> {

  Optional<RoomTypeEntity> findById(UUID id);

  /** {@code SELECT ... FOR UPDATE}: edit, capacity revision, deactivation, reactivation. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select t from RoomTypeEntity t where t.id = :id")
  Optional<RoomTypeEntity> findForUpdate(@Param("id") UUID id);

  /** {@code SELECT ... FOR SHARE}: room creation. */
  @Lock(LockModeType.PESSIMISTIC_READ)
  @Query("select t from RoomTypeEntity t where t.id = :id")
  Optional<RoomTypeEntity> findForShare(@Param("id") UUID id);

  /** The latest capacity version (greatest {@code version_number}; ERD v1 §8). */
  @Query(
      "select v from CapacityVersionEntity v where v.roomTypeId = :type"
          + " and v.versionNumber = (select max(w.versionNumber) from CapacityVersionEntity w"
          + " where w.roomTypeId = :type)")
  Optional<CapacityVersionEntity> latestCapacityVersion(@Param("type") UUID roomTypeId);
}
