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
  @Query(
      "select e from ResidencyEventEntity e where e.assignmentId = :assignment"
          + " or e.targetEventId in (select m.id from ResidencyEventEntity m"
          + " where m.assignmentId = :assignment)"
          + " or e.targetEventId in (select m.linkedEventId from ResidencyEventEntity m"
          + " where m.assignmentId = :assignment)"
          + " order by e.recordedAt, e.stayRevision nulls first, e.id")
  List<ResidencyEventEntity> historyOf(@Param("assignment") UUID assignmentId);
}
