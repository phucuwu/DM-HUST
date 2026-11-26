package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.PlatformTransactionManager;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.student.api.CorrectionRequestController;
import vn.edu.hust.dmhust.modules.student.application.correctionrequest.ManageCorrectionRequestHandler;
import vn.edu.hust.dmhust.modules.student.application.correctionrequest.ReadCorrectionRequestHandler;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.application.port.read.CorrectionRequestReadRepository;
import vn.edu.hust.dmhust.modules.student.application.port.read.CorrectionRequestRow;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.application.student.ManageStudentHandler;
import vn.edu.hust.dmhust.modules.student.application.studentprofile.ReadStudentProfileHandler;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestStatus;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.CorrectionRequestWriteRepository;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.StudentProfileWriteRepository;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;
import vn.edu.hust.dmhust.platform.web.InvalidRequestException;
import vn.edu.hust.dmhust.platform.web.PageQuery;

/** Unit regression tests for student module fixes (issue #14). */
class StudentRegressionTest {

  private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");

  @Test
  void ownProfileGetRejectsNonStudentBeforeReadingProfile() {
    IdentityQueries identity = mock(IdentityQueries.class);
    AccountDirectory directory = mock(AccountDirectory.class);
    StudentProfileReadRepository profiles = mock(StudentProfileReadRepository.class);
    when(identity.current())
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    Classification.STAFF,
                    Set.of(RoleCode.HOUSING_MANAGER),
                    false)));
    ReadStudentProfileHandler handler =
        new ReadStudentProfileHandler(identity, mock(Permissions.class), directory, profiles);

    assertThatThrownBy(handler::own)
        .isInstanceOf(DomainException.class)
        .satisfies(ex -> {
          DomainException de = (DomainException) ex;
          assertThat(de.kind()).isEqualTo(ErrorKind.FORBIDDEN);
          assertThat(de.code()).isEqualTo("FORBIDDEN");
          assertThat(de.getMessage()).isEqualTo("Only a Student account has a student profile");
        });
    verify(profiles, never()).find(any());
  }

  @Test
  void approveChecksSeenStatusOpenBeforeApplyingCorrection() {
    IdentityQueries identity = mock(IdentityQueries.class);
    Permissions permissions = mock(Permissions.class);
    CorrectionRequestWriteRepository writeRequests = mock(CorrectionRequestWriteRepository.class);
    CorrectionRequestReadRepository readRequests = mock(CorrectionRequestReadRepository.class);
    ManageStudentHandler manageStudent = mock(ManageStudentHandler.class);
    ProfileAudit audit = mock(ProfileAudit.class);
    PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);

    UUID adminId = UUID.randomUUID();
    UUID requestId = UUID.randomUUID();
    when(identity.current())
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    adminId,
                    UUID.randomUUID(),
                    Classification.STAFF,
                    Set.of(RoleCode.SYSTEM_ADMINISTRATOR),
                    false)));
    when(readRequests.find(requestId))
        .thenReturn(
            Optional.of(
                new CorrectionRequestRow(
                    requestId,
                    UUID.randomUUID(),
                    CorrectionRequestStatus.APPROVED,
                    Map.of("fullName", "New Name"),
                    "typo",
                    NOW,
                    NOW,
                    null,
                    "20260001",
                    "Old Name",
                    1L)));

    ManageCorrectionRequestHandler handler =
        new ManageCorrectionRequestHandler(
            identity,
            permissions,
            mock(AccountDirectory.class),
            mock(StudentProfileWriteRepository.class),
            writeRequests,
            readRequests,
            manageStudent,
            audit,
            txManager,
            Clock.fixed(NOW, ZoneOffset.UTC));

    assertThatThrownBy(() -> handler.approve(requestId))
        .isInstanceOf(DomainException.class)
        .satisfies(ex -> {
          DomainException de = (DomainException) ex;
          assertThat(de.kind()).isEqualTo(ErrorKind.CONFLICT);
          assertThat(de.code()).isEqualTo("CORRECTION_REQUEST_STATE_CONFLICT");
        });
    verify(manageStudent, never()).apply(any(), any(), any(), any(), any());
    verify(writeRequests, never()).lock(any());
  }

  @Test
  void correctionRequestOpenValidatesStatusBeforeDatabaseQuery() {
    IdentityQueries identity = mock(IdentityQueries.class);
    Permissions permissions = mock(Permissions.class);
    CorrectionRequestReadRepository readRequests = mock(CorrectionRequestReadRepository.class);
    ReadCorrectionRequestHandler read =
        new ReadCorrectionRequestHandler(identity, permissions, readRequests);
    CorrectionRequestController controller =
        new CorrectionRequestController(read, mock(ManageCorrectionRequestHandler.class));

    assertThatThrownBy(() -> controller.open("CLOSED", new PageQuery(0, 20, Sort.unsorted())))
        .isInstanceOf(InvalidRequestException.class);
    verify(readRequests, never()).open(anyInt(), anyInt());
    verify(readRequests, never()).countOpen();
    verify(permissions, never()).require(Operation.CORRECTION_REQUEST_LIST);
  }

  @Test
  void profileErrorsProduceCanonicalDomainExceptions() {
    DomainException unauthenticated = ProfileErrors.notSignedIn();
    assertThat(unauthenticated.kind()).isEqualTo(ErrorKind.UNAUTHENTICATED);
    assertThat(unauthenticated.code()).isEqualTo("AUTH_REQUIRED");
    assertThat(unauthenticated.getMessage()).isEqualTo("Authentication is required.");

    DomainException forbidden = ProfileErrors.forbidden("Only a Student account may access this");
    assertThat(forbidden.kind()).isEqualTo(ErrorKind.FORBIDDEN);
    assertThat(forbidden.code()).isEqualTo("FORBIDDEN");
    assertThat(forbidden.getMessage()).isEqualTo("Only a Student account may access this");
  }

  @Test
  void correctionHandlersThrowDomainExceptionForUnauthenticatedAndNonStudentCallers() {
    IdentityQueries identity = mock(IdentityQueries.class);
    Permissions permissions = mock(Permissions.class);
    CorrectionRequestWriteRepository writeRequests = mock(CorrectionRequestWriteRepository.class);
    CorrectionRequestReadRepository readRequests = mock(CorrectionRequestReadRepository.class);
    PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    ManageCorrectionRequestHandler manageHandler =
        new ManageCorrectionRequestHandler(
            identity,
            permissions,
            mock(AccountDirectory.class),
            mock(StudentProfileWriteRepository.class),
            writeRequests,
            readRequests,
            mock(ManageStudentHandler.class),
            mock(ProfileAudit.class),
            txManager,
            clock);
    ReadCorrectionRequestHandler readHandler =
        new ReadCorrectionRequestHandler(identity, permissions, readRequests);

    when(identity.current()).thenReturn(Optional.empty());
    assertUnauthenticated(() -> manageHandler.submit(Map.of("fullName", "A"), "typo"));
    assertUnauthenticated(() -> readHandler.own(0, 20));
    assertUnauthenticated(() -> readHandler.open(0, 20));
    assertUnauthenticated(() -> manageHandler.approve(UUID.randomUUID()));
    assertUnauthenticated(() -> manageHandler.reject(UUID.randomUUID(), "no"));
    verify(permissions, never()).require(any());

    when(identity.current())
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    Classification.STAFF,
                    Set.of(RoleCode.HOUSING_MANAGER),
                    false)));
    assertForbidden(
        () -> manageHandler.submit(Map.of("fullName", "A"), "typo"),
        "Only a Student account requests corrections");
    assertForbidden(() -> readHandler.own(0, 20), "Only a Student account has correction requests");
  }

  private static void assertUnauthenticated(
      org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
    assertThatThrownBy(call)
        .isInstanceOf(DomainException.class)
        .satisfies(ex -> {
          DomainException de = (DomainException) ex;
          assertThat(de.kind()).isEqualTo(ErrorKind.UNAUTHENTICATED);
          assertThat(de.code()).isEqualTo("AUTH_REQUIRED");
        });
  }

  private static void assertForbidden(
      org.assertj.core.api.ThrowableAssert.ThrowingCallable call, String expectedMessage) {
    assertThatThrownBy(call)
        .isInstanceOf(DomainException.class)
        .satisfies(ex -> {
          DomainException de = (DomainException) ex;
          assertThat(de.kind()).isEqualTo(ErrorKind.FORBIDDEN);
          assertThat(de.code()).isEqualTo("FORBIDDEN");
          assertThat(de.getMessage()).isEqualTo(expectedMessage);
        });
  }
}
