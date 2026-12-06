package vn.edu.hust.dmhust.platform.audit;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * What one audited action did (data-model.md). {@code actorAccountId} is present exactly when the
 * actor is a {@link ActorType#USER}. The values must never contain a password, hash, token or other
 * secret.
 */
// TRACE: US-S1-F01-005 AC-S1-F01-005-01 AC-S1-F01-005-03
public record AuditEntry(
    ActorType actorType,
    UUID actorAccountId,
    String eventType,
    String targetType,
    String targetId,
    Map<String, Object> oldValues,
    Map<String, Object> newValues,
    AuditContext context) {

  public AuditEntry {
    Objects.requireNonNull(actorType, "actorType");
    if ((actorType == ActorType.USER) != (actorAccountId != null)) {
      throw new IllegalArgumentException(
          "actorAccountId is required for a USER actor and forbidden for " + actorType);
    }
    eventType = required(eventType, "eventType", 100);
    targetType = required(targetType, "targetType", 50);
    targetId = required(targetId, "targetId", 100);
    oldValues = copy(oldValues);
    newValues = copy(newValues);
    context = context == null ? AuditContext.NONE : context;
  }

  /** An entry without business context, as written before S2-F17. */
  public AuditEntry(
      ActorType actorType,
      UUID actorAccountId,
      String eventType,
      String targetType,
      String targetId,
      Map<String, Object> oldValues,
      Map<String, Object> newValues) {
    this(
        actorType,
        actorAccountId,
        eventType,
        targetType,
        targetId,
        oldValues,
        newValues,
        AuditContext.NONE);
  }

  /** The same entry with its business context (S2-F17, record 11 X-5). */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-02
  public AuditEntry withContext(AuditContext context) {
    return new AuditEntry(
        actorType, actorAccountId, eventType, targetType, targetId, oldValues, newValues, context);
  }

  /** An action by a signed-in user. */
  public static AuditEntry byUser(
      UUID actorAccountId,
      String eventType,
      String targetType,
      String targetId,
      Map<String, Object> oldValues,
      Map<String, Object> newValues) {
    return new AuditEntry(
        ActorType.USER, actorAccountId, eventType, targetType, targetId, oldValues, newValues);
  }

  /** An action without a DMS account: {@code SYSTEM}, {@code SEED} or {@code BOOTSTRAP}. */
  public static AuditEntry withoutAccount(
      ActorType actorType,
      String eventType,
      String targetType,
      String targetId,
      Map<String, Object> oldValues,
      Map<String, Object> newValues) {
    return new AuditEntry(actorType, null, eventType, targetType, targetId, oldValues, newValues);
  }

  private static String required(String value, String name, int maxLength) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(name + " is required");
    }
    if (value.length() > maxLength) {
      throw new IllegalArgumentException(name + " is longer than " + maxLength);
    }
    return value;
  }

  private static Map<String, Object> copy(Map<String, Object> values) {
    return values == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(values));
  }
}
