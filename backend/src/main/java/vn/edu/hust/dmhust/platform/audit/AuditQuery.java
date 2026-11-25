package vn.edu.hust.dmhust.platform.audit;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.platform.web.PageQuery;

/**
 * Reads successful audit rows of one target (S1-F03 research R7), for pages such as a student's own
 * change history. Only the event types the caller names are returned, newest first. The actor's
 * account id is never part of the result: a reader learns what changed and when, and the event's
 * own values say by which role, never by whom.
 */
// TRACE: US-S1-F03-009 AC-S1-F03-009-01 AC-S1-F03-009-02 AC-S1-F03-009-03
@Component
public class AuditQuery {

  /** One audit row as a reader may see it. The value maps are immutable and may be null. */
  public record AuditView(
      Instant occurredAt,
      String eventType,
      Map<String, Object> oldValues,
      Map<String, Object> newValues) {
    public AuditView {
      oldValues = immutable(oldValues);
      newValues = immutable(newValues);
    }

    private static Map<String, Object> immutable(Map<String, Object> values) {
      return values == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }
  }

  private final EntityManager entityManager;

  public AuditQuery(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  /** The SUCCESS rows of the target with one of {@code eventTypes}, newest first. */
  // TRACE: US-S1-F03-009 AC-S1-F03-009-01 AC-S1-F03-009-03
  @Transactional(readOnly = true)
  public Page<AuditView> forTarget(
      String targetType, String targetId, Set<String> eventTypes, int page, int size) {
    if (page < 0) {
      throw new IllegalArgumentException("page must be >= 0");
    }
    if (size < 1 || size > PageQuery.MAX_SIZE) {
      throw new IllegalArgumentException("size must be between 1 and " + PageQuery.MAX_SIZE);
    }
    PageRequest request = PageRequest.of(page, size);
    if (eventTypes.isEmpty()) {
      return new PageImpl<>(List.of(), request, 0);
    }
    List<AuditView> rows =
        entityManager
            .createQuery(
                "SELECT e FROM AuditEventEntity e WHERE e.targetType = :type AND e.targetId = :id"
                    + " AND e.eventType IN :events AND e.outcome = :success"
                    + " ORDER BY e.occurredAt DESC, e.id DESC",
                AuditEventEntity.class)
            .setParameter("type", targetType)
            .setParameter("id", targetId)
            .setParameter("events", eventTypes)
            .setParameter("success", AuditOutcome.SUCCESS)
            .setFirstResult((int) Math.min(Integer.MAX_VALUE, request.getOffset()))
            .setMaxResults(size)
            .getResultList()
            .stream()
            .map(e ->
                new AuditView(
                    e.getOccurredAt(), e.getEventType(), e.getOldValues(), e.getNewValues()))
            .toList();
    Long total =
        entityManager
            .createQuery(
                "SELECT count(e) FROM AuditEventEntity e WHERE e.targetType = :type"
                    + " AND e.targetId = :id AND e.eventType IN :events AND e.outcome = :success",
                Long.class)
            .setParameter("type", targetType)
            .setParameter("id", targetId)
            .setParameter("events", eventTypes)
            .setParameter("success", AuditOutcome.SUCCESS)
            .getSingleResult();
    return new PageImpl<>(rows, request, total == null ? 0 : total);
  }

  /** When the latest SUCCESS row of the target with one of {@code eventTypes} occurred. */
  // TRACE: US-S1-F03-010 AC-S1-F03-010-01
  @Transactional(readOnly = true)
  public Optional<Instant> latest(String targetType, String targetId, Set<String> eventTypes) {
    if (eventTypes.isEmpty()) {
      return Optional.empty();
    }
    return Optional.ofNullable(
        entityManager
            .createQuery(
                "SELECT max(e.occurredAt) FROM AuditEventEntity e WHERE e.targetType = :type"
                    + " AND e.targetId = :id AND e.eventType IN :events AND e.outcome = :success",
                Instant.class)
            .setParameter("type", targetType)
            .setParameter("id", targetId)
            .setParameter("events", eventTypes)
            .setParameter("success", AuditOutcome.SUCCESS)
            .getSingleResult());
  }
}
