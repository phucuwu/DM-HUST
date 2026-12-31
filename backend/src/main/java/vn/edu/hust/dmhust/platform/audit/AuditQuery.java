package vn.edu.hust.dmhust.platform.audit;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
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
      oldValues =
          oldValues == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(oldValues));
      newValues =
          newValues == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(newValues));
    }
  }

  /** The record an audit row names: its {@code target_type} and {@code target_id}. */
  public record AuditTarget(String targetType, String targetId) {}

  /** A lightweight reference to a correcting audit row, without JSONB payloads. */
  public record AuditCorrectionRef(UUID correctsEventId, UUID id, String domain) {}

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
    PageRequest request = searchRequest(criteria);
    String where = whereClause(criteria);
    List<AuditSearchView> views = searchRows(criteria, where, request, criteria.size());
    Long total =
        bind(
                entityManager.createQuery(
                    "SELECT count(e) FROM AuditEventEntity e" + where, Long.class),
                criteria)
            .getSingleResult();
    return new PageImpl<>(views, request, total == null ? 0 : total);
  }

  /**
   * As {@link #search(AuditSearch)}, without running a {@code count(*)} query. Fetches {@code size
   * + 1} rows to report {@link Slice#hasNext()}. Multi-domain queries without a selective
   * single-row index predicate run as a per-domain {@code UNION ALL} so PostgreSQL merges
   * per-domain scans of {@code ix_audit_event_domain_success} instead of choosing a parallel
   * sequential scan.
   */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-01 AC-S2-F17-008-04
  @Transactional(readOnly = true)
  public Slice<AuditSearchView> searchSlice(AuditSearch criteria) {
    PageRequest request = searchRequest(criteria);
    int maxResults = criteria.size() + 1;
    List<AuditSearchView> fetched =
        usesPerDomainUnion(criteria)
            ? searchRowsPerDomainUnion(criteria, request.getOffset(), maxResults)
            : searchRows(criteria, whereClause(criteria), request, maxResults);
    boolean hasNext = fetched.size() > criteria.size();
    List<AuditSearchView> content = hasNext ? fetched.subList(0, criteria.size()) : fetched;
    return new SliceImpl<>(content, request, hasNext);
  }

  /**
   * Lightweight SUCCESS rows in {@code domains} correcting any of {@code originalIds}, ordered
   * newest first ({@code occurredAt DESC, id DESC}) within each original, capped at {@code
   * limitPerOriginal} per original. Loads no JSONB payloads and runs no {@code count(*)} query.
   */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-02
  @Transactional(readOnly = true)
  @SuppressWarnings("unchecked")
  public Map<UUID, List<AuditCorrectionRef>> correctionsFor(
      Set<String> domains, Collection<UUID> originalIds, int limitPerOriginal) {
    if (limitPerOriginal < 1 || limitPerOriginal > PageQuery.MAX_SIZE) {
      throw new IllegalArgumentException(
          "limitPerOriginal must be between 1 and " + PageQuery.MAX_SIZE);
    }
    if (domains.isEmpty() || originalIds.isEmpty()) {
      return Map.of();
    }
    if (!AuditContext.DOMAINS.containsAll(domains)) {
      throw new IllegalArgumentException(
          "domains must be a non-empty subset of " + AuditContext.DOMAINS);
    }
    List<UUID> uniqueIds = List.copyOf(new LinkedHashSet<>(originalIds));
    List<Object[]> rows =
        entityManager
            .createNativeQuery(
                "SELECT o.id AS corrects_event_id, c.id, c.domain"
                    + " FROM unnest(CAST(:ids AS uuid[])) AS o(id)"
                    + " CROSS JOIN LATERAL ("
                    + "   SELECT e.id, e.domain, e.occurred_at FROM audit_event e"
                    + "   WHERE e.outcome = :success AND e.domain IN (:domains)"
                    + "     AND e.corrects_event_id = o.id"
                    + "   ORDER BY e.occurred_at DESC, e.id DESC"
                    + "   LIMIT :limit"
                    + " ) c"
                    + " ORDER BY o.id, c.occurred_at DESC, c.id DESC")
            .setParameter("ids", uniqueIds.toArray(UUID[]::new))
            .setParameter("success", AuditOutcome.SUCCESS.name())
            .setParameter("domains", Set.copyOf(domains))
            .setParameter("limit", limitPerOriginal)
            .getResultList();
    if (rows.isEmpty()) {
      return Map.of();
    }
    Map<UUID, List<AuditCorrectionRef>> grouped = new LinkedHashMap<>();
    for (Object[] row : rows) {
      UUID originalId = (UUID) row[0];
      UUID id = (UUID) row[1];
      String domain = (String) row[2];
      grouped
          .computeIfAbsent(originalId, ignored -> new ArrayList<>())
          .add(new AuditCorrectionRef(originalId, id, domain));
    }
    Map<UUID, List<AuditCorrectionRef>> result = new LinkedHashMap<>();
    grouped.forEach((k, v) -> result.put(k, List.copyOf(v)));
    return Collections.unmodifiableMap(result);
  }

  /**
   * Whether any SUCCESS row exists in {@code domain} for {@code targetType}/{@code targetId} with
   * one of {@code eventTypes}. Loads no JSONB payloads and runs no {@code count(*)} query.
   */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-06
  @Transactional(readOnly = true)
  public boolean exists(String domain, String targetType, String targetId, Set<String> eventTypes) {
    if (domain == null || !AuditContext.DOMAINS.contains(domain)) {
      throw new IllegalArgumentException("domain must be one of " + AuditContext.DOMAINS);
    }
    if (eventTypes.isEmpty()) {
      return false;
    }
    return !entityManager
        .createQuery(
            "SELECT 1 FROM AuditEventEntity e WHERE e.outcome = :success"
                + " AND e.domain = :domain AND e.targetType = :targetType"
                + " AND e.targetId = :targetId AND e.eventType IN :eventTypes",
            Integer.class)
        .setParameter("success", AuditOutcome.SUCCESS)
        .setParameter("domain", domain)
        .setParameter("targetType", targetType)
        .setParameter("targetId", targetId)
        .setParameter("eventTypes", Set.copyOf(eventTypes))
        .setMaxResults(1)
        .getResultList()
        .isEmpty();
  }

  private static PageRequest searchRequest(AuditSearch criteria) {
    if (criteria.page() < 0) {
      throw new IllegalArgumentException("page must be >= 0");
    }
    if (criteria.size() < 1 || criteria.size() > PageQuery.MAX_SIZE) {
      throw new IllegalArgumentException("size must be between 1 and " + PageQuery.MAX_SIZE);
    }
    return PageRequest.of(criteria.page(), criteria.size());
  }

  private static String whereClause(AuditSearch criteria) {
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
    return where.toString();
  }

  static boolean usesPerDomainUnion(AuditSearch criteria) {
    return criteria.domains().size() > 1
        && criteria.actorAccountId() == null
        && criteria.correctsEventId() == null
        && !(criteria.targetType() != null && criteria.targetId() != null);
  }

  private static String nativeBranchFilters(AuditSearch criteria) {
    StringBuilder filters = new StringBuilder();
    if (criteria.targetType() != null) {
      filters.append(" AND e.target_type = :targetType");
    }
    if (criteria.targetId() != null) {
      filters.append(" AND e.target_id = :targetId");
    }
    if (criteria.eventType() != null) {
      filters.append(" AND e.event_type = :eventType");
    }
    if (criteria.from() != null) {
      filters.append(" AND e.occurred_at >= :from");
    }
    if (criteria.to() != null) {
      filters.append(" AND e.occurred_at < :to");
    }
    if (criteria.olderThanId() != null) {
      filters.append(
          " AND (e.occurred_at < :olderAt OR (e.occurred_at = :olderAt AND e.id < :olderId))");
    }
    return filters.toString();
  }

  private static void bindNativeBranchFilters(Query query, AuditSearch criteria) {
    if (criteria.targetType() != null) {
      query.setParameter("targetType", criteria.targetType());
    }
    if (criteria.targetId() != null) {
      query.setParameter("targetId", criteria.targetId());
    }
    if (criteria.eventType() != null) {
      query.setParameter("eventType", criteria.eventType());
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
  }

  @SuppressWarnings("unchecked")
  private List<AuditSearchView> searchRowsPerDomainUnion(
      AuditSearch criteria, long offset, int maxResults) {
    List<String> sortedDomains = criteria.domains().stream().sorted().toList();
    String filters = nativeBranchFilters(criteria);
    StringBuilder sql = new StringBuilder();
    for (int i = 0; i < sortedDomains.size(); i++) {
      if (i > 0) {
        sql.append(" UNION ALL ");
      }
      sql.append("(SELECT e.* FROM audit_event e WHERE e.outcome = :success AND e.domain = :domain")
          .append(i)
          .append(filters)
          .append(" ORDER BY e.occurred_at DESC, e.id DESC LIMIT :branchLimit)");
    }
    sql.append(" ORDER BY occurred_at DESC, id DESC OFFSET :offset LIMIT :limit");
    Query query = entityManager.createNativeQuery(sql.toString(), AuditEventEntity.class);
    query.setParameter("success", AuditOutcome.SUCCESS.name());
    for (int i = 0; i < sortedDomains.size(); i++) {
      query.setParameter("domain" + i, sortedDomains.get(i));
    }
    bindNativeBranchFilters(query, criteria);
    query
        .setParameter("branchLimit", offset + maxResults)
        .setParameter("offset", offset)
        .setParameter("limit", maxResults);
    List<AuditEventEntity> rows = query.getResultList();
    return rows.stream().map(AuditQuery::view).toList();
  }

  private List<AuditSearchView> searchRows(
      AuditSearch criteria, String where, PageRequest request, int maxResults) {
    TypedQuery<AuditEventEntity> rows =
        bind(
            entityManager.createQuery(
                "SELECT e FROM AuditEventEntity e"
                    + where
                    + " ORDER BY e.occurredAt DESC, e.id DESC",
                AuditEventEntity.class),
            criteria);
    return rows
        .setFirstResult((int) Math.min(Integer.MAX_VALUE, request.getOffset()))
        .setMaxResults(maxResults)
        .getResultList()
        .stream()
        .map(AuditQuery::view)
        .toList();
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
