package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.CancellationRequestEntity;

/** Writes of {@code cancellation_request}. It has no delete method: rows are never deleted. */
public interface CancellationRequestJpaRepository
    extends Repository<CancellationRequestEntity, UUID> {

  CancellationRequestEntity saveAndFlush(CancellationRequestEntity entity);

  Optional<CancellationRequestEntity> findById(UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from CancellationRequestEntity r where r.id = :id")
  Optional<CancellationRequestEntity> findForUpdate(@Param("id") UUID id);
}
