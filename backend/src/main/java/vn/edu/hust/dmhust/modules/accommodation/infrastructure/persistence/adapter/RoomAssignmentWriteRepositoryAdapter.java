package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.domain.AccommodationError;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationSkip;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.RoomAssignmentWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.AllocationSkipEntity;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.RoomAssignmentEntity;

@Repository
public class RoomAssignmentWriteRepositoryAdapter implements RoomAssignmentWriteRepository {

  /** The second guards behind the application claim and the per-student key. */
  private static final Map<String, AccommodationError> GUARDS =
      Map.of(
          "ex_room_assignment_student_overlap", AccommodationError.STUDENT_ASSIGNMENT_OVERLAP,
          "uq_room_assignment_application", AccommodationError.APPLICATION_ALREADY_ALLOCATED);

  private final EntityManager entityManager;

  public RoomAssignmentWriteRepositoryAdapter(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-01 AC-S2-F14-001-09
  @Override
  public long create(RoomAssignment assignment, UUID actor, Instant now) {
    RoomAssignmentEntity entity = RoomAssignmentEntity.created(assignment, actor, now);
    try {
      entityManager.persist(entity);
      entityManager.flush();
    } catch (DataIntegrityViolationException | PersistenceException failure) {
      throw translate(failure);
    }
    return entity.getVersion();
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-02
  @Override
  public void recordSkips(UUID assignmentId, List<AllocationSkip> skips) {
    skips.forEach(skip ->
        entityManager.persist(new AllocationSkipEntity(UUID.randomUUID(), assignmentId, skip)));
    entityManager.flush();
  }

  /**
   * PostgreSQL names the violated constraint, quoted, in its message. The driver is a runtime
   * dependency only, so its exception type is not used (as in the housing module).
   */
  private static RuntimeException translate(RuntimeException failure) {
    for (Throwable t = failure; t != null; t = t.getCause()) {
      String message = t.getMessage();
      if (message == null) {
        continue;
      }
      for (Map.Entry<String, AccommodationError> guard : GUARDS.entrySet()) {
        if (message.contains("\"" + guard.getKey() + "\"")) {
          return guard.getValue().exception();
        }
      }
    }
    return failure;
  }
}
