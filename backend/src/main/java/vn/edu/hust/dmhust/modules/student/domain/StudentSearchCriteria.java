package vn.edu.hust.dmhust.modules.student.domain;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility.Field;

/**
 * The filters, sort and page of a student search (contracts/student-api.yaml {@code
 * searchStudents}; DEC Q-10, §4.3). Different filters combine with AND, repeated values of one
 * filter with OR. {@code accountStatus} defaults to ACTIVE, so archived students appear only when
 * asked for (BR-AUTH-71). Each filter is tied to the field it reveals, so a caller who may not see
 * a field may not filter by it (AC-S1-F03-003-06).
 */
// TRACE: US-S1-F03-003 AC-S1-F03-003-01 AC-S1-F03-003-05 AC-S1-F03-003-06
public record StudentSearchCriteria(
    String studentId,
    String name,
    String email,
    String phone,
    List<String> faculties,
    List<String> programs,
    List<String> enrollmentStatuses,
    List<String> genders,
    List<String> accountStatuses,
    List<String> profileStatuses,
    Set<Field> filteredFields,
    String sortKey,
    boolean descending,
    int page,
    int size) {

  public static final int STUDENT_ID_MAX = 20;
  public static final int NAME_MAX = 200;
  public static final int EMAIL_MAX = 254;
  public static final int PHONE_MAX = 20;
  public static final int DEFAULT_SIZE = 20;
  public static final int MAX_SIZE = 100;
  public static final List<String> SORT_KEYS = List.of("studentId", "fullName", "submittedAt");

  /** The checked criteria, or the violations. */
  public record Parsed(
      StudentSearchCriteria criteria, List<ProfileFieldRules.Violation> violations) {
    public Parsed {
      violations = List.copyOf(violations);
    }
  }

  public StudentSearchCriteria {
    faculties = List.copyOf(faculties);
    programs = List.copyOf(programs);
    enrollmentStatuses = List.copyOf(enrollmentStatuses);
    genders = List.copyOf(genders);
    accountStatuses = List.copyOf(accountStatuses);
    profileStatuses = List.copyOf(profileStatuses);
    filteredFields =
        filteredFields.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(filteredFields));
  }

  /** Validates typed search inputs and applies domain defaults and normalization. */
  // TRACE: US-S1-F03-003 AC-S1-F03-003-01 AC-S1-F03-003-05 AC-S1-F03-003-06
  public static Parsed from(
      String rawStudentId,
      String rawName,
      String rawEmail,
      String rawPhone,
      List<String> rawFaculties,
      List<String> rawPrograms,
      List<String> rawEnrollmentStatuses,
      List<String> rawGenders,
      List<String> rawAccountStatuses,
      List<String> rawProfileStatuses,
      String rawSortKey,
      boolean descending,
      int page,
      int size) {
    List<ProfileFieldRules.Violation> errors = new ArrayList<>();
    Set<Field> used = EnumSet.noneOf(Field.class);
    String studentId =
        text(rawStudentId, "studentId", STUDENT_ID_MAX, Field.STUDENT_ID, used, errors);
    String name = text(rawName, "name", NAME_MAX, Field.FULL_NAME, used, errors);
    String email = text(rawEmail, "email", EMAIL_MAX, Field.EMAIL, used, errors);
    String phone = text(rawPhone, "phone", PHONE_MAX, Field.PHONE, used, errors);
    List<String> faculties = values(rawFaculties, "faculty", null, Field.FACULTY, used, errors);
    List<String> programs =
        values(rawPrograms, "program", null, Field.ACADEMIC_PROGRAM, used, errors);
    List<String> enrollment =
        values(
            rawEnrollmentStatuses,
            "enrollmentStatus",
            names(EnrollmentStatus.values()),
            Field.ENROLLMENT_STATUS,
            used,
            errors);
    List<String> genders =
        values(rawGenders, "gender", names(Gender.values()), Field.GENDER, used, errors);
    List<String> accounts =
        values(
            rawAccountStatuses,
            "accountStatus",
            List.of("ACTIVE", "INACTIVE"),
            Field.ACCOUNT_STATUS,
            used,
            errors);
    List<String> profiles =
        values(
            rawProfileStatuses,
            "profileStatus",
            names(ProfileStatus.values()),
            Field.PROFILE_STATUS,
            used,
            errors);
    String sortKey = rawSortKey == null ? "studentId" : rawSortKey;
    if (!SORT_KEYS.contains(sortKey)) {
      errors.add(
          new ProfileFieldRules.Violation("sort", "NOT_ALLOWED", "This field cannot be sorted."));
    }
    int checkedPage = integer(page, "page", 0, 0, Integer.MAX_VALUE, errors);
    int checkedSize = integer(size, "size", DEFAULT_SIZE, 1, MAX_SIZE, errors);
    if (!errors.isEmpty()) {
      return new Parsed(null, errors);
    }
    return new Parsed(
        new StudentSearchCriteria(
            studentId,
            name,
            email,
            phone,
            faculties,
            programs,
            enrollment,
            genders,
            accounts.isEmpty() ? List.of("ACTIVE") : accounts,
            profiles,
            used,
            sortKey,
            descending,
            checkedPage,
            checkedSize),
        List.of());
  }

  private static String text(
      String raw,
      String name,
      int max,
      Field field,
      Set<Field> used,
      List<ProfileFieldRules.Violation> errors) {
    if (raw == null) {
      return null;
    }
    String value = raw.strip();
    if (value.isEmpty()) {
      return null;
    }
    used.add(field);
    if (value.codePointCount(0, value.length()) > max) {
      errors.add(
          new ProfileFieldRules.Violation(
              name, "TOO_LONG", "Must have at most " + max + " characters."));
    }
    return value;
  }

  private static List<String> values(
      List<String> rawValues,
      String name,
      List<String> allowed,
      Field field,
      Set<Field> used,
      List<ProfileFieldRules.Violation> errors) {
    Set<String> values = new LinkedHashSet<>();
    if (rawValues != null) {
      for (String raw : rawValues) {
        if (raw == null) {
          continue;
        }
        String value = raw.strip();
        if (value.isEmpty()) {
          continue;
        }
        if (allowed != null && !allowed.contains(value)) {
          errors.add(
              new ProfileFieldRules.Violation(name, "NOT_ALLOWED", "Is not an allowed value."));
          continue;
        }
        if (value.codePointCount(0, value.length()) > NAME_MAX) {
          errors.add(new ProfileFieldRules.Violation(name, "TOO_LONG", "Is too long."));
          continue;
        }
        values.add(value);
      }
    }
    if (!values.isEmpty()) {
      used.add(field);
    }
    return List.copyOf(values);
  }

  private static int integer(
      int value,
      String name,
      int fallback,
      int min,
      int max,
      List<ProfileFieldRules.Violation> errors) {
    if (value >= min && value <= max) {
      return value;
    }
    errors.add(new ProfileFieldRules.Violation(name, "OUT_OF_RANGE", "Is out of range."));
    return fallback;
  }

  private static List<String> names(Enum<?>[] values) {
    List<String> names = new ArrayList<>();
    for (Enum<?> value : values) {
      names.add(value.name());
    }
    return names;
  }
}
