package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.ClearanceEntity;

/** Writes of {@code clearance}. It has no delete method: rows are never deleted. */
public interface ClearanceJpaRepository extends Repository<ClearanceEntity, UUID> {

  ClearanceEntity saveAndFlush(ClearanceEntity entity);

  Optional<ClearanceEntity> findById(UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from ClearanceEntity e where e.id = :id")
  Optional<ClearanceEntity> findForUpdate(@Param("id") UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      "select e from ClearanceEntity e where e.stayId = :stay and e.status <>"
          + " vn.edu.hust.dmhust.modules.accommodation.domain.Clearance.Status.VOID")
  Optional<ClearanceEntity> findCurrentForUpdate(@Param("stay") UUID stayId);
}
