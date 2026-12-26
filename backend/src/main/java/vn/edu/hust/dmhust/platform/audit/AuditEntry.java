package vn.edu.hust.dmhust.platform.audit;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * What one audited action did (data-model.md). {@code actorAccountId} is present exactly when the
 * actor is a {@link ActorType#USER}. The values must never contain a password, hash, token or other
 * secret. {@code reason} is the operator's reason when the operation requires one (S2-F12 contract
 * C-11, research R-16): at most 1000 code points (raised from 500 for Finance's reasons, PR #160),
 * blank as none. {@code context} is the business context of S2-F17 (record 11 X-5); {@link
 * AuditContext#NONE} when absent.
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
    String reason,
    AuditContext context) {

  /** The longest reason an entry carries. */
  public static final int MAX_REASON = 1000;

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
    reason = reason == null || reason.isBlank() ? null : reason.strip();
    // Code points, as the handlers that accept a reason count them (Codex, PR #155).
    if (reason != null && reason.codePointCount(0, reason.length()) > MAX_REASON) {
      throw new IllegalArgumentException("reason is longer than " + MAX_REASON);
    }
    context = context == null ? AuditContext.NONE : context;
  }

  /** An entry without a reason or business context, as every Sprint 1 operation records. */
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
        null,
        AuditContext.NONE);
  }

  /** This entry with the operator's reason (C-11). */
  // TRACE: US-S2-F12-003 AC-S2-F12-003-01 AC-S2-F12-012-02
  public AuditEntry withReason(String operatorReason) {
    return new AuditEntry(
        actorType,
        actorAccountId,
        eventType,
        targetType,
        targetId,
        oldValues,
        newValues,
        operatorReason,
        context);
  }

  /** The same entry with its business context (S2-F17, record 11 X-5). */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-02
  public AuditEntry withContext(AuditContext businessContext) {
    return new AuditEntry(
        actorType,
        actorAccountId,
        eventType,
        targetType,
        targetId,
        oldValues,
        newValues,
        reason,
        businessContext);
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
