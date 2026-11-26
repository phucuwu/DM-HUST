package vn.edu.hust.dmhust.modules.student.infrastructure.persistence.jpa;

import java.util.UUID;
import org.springframework.data.repository.Repository;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestStatus;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.entity.ProfileCorrectionRequestEntity;

/**
 * Spring Data repository for {@link ProfileCorrectionRequestEntity}; declares no delete methods.
 */
public interface ProfileCorrectionRequestJpaRepository
    extends Repository<ProfileCorrectionRequestEntity, UUID> {

  long countByAccountId(UUID accountId);

  long countByStatus(CorrectionRequestStatus status);
}
