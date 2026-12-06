package vn.edu.hust.dmhust.platform.audit;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Criteria of an audit-history search (S2-F17 research R-07). {@code domains} is required; every
 * other filter is optional ({@code null}). Only SUCCESS rows are searched.
 *
 * @param from inclusive lower bound of the recorded time
 * @param to exclusive upper bound of the recorded time
 */
public record AuditSearch(
    Set<String> domains,
    String targetType,
    String targetId,
    String eventType,
    UUID actorAccountId,
    UUID correctsEventId,
    Instant from,
    Instant to,
    int page,
    int size) {

  public AuditSearch {
    domains = Set.copyOf(domains);
    if (domains.isEmpty() || !AuditContext.DOMAINS.containsAll(domains)) {
      throw new IllegalArgumentException(
          "domains must be a non-empty subset of " + AuditContext.DOMAINS);
    }
  }

  /** Every entry of {@code domains}, first page. */
  public static AuditSearch in(Set<String> domains, int page, int size) {
    return new AuditSearch(domains, null, null, null, null, null, null, null, page, size);
  }
}
