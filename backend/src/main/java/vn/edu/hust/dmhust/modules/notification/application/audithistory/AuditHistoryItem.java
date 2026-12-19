package vn.edu.hust.dmhust.modules.notification.application.audithistory;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * One audit entry as an authorized reviewer sees it (AC-S2-F17-008-02). {@code correctsId} and
 * {@code correctedBy} hold only entries the reviewer may see as well.
 */
public record AuditHistoryItem(
    UUID id,
    String domain,
    String eventType,
    UUID actorId,
    String actorRole,
    Instant recordedAt,
    Instant effectiveAt,
    String recordType,
    String recordRef,
    Changes changes,
    String reason,
    UUID correctsId,
    List<UUID> correctedBy) {

  public AuditHistoryItem {
    correctedBy = List.copyOf(correctedBy);
  }

  /** The business values before and after the change; either may be {@code null}. */
  public record Changes(Map<String, Object> before, Map<String, Object> after) {

    public Changes {
      before = copy(before);
      after = copy(after);
    }

    @Override
    public Map<String, Object> before() {
      return before == null ? null : Collections.unmodifiableMap(before);
    }

    @Override
    public Map<String, Object> after() {
      return after == null ? null : Collections.unmodifiableMap(after);
    }

    private static Map<String, Object> copy(Map<String, Object> values) {
      return values == null ? null : new LinkedHashMap<>(values);
    }
  }
}
