package vn.edu.hust.dmhust.modules.application.infrastructure.persistence.jpa;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.hust.dmhust.modules.application.infrastructure.persistence.entity.IntakeEntity;

/** Intakes. A published intake is never deleted (data-model.md), so no delete is used. */
public interface IntakeJpaRepository extends JpaRepository<IntakeEntity, UUID> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select i from IntakeEntity i where i.id = :id")
  Optional<IntakeEntity> findForUpdate(@Param("id") UUID id);

  @Lock(LockModeType.PESSIMISTIC_READ)
  @Query("select i from IntakeEntity i where i.id = :id")
  Optional<IntakeEntity> findForShare(@Param("id") UUID id);
}
