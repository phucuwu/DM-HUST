package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.ResidencyStayEntity;

/** Writes of {@code residency_stay}. It has no delete method: rows are never deleted. */
public interface ResidencyStayJpaRepository extends Repository<ResidencyStayEntity, UUID> {

  ResidencyStayEntity saveAndFlush(ResidencyStayEntity entity);

  Optional<ResidencyStayEntity> findById(UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from ResidencyStayEntity e where e.id = :id")
  Optional<ResidencyStayEntity> findForUpdate(@Param("id") UUID id);
}
