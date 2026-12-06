package vn.edu.hust.dmhust.modules.notification.application.audithistory;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One audit entry as an authorized reviewer sees it (AC-S2-F17-008-02). */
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
    Map<String, Object> before,
    Map<String, Object> after,
    String reason,
    UUID correctsId,
    List<UUID> correctedBy) {

  public AuditHistoryItem {
    before = before == null ? null : new LinkedHashMap<>(before);
    after = after == null ? null : new LinkedHashMap<>(after);
    correctedBy = List.copyOf(correctedBy);
  }

  @Override
  public Map<String, Object> before() {
    return before == null ? null : Collections.unmodifiableMap(before);
  }

  @Override
  public Map<String, Object> after() {
    return after == null ? null : Collections.unmodifiableMap(after);
  }
}
