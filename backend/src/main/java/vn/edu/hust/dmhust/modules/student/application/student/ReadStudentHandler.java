package vn.edu.hust.dmhust.modules.student.application.student;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.student.application.StaffAccess;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentReadRepository;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileFieldRules;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility.Field;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility.Visibility;
import vn.edu.hust.dmhust.modules.student.domain.StudentSearchCriteria;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Staff reads of the student directory (US-S1-F03-003, US-S1-F03-005). Permissions and visibility
 * rules are checked before querying persistence; unknown, staff, or hidden-state targets return the
 * same 404.
 */
@Service
public class ReadStudentHandler {

  private final IdentityQueries identity;
  private final Permissions permissions;
  private final StudentReadRepository students;

  public ReadStudentHandler(
      IdentityQueries identity, Permissions permissions, StudentReadRepository students) {
    this.identity = identity;
    this.permissions = permissions;
    this.students = students;
  }

  // TRACE: US-S1-F03-003 AC-S1-F03-003-01 AC-S1-F03-003-02 AC-S1-F03-003-03 AC-S1-F03-003-04
  // TRACE: AC-S1-F03-003-05 AC-S1-F03-003-06 AC-S1-F03-003-07 BR-AUTH-71
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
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
        students.search(criteria, visibility.states()).stream()
            .map(row -> StudentProfileResult.of(row, visibility))
            .toList();
    return new PageImpl<>(
        items,
        PageRequest.of(criteria.page(), criteria.size()),
        students.count(criteria, visibility.states()));
  }

  // TRACE: US-S1-F03-005 AC-S1-F03-005-01 AC-S1-F03-005-02 AC-S1-F03-005-03 AC-S1-F03-005-05
  // TRACE: AC-S1-F03-005-06 BR-AUTH-71
  @Transactional(readOnly = true)
  public StudentProfileResult read(UUID accountId) {
    CurrentAccount caller = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    permissions.require(Operation.STUDENT_PROFILE_READ);
    Visibility visibility = StaffAccess.visibilityOf(caller);
    StudentRow row = students.find(accountId).filter(r -> visible(r, visibility)).orElse(null);
    if (row == null) {
      throw DomainException.notFound();
    }
    return StudentProfileResult.of(row, visibility);
  }

  static boolean visible(StudentRow row, Visibility visibility) {
    return row.profile() == null
        ? ProfileVisibility.seesUnsubmitted(visibility)
        : visibility.seesState(row.profile().status());
  }
}
