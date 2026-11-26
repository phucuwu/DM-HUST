package vn.edu.hust.dmhust.modules.student.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.student.application.directory.query.SearchStudentsHandler;
import vn.edu.hust.dmhust.modules.student.application.directory.query.SearchStudentsQuery;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentDirectoryReadRepository;
import vn.edu.hust.dmhust.modules.student.domain.ProfileFieldRules.Violation;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility.Field;
import vn.edu.hust.dmhust.modules.student.domain.StudentSearchCriteria;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

class StudentSearchQueryTest {

  @Test
  void parsesTransportParametersAndPreservesDefaults() {
    SearchStudentsQuery query =
        StudentSearchQueryParser.parse(
            Map.of(
                "studentId", new String[] {" 20220001 "},
                "faculty", new String[] {"SOICT, SEM", "SOICT"},
                "sort", new String[] {"-fullName"},
                "unknown", new String[] {"ignored"}));

    assertThat(query.studentId()).isEqualTo("20220001");
    assertThat(query.faculties()).containsExactly("SOICT", "SEM", "SOICT");
    assertThat(query.sortKey()).isEqualTo("fullName");
    assertThat(query.descending()).isTrue();
    assertThat(query.page()).isZero();
    assertThat(query.size()).isEqualTo(StudentSearchCriteria.DEFAULT_SIZE);
    assertThat(query.transportViolations()).isEmpty();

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

    assertThat(parsed.violations()).isEmpty();
    assertThat(parsed.criteria().faculties()).containsExactly("SOICT", "SEM");
    assertThat(parsed.criteria().accountStatuses()).containsExactly("ACTIVE");
    assertThat(parsed.criteria().filteredFields())
        .containsExactlyInAnyOrder(Field.STUDENT_ID, Field.FACULTY);
  }

  @Test
  void preservesErrorOrderAcrossTransportAndDomainValidation() {
    SearchStudentsQuery query =
        StudentSearchQueryParser.parse(
            Map.of(
                "studentId", new String[] {"20220001", "20220002"},
                "gender", new String[] {"INVALID_GENDER"},
                "sort", new String[] {"unknown"},
                "page", new String[] {"abc"},
                "size", new String[] {"101"}));

    SearchStudentsHandler handler = handler(RoleCode.HOUSING_MANAGER);
    assertThatThrownBy(() -> handler.search(query))
        .isInstanceOfSatisfying(
            DomainException.class,
            error -> {
              assertThat(error.code()).isEqualTo("VALIDATION_FAILED");
              assertThat(error.details())
                  .containsExactly(
                      new ValidationError("studentId", "NOT_ALLOWED", "Give one value."),
                      new ValidationError("gender", "NOT_ALLOWED", "Is not an allowed value."),
                      new ValidationError("sort", "NOT_ALLOWED", "This field cannot be sorted."),
                      new ValidationError("page", "TYPE_MISMATCH", "Must be a whole number."),
                      new ValidationError("size", "OUT_OF_RANGE", "Is out of range."));
            });
  }

  @Test
  void pageAndSizeUseOnlyFirstValueIncludingBlankDefaults() {
    SearchStudentsQuery query =
        StudentSearchQueryParser.parse(
            Map.of("page", new String[] {" ", "bad"}, "size", new String[] {"2", "bad"}));
    assertThat(query.page()).isZero();
    assertThat(query.size()).isEqualTo(2);
    assertThat(query.transportViolations()).isEmpty();
  }

  @Test
  void repeatedTextAndSortAndOverflowKeepTheirExactErrors() {
    SearchStudentsQuery query =
        StudentSearchQueryParser.parse(
            Map.of(
                "name",
                new String[] {"", ""},
                "sort",
                new String[] {"studentId", "fullName"},
                "page",
                new String[] {"2147483648"}));
    assertThat(query.transportViolations())
        .containsExactly(
            new Violation("name", "NOT_ALLOWED", "Give one value."),
            new Violation("sort", "NOT_ALLOWED", "Give one sort key."),
            new Violation("page", "TYPE_MISMATCH", "Must be a whole number."));
  }

  @Test
  void controllerDefersMalformedQueryErrorsUntilAfterAuthorization() {
    IdentityQueries identity = mock(IdentityQueries.class);
    Permissions permissions = mock(Permissions.class);
    StudentDirectoryReadRepository directory = mock(StudentDirectoryReadRepository.class);
    SearchStudentsHandler handler = new SearchStudentsHandler(identity, permissions, directory);
    StudentDirectoryController controller = new StudentDirectoryController(handler, null);
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addParameter("size", "bad");
    request.addParameter("gender", "invalid");
    when(identity.current()).thenReturn(Optional.empty());
    assertThatThrownBy(() -> controller.search(request))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.code()).isEqualTo("AUTH_REQUIRED"));
    verifyNoInteractions(permissions, directory);
    when(identity.current()).thenReturn(Optional.of(account(RoleCode.HOUSING_MANAGER)));
    doThrow(ProfileErrors.forbidden("denied")).when(permissions).require(Operation.STUDENT_SEARCH);
    assertThatThrownBy(() -> controller.search(request))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.code()).isEqualTo("FORBIDDEN"));
    verifyNoInteractions(directory);
  }

  @Test
  void explicitHiddenAccountFilterIsDeniedButImplicitActiveDefaultIsAllowed() {
    SearchStudentsHandler handler = handler(RoleCode.FINANCE_STAFF);
    assertThat(handler.search(StudentSearchQueryParser.parse(Map.of())).getContent()).isEmpty();
    assertThatThrownBy(() ->
            handler.search(
                StudentSearchQueryParser.parse(Map.of("accountStatus", new String[] {"ACTIVE"}))))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.code()).isEqualTo("FORBIDDEN"));
  }

  private static SearchStudentsHandler handler(RoleCode role) {
    IdentityQueries identity = mock(IdentityQueries.class);
    when(identity.current()).thenReturn(Optional.of(account(role)));
    StudentDirectoryReadRepository directory = mock(StudentDirectoryReadRepository.class);
    when(directory.search(any(), any())).thenReturn(List.of());
    return new SearchStudentsHandler(identity, mock(Permissions.class), directory);
  }

  private static CurrentAccount account(RoleCode role) {
    return new CurrentAccount(
        UUID.randomUUID(), UUID.randomUUID(), Classification.STAFF, Set.of(role), false);
  }
}
