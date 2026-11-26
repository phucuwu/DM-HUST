package vn.edu.hust.dmhust.modules.student.api;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import vn.edu.hust.dmhust.modules.student.application.directory.query.SearchStudentsQuery;
import vn.edu.hust.dmhust.modules.student.domain.ProfileFieldRules;
import vn.edu.hust.dmhust.modules.student.domain.StudentSearchCriteria;

/** Decodes HTTP query parameters into a typed {@link SearchStudentsQuery}. */
final class StudentSearchQueryParser {

  private StudentSearchQueryParser() {}

  static SearchStudentsQuery parse(Map<String, String[]> parameterMap) {
    List<ProfileFieldRules.Violation> violations = new ArrayList<>();
    String studentId = singleText(parameterMap, "studentId", violations);
    String name = singleText(parameterMap, "name", violations);
    String email = singleText(parameterMap, "email", violations);
    String phone = singleText(parameterMap, "phone", violations);
    List<String> faculties = splitValues(parameterMap, "faculty");
    List<String> programs = splitValues(parameterMap, "program");
    List<String> enrollmentStatuses = splitValues(parameterMap, "enrollmentStatus");
    List<String> genders = splitValues(parameterMap, "gender");
    List<String> accountStatuses = splitValues(parameterMap, "accountStatus");
    List<String> profileStatuses = splitValues(parameterMap, "profileStatus");

    String sortKey = "studentId";
    boolean descending = false;
    List<String> sorts = rawValues(parameterMap, "sort");
    if (sorts.size() > 1) {
      violations.add(new ProfileFieldRules.Violation("sort", "NOT_ALLOWED", "Give one sort key."));
    } else if (sorts.size() == 1) {
      String sort = sorts.get(0).strip();
      descending = sort.startsWith("-");
      sortKey = descending ? sort.substring(1) : sort;
    }

    int page = integer(parameterMap, "page", 0, violations);
    int size = integer(parameterMap, "size", StudentSearchCriteria.DEFAULT_SIZE, violations);

    return new SearchStudentsQuery(
        studentId,
        name,
        email,
        phone,
        faculties,
        programs,
        enrollmentStatuses,
        genders,
        accountStatuses,
        profileStatuses,
        sortKey,
        descending,
        page,
        size,
        violations);
  }

  private static String singleText(
      Map<String, String[]> parameterMap,
      String name,
      List<ProfileFieldRules.Violation> violations) {
    List<String> values = rawValues(parameterMap, name);
    if (values.isEmpty()) {
      return null;
    }
    if (values.size() > 1) {
      violations.add(new ProfileFieldRules.Violation(name, "NOT_ALLOWED", "Give one value."));
      return null;
    }
    String value = values.get(0).strip();
    return value.isEmpty() ? null : value;
  }

  private static List<String> splitValues(Map<String, String[]> parameterMap, String name) {
    List<String> values = new ArrayList<>();
    for (String raw : rawValues(parameterMap, name)) {
      for (String part : raw.split(",")) {
        String value = part.strip();
        if (!value.isEmpty()) {
          values.add(value);
        }
      }
    }
    return values;
  }

  private static int integer(
      Map<String, String[]> parameterMap,
      String name,
      int fallback,
      List<ProfileFieldRules.Violation> violations) {
    List<String> values = rawValues(parameterMap, name);
    if (values.isEmpty() || values.get(0).isBlank()) {
      return fallback;
    }
    try {
      return Integer.parseInt(values.get(0).strip());
    } catch (NumberFormatException e) {
      violations.add(
          new ProfileFieldRules.Violation(name, "TYPE_MISMATCH", "Must be a whole number."));
      return fallback;
    }
  }

  private static List<String> rawValues(Map<String, String[]> parameterMap, String name) {
    String[] values = parameterMap.get(name);
    return values == null ? List.of() : Arrays.asList(values);
  }
}
