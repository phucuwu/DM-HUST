package vn.edu.hust.dmhust.platform.audit;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.util.List;

/**
 * Per-domain {@code UNION ALL} helper for {@link AuditQuery#searchSlice(AuditSearch)} so PostgreSQL
 * merges ordered scans of {@code ix_audit_event_domain_success} instead of choosing a parallel
 * sequential scan.
 */
final class AuditUnionQuery {

  private AuditUnionQuery() {}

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
  static List<AuditSearchView> searchRows(
      EntityManager entityManager, AuditSearch criteria, long offset, int maxResults) {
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
}
