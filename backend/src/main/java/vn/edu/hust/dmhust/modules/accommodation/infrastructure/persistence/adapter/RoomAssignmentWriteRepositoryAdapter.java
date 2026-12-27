package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import jakarta.persistence.PersistenceException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.domain.AccommodationError;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationSkip;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.RoomAssignmentWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.AllocationSkipEntity;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.RoomAssignmentEntity;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa.AllocationSkipJpaRepository;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa.RoomAssignmentJpaRepository;

@Repository
public class RoomAssignmentWriteRepositoryAdapter implements RoomAssignmentWriteRepository {

  /** The second guards behind the application claim and the per-student key. */
  private static final Map<String, AccommodationError> GUARDS =
      Map.of(
          "ex_room_assignment_student_overlap", AccommodationError.STUDENT_ASSIGNMENT_OVERLAP,
          "uq_room_assignment_application", AccommodationError.APPLICATION_ALREADY_ALLOCATED);

  private final RoomAssignmentJpaRepository jpa;
  private final AllocationSkipJpaRepository skipRows;

  public RoomAssignmentWriteRepositoryAdapter(
      RoomAssignmentJpaRepository jpa, AllocationSkipJpaRepository skipRows) {
    this.jpa = jpa;
    this.skipRows = skipRows;
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-01 AC-S2-F14-001-09
  @Override
  public long create(RoomAssignment assignment, UUID actor, Instant now) {
    try {
      return jpa.saveAndFlush(RoomAssignmentEntity.created(assignment, actor, now)).getVersion();
    } catch (DataIntegrityViolationException | PersistenceException failure) {
      throw translate(failure);
    }
  }

  @Override
  public Optional<RoomAssignment> lockById(UUID id) {
    return jpa.findForUpdate(id).map(RoomAssignmentEntity::toDomain);
  }

  // TRACE: US-S2-F14-003 AC-S2-F14-003-01 AC-S2-F14-003-02
  @Override
  public void update(RoomAssignment assignment, UUID actor, Instant now) {
    RoomAssignmentEntity entity =
        jpa.findById(assignment.id())
            .orElseThrow(() -> new IllegalStateException("assignment vanished"));
    entity.apply(assignment, actor, now);
    try {
      jpa.saveAndFlush(entity);
    } catch (DataIntegrityViolationException | PersistenceException failure) {
      throw translate(failure);
    }
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-02
  @Override
  public void recordSkips(UUID assignmentId, List<AllocationSkip> skips) {
    skipRows.saveAllAndFlush(
        skips.stream()
            .map(skip -> new AllocationSkipEntity(UUID.randomUUID(), assignmentId, skip))
            .toList());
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
