package vn.edu.hust.dmhust.platform.audit;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.util.List;

/**
 * The first rows of an audit search over several domains, read domain by domain. {@code
 * ix_audit_event_domain_success} is in search order within one domain only, so with {@code domain
 * IN (...)} PostgreSQL reads and sorts every row of the domains. Taking the newest rows of each
 * domain and merging them in the same statement returns the same rows from the index.
 */
final class NewestAcrossDomains {

  private NewestAcrossDomains() {}

  /**
   * Whether {@code criteria} ask for the first page of several domains, narrowed by time only. Any
   * other filter stays with the query of {@link AuditQuery}: walking each domain newest first until
   * enough rows match is slower than its plan when matches are rare.
   */
  static boolean answers(AuditSearch criteria) {
    return criteria.domains().size() > 1
        && criteria.page() == 0
        && criteria.targetType() == null
        && criteria.targetId() == null
        && criteria.eventType() == null
        && criteria.actorAccountId() == null
        && criteria.correctsEventId() == null;
  }

  /** The newest {@code limit} SUCCESS rows of the domains, in search order. */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-01
  @SuppressWarnings("unchecked")
  static List<AuditSearchView> read(EntityManager entityManager, AuditSearch criteria, int limit) {
    StringBuilder time = new StringBuilder();
    if (criteria.from() != null) {
      time.append(" AND a.occurred_at >= :from");
    }
    if (criteria.to() != null) {
      time.append(" AND a.occurred_at < :to");
    }
    if (criteria.olderThanId() != null) {
      time.append(" AND (a.occurred_at, a.id) < (:olderAt, :olderId)");
    }
    Query rows =
        entityManager
            .createNativeQuery(
                "SELECT e.* FROM unnest(CAST(:domains AS text[])) AS d(name)"
                    + " CROSS JOIN LATERAL ("
                    + "   SELECT a.* FROM audit_event a"
                    + "   WHERE a.outcome = 'SUCCESS' AND a.domain = d.name"
                    + time
                    + "   ORDER BY a.occurred_at DESC, a.id DESC"
                    + "   LIMIT :limit"
                    + " ) e"
                    + " ORDER BY e.occurred_at DESC, e.id DESC"
                    + " LIMIT :limit",
                AuditEventEntity.class)
            .setParameter("domains", criteria.domains().toArray(String[]::new))
            .setParameter("limit", limit);
    if (criteria.from() != null) {
      rows.setParameter("from", criteria.from());
    }
    if (criteria.to() != null) {
      rows.setParameter("to", criteria.to());
    }
    if (criteria.olderThanId() != null) {
      rows.setParameter("olderAt", criteria.olderThanOccurredAt())
          .setParameter("olderId", criteria.olderThanId());
    }
    return ((List<AuditEventEntity>) rows.getResultList()).stream().map(AuditQuery::view).toList();
  }
}
