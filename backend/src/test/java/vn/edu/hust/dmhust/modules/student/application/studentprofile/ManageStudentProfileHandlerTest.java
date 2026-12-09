package vn.edu.hust.dmhust.modules.student.application.studentprofile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.student.application.ProfileAudit;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.ProfileAlreadyExistsException;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.StudentProfileWriteRepository;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;

class ManageStudentProfileHandlerTest {

  private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");

  private static PlatformTransactionManager recordingTxManager(List<TransactionStatus> statuses) {
    PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
    when(txManager.getTransaction(any(TransactionDefinition.class)))
        .thenAnswer(inv -> {
          SimpleTransactionStatus status = new SimpleTransactionStatus();
          statuses.add(status);
          return status;
        });
    return txManager;
  }

  private static ManageStudentProfileHandler handler(
      UUID accountId,
      StudentProfileWriteRepository writeRepo,
      StudentProfileReadRepository readRepo,
      PlatformTransactionManager txManager) {
    IdentityQueries identity = mock(IdentityQueries.class);
    when(identity.current())
        .thenReturn(
            Optional.of(
                new CurrentAccount(
                    accountId,
                    UUID.randomUUID(),
                    Classification.STUDENT,
                    Set.of(RoleCode.STUDENT),
                    false)));
    AccountDirectory directory = mock(AccountDirectory.class);
    when(directory.emailsOf(List.of(accountId)))
        .thenReturn(Map.of(accountId, "student@example.test"));
    return new ManageStudentProfileHandler(
        identity,
        mock(Permissions.class),
        directory,
        writeRepo,
        readRepo,
        mock(ProfileAudit.class),
        mock(AuditQuery.class),
        txManager,
        Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void retriesOnceAsResubmitWhenParallelInsertHitsExistingProfile() {
    UUID accountId = UUID.randomUUID();
    ProfileInput input = new ProfileInput("20260001", "Nguyen Van A", null, null, null, null, null);
    ProfileRow existing =
        new ProfileRow(accountId, input, ProfileStatus.PENDING, NOW, null, null, null, null, 0L);
    ProfileRow updated =
        new ProfileRow(accountId, input, ProfileStatus.PENDING, NOW, null, null, null, null, 1L);

    StudentProfileWriteRepository writeRepo = mock(StudentProfileWriteRepository.class);
    when(writeRepo.lock(accountId)).thenReturn(Optional.empty()).thenReturn(Optional.of(existing));
    doThrow(new ProfileAlreadyExistsException())
        .when(writeRepo)
        .insertPending(eq(accountId), any(), any(), eq(NOW));

    StudentProfileReadRepository readRepo = mock(StudentProfileReadRepository.class);
    when(readRepo.find(accountId)).thenReturn(Optional.of(updated));

    List<TransactionStatus> statuses = new java.util.ArrayList<>();
    PlatformTransactionManager txManager = recordingTxManager(statuses);
    ManageStudentProfileHandler subject = handler(accountId, writeRepo, readRepo, txManager);

    ProfileResult result = subject.submit(input);

    assertThat(result.version()).isEqualTo(1L);
    verify(writeRepo).insertPending(eq(accountId), any(), any(), eq(NOW));
    verify(writeRepo).resubmit(eq(accountId), any(), any(), eq(NOW));
    assertThat(statuses).hasSize(2);
    verify(txManager).rollback(statuses.get(0));
    verify(txManager).commit(statuses.get(1));
  }

  @Test
  void propagatesStudentIdTakenAndRollsBackTransaction() {
    UUID accountId = UUID.randomUUID();
    ProfileInput input = new ProfileInput("20260001", "Nguyen Van A", null, null, null, null, null);

    StudentProfileWriteRepository writeRepo = mock(StudentProfileWriteRepository.class);
    when(writeRepo.lock(accountId)).thenReturn(Optional.empty());
    doThrow(ProfileErrors.studentIdTaken())
        .when(writeRepo)
        .insertPending(eq(accountId), any(), any(), eq(NOW));

    StudentProfileReadRepository readRepo = mock(StudentProfileReadRepository.class);
    List<TransactionStatus> statuses = new java.util.ArrayList<>();
    PlatformTransactionManager txManager = recordingTxManager(statuses);
    ManageStudentProfileHandler subject = handler(accountId, writeRepo, readRepo, txManager);

    assertThatThrownBy(() -> subject.submit(input))
        .isInstanceOfSatisfying(
            DomainException.class,
            conflict -> {
              assertThat(conflict.kind()).isEqualTo(ErrorKind.CONFLICT);
              assertThat(conflict.code()).isEqualTo("STUDENT_ID_TAKEN");
            });

    verify(writeRepo, times(1)).lock(accountId);
    assertThat(statuses).hasSize(1);
    verify(txManager).rollback(statuses.get(0));
  }

  @Test
  void rethrowsProfileAlreadyExistsIfRetryAlsoFails() {
    UUID accountId = UUID.randomUUID();
    ProfileInput input = new ProfileInput("20260001", "Nguyen Van A", null, null, null, null, null);

    StudentProfileWriteRepository writeRepo = mock(StudentProfileWriteRepository.class);
    when(writeRepo.lock(accountId)).thenReturn(Optional.empty());
    doThrow(new ProfileAlreadyExistsException())
        .when(writeRepo)
        .insertPending(eq(accountId), any(), any(), eq(NOW));

    StudentProfileReadRepository readRepo = mock(StudentProfileReadRepository.class);
    List<TransactionStatus> statuses = new java.util.ArrayList<>();
    PlatformTransactionManager txManager = recordingTxManager(statuses);
    ManageStudentProfileHandler subject = handler(accountId, writeRepo, readRepo, txManager);

    assertThatThrownBy(() -> subject.submit(input))
        .isInstanceOf(ProfileAlreadyExistsException.class);

    verify(writeRepo, times(2)).lock(accountId);
    assertThat(statuses).hasSize(2);
    verify(txManager).rollback(statuses.get(0));
    verify(txManager).rollback(statuses.get(1));
  }
}
