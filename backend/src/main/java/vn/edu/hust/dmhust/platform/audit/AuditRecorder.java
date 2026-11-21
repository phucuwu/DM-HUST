package vn.edu.hust.dmhust.platform.audit;

import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes audit rows (research R9). A success is recorded inside the business transaction, so it
 * commits or rolls back with the change (AC-S1-F01-005-01). Calling {@link #record} without a
 * transaction is an error. Rejections go through {@link AuditedOperations}.
 */
// TRACE: US-S1-F01-005 AC-S1-F01-005-01
@Component
public class AuditRecorder {

  private final EntityManager entityManager;
  private final Clock clock;

  public AuditRecorder(EntityManager entityManager, Clock clock) {
    this.entityManager = entityManager;
    this.clock = clock;
  }

  /** Records a successful action in the caller's transaction, which must exist. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void record(AuditEntry entry) {
    entityManager.persist(AuditEventEntity.success(UUID.randomUUID(), clock.instant(), entry));
  }

  /** Records a rejection; {@link AuditedOperations} calls it in a fresh transaction only. */
  @Transactional(propagation = Propagation.MANDATORY)
  void recordRejected(AuditEntry entry, String reason) {
    entityManager.persist(
        AuditEventEntity.rejected(UUID.randomUUID(), clock.instant(), entry, reason));
  }
}
