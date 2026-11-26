package vn.edu.hust.dmhust.modules.student.application.directory.query;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.student.application.StaffAccess;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentDirectoryReadRepository;
import vn.edu.hust.dmhust.modules.student.application.profile.result.StudentProfileResult;
import vn.edu.hust.dmhust.modules.student.domain.ProfileFieldRules;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility.Field;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility.Visibility;
import vn.edu.hust.dmhust.modules.student.domain.StudentSearchCriteria;

/**
 * The staff student search (US-S1-F03-003). The permission is checked first: a Student gets 403
 * (AC-S1-F03-003-03). A filter on a field the caller cannot see is refused with 403 before any
 * query, so filters cannot reveal hidden values (AC-S1-F03-003-06). Results are limited to
 * submitted profiles in the states the caller sees and projected to the caller's fields
 * (AC-S1-F03-003-02, 003-07). Nothing found is an empty page, never 404 (AC-S1-F03-003-05).
 */
// TRACE: US-S1-F03-003 AC-S1-F03-003-01 AC-S1-F03-003-02 AC-S1-F03-003-03 AC-S1-F03-003-04
// TRACE: AC-S1-F03-003-05 AC-S1-F03-003-06 AC-S1-F03-003-07 BR-AUTH-71
@Service
public class SearchStudentsHandler {

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final StudentDirectoryReadRepository directory;

  public SearchStudentsHandler(
      IdentityQueries identity, Permissions permissions, StudentDirectoryReadRepository directory) {
    this.identity = identity;
    this.permissions = permissions;
    this.directory = directory;
  }

  // TRACE: US-S1-F03-003 AC-S1-F03-003-01 AC-S1-F03-003-02 AC-S1-F03-003-03 AC-S1-F03-003-04
  // TRACE: AC-S1-F03-003-05 AC-S1-F03-003-06 AC-S1-F03-003-07 BR-AUTH-71
  @Transactional(readOnly = true)
  public Page<StudentProfileResult> search(SearchStudentsQuery query) {
    CurrentAccount caller = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    permissions.require(Operation.STUDENT_SEARCH);
    Visibility visibility = StaffAccess.visibilityOf(caller);
    StudentSearchCriteria.Parsed parsed =
        StudentSearchCriteria.from(
            query.studentId(),
            query.name(),
            query.email(),
            query.phone(),
            query.faculties(),
            query.programs(),
            query.enrollmentStatuses(),
            query.genders(),
            query.accountStatuses(),
            query.profileStatuses(),
            query.sortKey(),
            query.descending(),
            query.page(),
            query.size());
    List<ProfileFieldRules.Violation> violations = new ArrayList<>(query.transportViolations());
    violations.addAll(parsed.violations());
    if (!violations.isEmpty()) {
      // Keep the public error detail order when transport and business validation both fail.
      List<String> fields =
          List.of(
              "studentId",
              "name",
              "email",
              "phone",
              "faculty",
              "program",
              "enrollmentStatus",
              "gender",
              "accountStatus",
              "profileStatus",
              "sort",
              "page",
              "size");
      violations.sort(Comparator.comparingInt(v -> fields.indexOf(v.field())));
      throw ProfileErrors.invalid(violations);
    }
    StudentSearchCriteria criteria = parsed.criteria();
    Set<Field> hidden = EnumSet.noneOf(Field.class);
    criteria.filteredFields().stream().filter(f -> !visibility.sees(f)).forEach(hidden::add);
    if (!hidden.isEmpty()) {
      throw ProfileErrors.forbidden("Filters on fields this role cannot see: " + hidden);
    }
    List<StudentProfileResult> items =
        directory.search(criteria, visibility.states()).stream()
            .map(row -> StudentProfileResult.of(row, visibility))
            .toList();
    return new PageImpl<>(
        items,
        PageRequest.of(criteria.page(), criteria.size()),
        directory.count(criteria, visibility.states()));
  }
}
