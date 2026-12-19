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
 * @param olderThanOccurredAt with {@code olderThanId}, a keyset boundary: only rows after it in the
 *     search order (recorded earlier, or at the same time with a smaller id) are returned
 * @param olderThanId the id of the boundary row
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
    Instant olderThanOccurredAt,
    UUID olderThanId,
    int page,
    int size) {

  /** Criteria without a keyset boundary. */
  public AuditSearch(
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
    this(
        domains,
        targetType,
        targetId,
        eventType,
        actorAccountId,
        correctsEventId,
        from,
        to,
        null,
        null,
        page,
        size);
  }

  public AuditSearch {
    if ((olderThanOccurredAt == null) != (olderThanId == null)) {
      throw new IllegalArgumentException("a keyset boundary needs both its time and its id");
    }
    domains = Set.copyOf(domains);
    if (domains.isEmpty() || !AuditContext.DOMAINS.containsAll(domains)) {
      throw new IllegalArgumentException(
          "domains must be a non-empty subset of " + AuditContext.DOMAINS);
    }
  }

  /**
   * The same criteria continuing after the row recorded at {@code occurredAt} with {@code id}, in
   * the search order (S2-F17 audit-history cursor).
   */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-01
  public AuditSearch olderThan(Instant occurredAt, UUID id) {
    return new AuditSearch(
        domains,
        targetType,
        targetId,
        eventType,
        actorAccountId,
        correctsEventId,
        from,
        to,
        occurredAt,
        id,
        page,
        size);
  }

  /** Every entry of {@code domains}, first page. */
  public static AuditSearch in(Set<String> domains, int page, int size) {
    return new AuditSearch(domains, null, null, null, null, null, null, null, page, size);
  }
}
