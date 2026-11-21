package vn.edu.hust.dmhust.modules.student.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The profile field rules (DEC BQ-22d, BQ-22e, BQ-29f; A-4, A-5): required fields, agreed lengths,
 * agreed enumeration values, and, once APPROVED, "only the phone may change".
 */
// TRACE: US-S1-F02-013 AC-S1-F02-013-04 AC-S1-F02-013-08
public final class ProfileFieldRules {

  public static final int STUDENT_ID_MAX = 20;
  public static final int FULL_NAME_MAX = 200;
  public static final int PHONE_MAX = 20;
  public static final int NAME_MAX = 200;

  /** One invalid field: its name, a machine-readable code and a message. */
  public record Violation(String field, String code, String message) {}

  private ProfileFieldRules() {}

  /** Every rule {@code input} (already {@link ProfileInput#normalised() normalised}) breaks. */
  public static List<Violation> violations(ProfileInput input) {
    List<Violation> violations = new ArrayList<>();
    required(violations, "studentId", input.studentId(), STUDENT_ID_MAX);
    required(violations, "fullName", input.fullName(), FULL_NAME_MAX);
    optional(violations, "phone", input.phone(), PHONE_MAX);
    optional(violations, "faculty", input.faculty(), NAME_MAX);
    optional(violations, "academicProgram", input.academicProgram(), NAME_MAX);
    if (input.enrollmentStatus() != null
        && !isOneOf(input.enrollmentStatus(), EnrollmentStatus.values())) {
      violations.add(new Violation("enrollmentStatus", "NOT_ALLOWED", "Is not an allowed value."));
    }
    if (input.gender() != null && !isOneOf(input.gender(), Gender.values())) {
      violations.add(new Violation("gender", "NOT_ALLOWED", "Is not an allowed value."));
    }
    return List.copyOf(violations);
  }

  /**
   * After approval (BR-AUTH-158, 159): the fields of {@code input} that differ from {@code
   * approved}, other than the phone. Empty means the change is allowed.
   */
  public static List<String> forbiddenChangesAfterApproval(
      ProfileInput approved, ProfileInput input) {
    List<String> changed = new ArrayList<>();
    compare(changed, "studentId", approved.studentId(), input.studentId());
    compare(changed, "fullName", approved.fullName(), input.fullName());
    compare(changed, "faculty", approved.faculty(), input.faculty());
    compare(changed, "academicProgram", approved.academicProgram(), input.academicProgram());
    compare(changed, "enrollmentStatus", approved.enrollmentStatus(), input.enrollmentStatus());
    compare(changed, "gender", approved.gender(), input.gender());
    return List.copyOf(changed);
  }

  private static void required(List<Violation> out, String field, String value, int max) {
    if (value == null || value.isEmpty()) {
      out.add(new Violation(field, "REQUIRED", "Is required."));
    } else {
      optional(out, field, value, max);
    }
  }

  private static void optional(List<Violation> out, String field, String value, int max) {
    if (value != null && value.codePointCount(0, value.length()) > max) {
      out.add(new Violation(field, "TOO_LONG", "Must have at most " + max + " characters."));
    }
  }

  private static boolean isOneOf(String value, Enum<?>[] allowed) {
    for (Enum<?> e : allowed) {
      if (e.name().equals(value)) {
        return true;
      }
    }
    return false;
  }

  private static void compare(List<String> out, String field, String before, String after) {
    if (!Objects.equals(before, after)) {
      out.add(field);
    }
  }
}
