package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.ResidencyEventEntity;

/** Inserts and reads of {@code residency_event}. The table is append-only. */
public interface ResidencyEventJpaRepository extends Repository<ResidencyEventEntity, UUID> {

  ResidencyEventEntity saveAndFlush(ResidencyEventEntity entity);

  Optional<ResidencyEventEntity> findById(UUID id);

  /** The assignment's own events, and those about a move it is one side of. */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-01
  @Query(
      value =
          "SELECT e.* FROM residency_event e WHERE e.assignment_id = :assignment"
              + " UNION"
              + " SELECT e.* FROM residency_event e"
              + " JOIN residency_event m ON e.target_event_id = m.id"
              + " WHERE m.assignment_id = :assignment"
              + " UNION"
              + " SELECT e.* FROM residency_event e"
              + " JOIN residency_event m ON e.target_event_id = m.linked_event_id"
              + " WHERE m.assignment_id = :assignment AND m.linked_event_id IS NOT NULL"
              + " ORDER BY recorded_at, stay_revision NULLS FIRST, id",
      nativeQuery = true)
  List<ResidencyEventEntity> historyOf(@Param("assignment") UUID assignmentId);
}
