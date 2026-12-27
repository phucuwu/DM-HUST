package vn.edu.hust.dmhust.platform.audit;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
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

  /** The record an audit row names: its {@code target_type} and {@code target_id}. */
  public record AuditTarget(String targetType, String targetId) {}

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

  /**
   * SUCCESS rows of the given domains matching every non-null filter, newest first, id as
   * tie-breaker (S2-F17 research R-07). With a keyset boundary, only rows after it in that order.
   */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-01 AC-S2-F17-008-02
  @Transactional(readOnly = true)
  public Page<AuditSearchView> search(AuditSearch criteria) {
    if (criteria.page() < 0) {
      throw new IllegalArgumentException("page must be >= 0");
    }
    if (criteria.size() < 1 || criteria.size() > PageQuery.MAX_SIZE) {
      throw new IllegalArgumentException("size must be between 1 and " + PageQuery.MAX_SIZE);
    }
    StringBuilder where = new StringBuilder(" WHERE e.outcome = :success AND e.domain IN :domains");
    if (criteria.targetType() != null) {
      where.append(" AND e.targetType = :targetType");
    }
    if (criteria.targetId() != null) {
      where.append(" AND e.targetId = :targetId");
    }
    if (criteria.eventType() != null) {
      where.append(" AND e.eventType = :eventType");
    }
    if (criteria.actorAccountId() != null) {
      where.append(" AND e.actorAccountId = :actor");
    }
    if (criteria.correctsEventId() != null) {
      where.append(" AND e.correctsEventId = :corrects");
    }
    if (criteria.from() != null) {
      where.append(" AND e.occurredAt >= :from");
    }
    if (criteria.to() != null) {
      where.append(" AND e.occurredAt < :to");
    }
    if (criteria.olderThanId() != null) {
      where.append(
          " AND (e.occurredAt < :olderAt OR (e.occurredAt = :olderAt AND e.id < :olderId))");
    }
    PageRequest request = PageRequest.of(criteria.page(), criteria.size());
    TypedQuery<AuditEventEntity> rows =
        bind(
            entityManager.createQuery(
                "SELECT e FROM AuditEventEntity e"
                    + where
                    + " ORDER BY e.occurredAt DESC, e.id DESC",
                AuditEventEntity.class),
            criteria);
    List<AuditSearchView> views =
        rows
            .setFirstResult((int) Math.min(Integer.MAX_VALUE, request.getOffset()))
            .setMaxResults(criteria.size())
            .getResultList()
            .stream()
            .map(AuditQuery::view)
            .toList();
    Long total =
        bind(
                entityManager.createQuery(
                    "SELECT count(e) FROM AuditEventEntity e" + where, Long.class),
                criteria)
            .getSingleResult();
    return new PageImpl<>(views, request, total == null ? 0 : total);
  }

  /**
   * The target of each row of {@code domain} among {@code ids}, whatever its outcome, so a source
   * process can answer a scope check for its own entries (S2-F17 contract N-05). Ids of another
   * domain, or of no row, are absent. An empty collection answers an empty map without a query.
   */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-04
  @Transactional(readOnly = true)
  public Map<UUID, AuditTarget> targetsOf(String domain, Collection<UUID> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    Map<UUID, AuditTarget> targets = new LinkedHashMap<>();
    for (Object[] row :
        entityManager
            .createQuery(
                "SELECT e.id, e.targetType, e.targetId FROM AuditEventEntity e"
                    + " WHERE e.domain = :domain AND e.id IN :ids",
                Object[].class)
            .setParameter("domain", domain)
            .setParameter("ids", Set.copyOf(ids))
            .getResultList()) {
      targets.put((UUID) row[0], new AuditTarget((String) row[1], (String) row[2]));
    }
    return Collections.unmodifiableMap(targets);
  }

  private static <T> TypedQuery<T> bind(TypedQuery<T> query, AuditSearch criteria) {
    query.setParameter("success", AuditOutcome.SUCCESS).setParameter("domains", criteria.domains());
    if (criteria.targetType() != null) {
      query.setParameter("targetType", criteria.targetType());
    }
    if (criteria.targetId() != null) {
      query.setParameter("targetId", criteria.targetId());
    }
    if (criteria.eventType() != null) {
      query.setParameter("eventType", criteria.eventType());
    }
    if (criteria.actorAccountId() != null) {
      query.setParameter("actor", criteria.actorAccountId());
    }
    if (criteria.correctsEventId() != null) {
      query.setParameter("corrects", criteria.correctsEventId());
    }
    if (criteria.from() != null) {
      query.setParameter("from", criteria.from());
    }
    if (criteria.to() != null) {
      query.setParameter("to", criteria.to());
    }
    if (criteria.olderThanId() != null) {
      query
          .setParameter("olderAt", criteria.olderThanOccurredAt())
          .setParameter("olderId", criteria.olderThanId());
    }
    return query;
  }

  private static AuditSearchView view(AuditEventEntity e) {
    return new AuditSearchView(
        e.getId(),
        e.getOccurredAt(),
        e.getDomain(),
        e.getEventType(),
        e.getActorAccountId(),
        e.getActorRole(),
        e.getEffectiveAt(),
        e.getTargetType(),
        e.getTargetId(),
        e.getReason(),
        e.getCorrectsEventId(),
        e.getOldValues(),
        e.getNewValues());
  }
}
