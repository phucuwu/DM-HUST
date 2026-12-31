package vn.edu.hust.dmhust.modules.student.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A student's correction request (DEC §4.11 P-1; US-S1-F03-008): at least one changeable field
 * ({@link ProfileChanges}), each with a proposed value that follows the field rules, and a reason
 * of 1 to 500 characters. The Student ID and the phone are never requestable (BR-AUTH-160).
 */
// TRACE: US-S1-F03-008 AC-S1-F03-008-02 BR-AUTH-160
public final class CorrectionRequestRules {

  public static final int REASON_MAX = 500;

  /** The checked request: normalized changes and reason, or the violations. */
  public record Checked(
      Map<String, String> changes, String reason, List<ProfileFieldRules.Violation> violations) {
    // TRACE: US-S3-F19-003 AC-S3-F19-003-06
    public Checked {
      changes = Collections.unmodifiableMap(new LinkedHashMap<>(changes));
      violations = List.copyOf(violations);
    }

    public boolean valid() {
      return violations.isEmpty();
    }
  }

  private CorrectionRequestRules() {}

  // TRACE: US-S1-F03-008 AC-S1-F03-008-02 BR-AUTH-160
  public static Checked check(Map<String, ?> changes, String reason) {
    List<ProfileFieldRules.Violation> violations = new ArrayList<>();
    Map<String, String> values = Map.of();
    if (changes == null || changes.isEmpty()) {
      violations.add(
          new ProfileFieldRules.Violation(
              "changes", "REQUIRED", "Name at least one field to correct."));
    } else {
      ProfileChanges.Result result = ProfileChanges.check(changes, false);
      result
          .violations()
          .forEach(v ->
              violations.add(
                  new ProfileFieldRules.Violation("changes." + v.field(), v.code(), v.message())));
      values = result.values();
    }
    String trimmed = reason == null ? null : reason.strip();
    if (trimmed == null || trimmed.isEmpty()) {
      violations.add(new ProfileFieldRules.Violation("reason", "REQUIRED", "Is required."));
    } else if (trimmed.codePointCount(0, trimmed.length()) > REASON_MAX) {
      violations.add(
          new ProfileFieldRules.Violation(
              "reason", "TOO_LONG", "Must have at most " + REASON_MAX + " characters."));
    }
    return new Checked(values, trimmed, violations);
  }
}
