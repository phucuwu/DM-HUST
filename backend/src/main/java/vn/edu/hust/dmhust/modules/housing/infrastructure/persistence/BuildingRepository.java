package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.hust.dmhust.modules.housing.domain.entity.BuildingEntity;
import vn.edu.hust.dmhust.platform.persistence.softdelete.SoftDeleteRepository;

/**
 * Buildings, without any delete method (DEC §4.8). Both lock finders apply the soft-delete filter,
 * so a deleted building is never found (research R4).
 */
public interface BuildingRepository
    extends vn.edu.hust.dmhust.modules.housing.domain.repository.write.BuildingWriteRepository,
        SoftDeleteRepository<BuildingEntity, UUID> {

  /** {@code SELECT ... FOR UPDATE}: edit, deactivate, reactivate, delete. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select b from BuildingEntity b where b.id = :id")
  Optional<BuildingEntity> findForUpdate(@Param("id") UUID id);

  /** {@code SELECT ... FOR SHARE}: room creation and room status changes. */
  @Lock(LockModeType.PESSIMISTIC_READ)
  @Query("select b from BuildingEntity b where b.id = :id")
  Optional<BuildingEntity> findForShare(@Param("id") UUID id);
}
