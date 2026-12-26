package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa;

import java.util.UUID;
import org.springframework.data.repository.Repository;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.ResidencyEventEntity;

/** Inserts of {@code residency_event}. The table is append-only. */
public interface ResidencyEventJpaRepository extends Repository<ResidencyEventEntity, UUID> {

  ResidencyEventEntity saveAndFlush(ResidencyEventEntity entity);
}
