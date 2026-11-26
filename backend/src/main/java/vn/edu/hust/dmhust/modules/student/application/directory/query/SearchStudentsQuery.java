package vn.edu.hust.dmhust.modules.student.application.directory.query;

import java.util.List;
import vn.edu.hust.dmhust.modules.student.domain.ProfileFieldRules;

/** Typed search input decoded from transport parameters. */
public record SearchStudentsQuery(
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
    String sortKey,
    boolean descending,
    int page,
    int size,
    List<ProfileFieldRules.Violation> transportViolations) {

  public SearchStudentsQuery {
    faculties = faculties == null ? List.of() : List.copyOf(faculties);
    programs = programs == null ? List.of() : List.copyOf(programs);
    enrollmentStatuses = enrollmentStatuses == null ? List.of() : List.copyOf(enrollmentStatuses);
    genders = genders == null ? List.of() : List.copyOf(genders);
    accountStatuses = accountStatuses == null ? List.of() : List.copyOf(accountStatuses);
    profileStatuses = profileStatuses == null ? List.of() : List.copyOf(profileStatuses);
    transportViolations =
        transportViolations == null ? List.of() : List.copyOf(transportViolations);
  }
}
