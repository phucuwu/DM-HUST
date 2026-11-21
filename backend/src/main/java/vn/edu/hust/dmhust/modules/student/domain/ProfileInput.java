package vn.edu.hust.dmhust.modules.student.domain;

/**
 * What a student submits (DEC BQ-29e): Student ID and full name are required; the rest is optional.
 * Values are as received; {@link ProfileFieldRules} checks them and {@link #normalised()} trims
 * them.
 */
public record ProfileInput(
    String studentId,
    String fullName,
    String phone,
    String faculty,
    String academicProgram,
    String enrollmentStatus,
    String gender) {

  /** Trimmed values, with blank optional fields as null. */
  public ProfileInput normalised() {
    return new ProfileInput(
        trim(studentId),
        trim(fullName),
        blankToNull(phone),
        blankToNull(faculty),
        blankToNull(academicProgram),
        blankToNull(enrollmentStatus),
        blankToNull(gender));
  }

  private static String trim(String value) {
    return value == null ? null : value.strip();
  }

  private static String blankToNull(String value) {
    String trimmed = trim(value);
    return trimmed == null || trimmed.isEmpty() ? null : trimmed;
  }
}
