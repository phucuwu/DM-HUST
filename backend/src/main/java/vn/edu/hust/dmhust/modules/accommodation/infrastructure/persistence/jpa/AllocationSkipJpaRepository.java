package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa;

import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.AllocationSkipEntity;

/** Inserts of {@code allocation_skip}. The table is append-only. */
public interface AllocationSkipJpaRepository extends Repository<AllocationSkipEntity, UUID> {

  List<AllocationSkipEntity> saveAllAndFlush(Iterable<AllocationSkipEntity> entities);
}
