package vn.edu.hust.dmhust.modules.identity.application.audit;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;

/**
 * Identity's audit events (US-S1-F02-009; data-model.md): the event types, and a writer over the
 * S1-F01 {@link AuditRecorder} that drops every value whose name looks like a secret ({@code
 * password}, {@code hash}, {@code token}, {@code secret}, in any case and at any depth) before it
 * is stored. Use cases never put a secret in an entry; this is the second line of defence.
 */
// TRACE: US-S1-F02-009 AC-S1-F02-009-01 AC-S1-F02-009-02 BR-AUTH-96
@Component
public class IdentityAuditEvents {

  public static final String ACCOUNT_REGISTERED = "ACCOUNT_REGISTERED";
  public static final String LOGIN_LOCKED = "LOGIN_LOCKED";
  public static final String PASSWORD_CHANGED = "PASSWORD_CHANGED";
  public static final String PASSWORD_RESET = "PASSWORD_RESET";
  public static final String SESSIONS_REVOKED = "SESSIONS_REVOKED";
  public static final String BOOTSTRAP_COMPLETED = "BOOTSTRAP_COMPLETED";
  public static final String BOOTSTRAP_REJECTED = "BOOTSTRAP_REJECTED";
  public static final String ACCOUNT_SEEDED = "ACCOUNT_SEEDED";
  public static final String ACCOUNT_DEACTIVATED = "ACCOUNT_DEACTIVATED";
  public static final String ACCOUNT_REACTIVATED = "ACCOUNT_REACTIVATED";

  private static final Pattern SECRET_NAME =
      Pattern.compile("password|hash|token|secret", Pattern.CASE_INSENSITIVE);

  private final AuditRecorder recorder;

  // TRACE: US-S1-F02-009 AC-S1-F02-009-01 AC-S1-F02-009-02 BR-AUTH-96
  public IdentityAuditEvents(AuditRecorder recorder) {
    this.recorder = recorder;
  }

  /** Records {@code entry}, without secret-named values, in the caller's transaction. */
  public void record(AuditEntry entry) {
    recorder.record(sanitized(entry));
  }

  /** {@code entry} with every secret-named value removed. */
  public static AuditEntry sanitized(AuditEntry entry) {
    return new AuditEntry(
        entry.actorType(),
        entry.actorAccountId(),
        entry.eventType(),
        entry.targetType(),
        entry.targetId(),
        clean(entry.oldValues()),
        clean(entry.newValues()),
        entry.reason(),
        entry.context());
  }

  private static Map<String, Object> clean(Map<String, Object> values) {
    if (values == null) {
      return null;
    }
    Map<String, Object> kept = new LinkedHashMap<>();
    for (Map.Entry<String, Object> value : values.entrySet()) {
      if (!SECRET_NAME.matcher(value.getKey()).find()) {
        kept.put(value.getKey(), cleanValue(value.getValue()));
      }
    }
    return kept;
  }

  @SuppressWarnings("unchecked")
  private static Object cleanValue(Object value) {
    if (value instanceof Map<?, ?> map) {
      return clean((Map<String, Object>) map);
    }
    if (value instanceof List<?> list) {
      return list.stream().map(IdentityAuditEvents::cleanValue).toList();
    }
    return value;
  }
}
