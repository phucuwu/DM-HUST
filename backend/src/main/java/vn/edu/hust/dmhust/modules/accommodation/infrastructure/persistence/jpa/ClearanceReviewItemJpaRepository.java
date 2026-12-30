package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.ClearanceReviewItemEntity;

/** Writes of {@code clearance_review_item}. It has no delete method: rows are never deleted. */
public interface ClearanceReviewItemJpaRepository
    extends Repository<ClearanceReviewItemEntity, UUID> {

  ClearanceReviewItemEntity saveAndFlush(ClearanceReviewItemEntity entity);

  Optional<ClearanceReviewItemEntity> findById(UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from ClearanceReviewItemEntity e where e.id = :id")
  Optional<ClearanceReviewItemEntity> findForUpdate(@Param("id") UUID id);

  @Query(
      "select count(e) > 0 from ClearanceReviewItemEntity e where e.clearanceId = :clearance"
          + " and (e.resolvedAt is null or e.financeEventId = :event)")
  boolean existsOpenOrFrom(@Param("clearance") UUID clearanceId, @Param("event") UUID eventId);
}
