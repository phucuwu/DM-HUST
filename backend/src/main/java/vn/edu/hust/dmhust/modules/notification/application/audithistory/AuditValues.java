package vn.edu.hust.dmhust.modules.notification.application.audithistory;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Removes values that must never appear in the audit view: credentials, raw receipt copies and
 * supporting profile files (AC-S2-F17-008-05). Producers must not record them in the first place;
 * this is defense in depth.
 */
final class AuditValues {

  private AuditValues() {}

  // TRACE: US-S2-F17-008 AC-S2-F17-008-05
  static Map<String, Object> withoutProtected(Map<String, Object> values) {
    if (values == null) {
      return null;
    }
    Map<String, Object> shown = new LinkedHashMap<>();
    values.forEach((key, value) -> {
      if (!isProtected(key)) {
        shown.put(key, value);
      }
    });
    return shown;
  }

  static boolean isProtected(String key) {
    String k = key.toLowerCase(Locale.ROOT);
    return k.contains("password")
        || k.contains("secret")
        || k.contains("token")
        || k.contains("receiptfile")
        || k.contains("evidencefile")
        || k.contains("filecontent");
  }
}
