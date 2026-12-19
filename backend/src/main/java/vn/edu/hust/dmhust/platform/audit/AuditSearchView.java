package vn.edu.hust.dmhust.platform.audit;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** One audit row with its business context, as a search returns it. The maps are immutable. */
public record AuditSearchView(
    UUID id,
    Instant occurredAt,
    String domain,
    String eventType,
    UUID actorAccountId,
    String actorRole,
    Instant effectiveAt,
    String targetType,
    String targetId,
    String reason,
    UUID correctsEventId,
    Map<String, Object> oldValues,
    Map<String, Object> newValues) {

  public AuditSearchView {
    oldValues = immutable(oldValues);
    newValues = immutable(newValues);
  }

  /** A read-only view; {@code null} when the row has none. */
  @Override
  public Map<String, Object> oldValues() {
    return oldValues == null ? null : Collections.unmodifiableMap(oldValues);
  }

  /** A read-only view; {@code null} when the row has none. */
  @Override
  public Map<String, Object> newValues() {
    return newValues == null ? null : Collections.unmodifiableMap(newValues);
  }

  private static Map<String, Object> immutable(Map<String, Object> values) {
    return values == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(values));
  }
}
