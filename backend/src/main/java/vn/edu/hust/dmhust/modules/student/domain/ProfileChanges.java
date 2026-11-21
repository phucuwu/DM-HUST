package vn.edu.hust.dmhust.modules.student.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The profile fields a System Administrator may change, directly (US-S1-F03-002) or by approving a
 * student's correction request (US-S1-F03-008): full name, email, faculty, academic program,
 * enrollment status and gender. The Student ID and the phone are never among them (BR-AUTH-158,
 * 159, 160; AUTH4 §10.5): naming one refuses the whole change. Values follow the profile field
 * rules (A-4, A-5) and the email format of identity's {@code LoginEmail}.
 */
// TRACE: US-S1-F03-002 AC-S1-F03-002-04 AC-S1-F03-002-05 AC-S1-F03-002-09 BR-AUTH-158 BR-AUTH-159
// TRACE: US-S1-F03-008 AC-S1-F03-008-02 BR-AUTH-160
public final class ProfileChanges {

  public static final String FULL_NAME = "fullName";
  public static final String EMAIL = "email";
  public static final String FACULTY = "faculty";
  public static final String ACADEMIC_PROGRAM = "academicProgram";
  public static final String ENROLLMENT_STATUS = "enrollmentStatus";
  public static final String GENDER = "gender";

  /** The changeable fields, in API order. */
  public static final List<String> FIELDS =
      List.of(FULL_NAME, EMAIL, FACULTY, ACADEMIC_PROGRAM, ENROLLMENT_STATUS, GENDER);

  private static final Set<String> NEVER = Set.of("studentId", "phone");
  private static final int EMAIL_MAX = 254;
  private static final Pattern EMAIL_FORMAT = Pattern.compile("[^@\\s]+@[^@\\s.]+(\\.[^@\\s.]+)+");

  /** Normalized values (strings trimmed, blank optional values as null) or the violations. */
  public record Result(Map<String, String> values, List<ProfileFieldRules.Violation> violations) {
    public Result {
      values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
      violations = List.copyOf(violations);
    }

    public boolean valid() {
      return violations.isEmpty();
    }
  }

  private ProfileChanges() {}

  /**
   * Checks {@code raw}, keyed by API field name. {@code optionalMayBeCleared}: whether faculty,
   * academic program, enrollment status and gender may be set to null (an administrator correction
   * may; a correction request proposes values). Full name and email are never null.
   */
  public static Result check(Map<String, ?> raw, boolean optionalMayBeCleared) {
    Map<String, String> values = new LinkedHashMap<>();
    List<ProfileFieldRules.Violation> violations = new ArrayList<>();
    for (Map.Entry<String, ?> entry : raw.entrySet()) {
      String field = entry.getKey();
      Object value = entry.getValue();
      if (NEVER.contains(field)) {
        violations.add(
            new ProfileFieldRules.Violation(
                field, "NOT_ALLOWED", "Cannot be changed by a correction."));
        continue;
      }
      if (!FIELDS.contains(field)) {
        violations.add(new ProfileFieldRules.Violation(field, "NOT_ALLOWED", "Cannot be set."));
        continue;
      }
      if (value != null && !(value instanceof String)) {
        violations.add(new ProfileFieldRules.Violation(field, "TYPE_MISMATCH", "Must be text."));
        continue;
      }
      String text = value == null ? null : ((String) value).strip();
      if (text != null && text.isEmpty()) {
        text = null;
      }
      String problem = problem(field, text, optionalMayBeCleared);
      if (problem != null) {
        violations.add(violation(field, problem));
      } else {
        values.put(field, text);
      }
    }
    return new Result(values, violations);
  }

  private static String problem(String field, String text, boolean optionalMayBeCleared) {
    if (text == null) {
      boolean optional = !field.equals(FULL_NAME) && !field.equals(EMAIL);
      return optional && optionalMayBeCleared ? null : "REQUIRED";
    }
    return switch (field) {
      case FULL_NAME -> tooLong(text, ProfileFieldRules.FULL_NAME_MAX);
      case EMAIL ->
          text.length() > EMAIL_MAX
              ? "TOO_LONG"
              : EMAIL_FORMAT.matcher(text).matches() ? null : "INVALID_FORMAT";
      case FACULTY, ACADEMIC_PROGRAM -> tooLong(text, ProfileFieldRules.NAME_MAX);
      case ENROLLMENT_STATUS -> oneOf(text, EnrollmentStatus.values());
      case GENDER -> oneOf(text, Gender.values());
      default -> "NOT_ALLOWED";
    };
  }

  private static String tooLong(String text, int max) {
    return text.codePointCount(0, text.length()) > max ? "TOO_LONG" : null;
  }

  private static String oneOf(String text, Enum<?>[] allowed) {
    for (Enum<?> e : allowed) {
      if (e.name().equals(text)) {
        return null;
      }
    }
    return "NOT_ALLOWED";
  }

  private static ProfileFieldRules.Violation violation(String field, String code) {
    String message =
        switch (code) {
          case "REQUIRED" -> "Is required.";
          case "TOO_LONG" -> "Is too long.";
          case "INVALID_FORMAT" -> "Is not a valid email.";
          default -> "Is not an allowed value.";
        };
    return new ProfileFieldRules.Violation(field, code, message);
  }
}
