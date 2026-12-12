package vn.edu.hust.dmhust.modules.student.application.correctionrequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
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
import vn.edu.hust.dmhust.modules.student.application.error.CorrectionErrors;
import vn.edu.hust.dmhust.modules.student.application.port.read.CorrectionRequestReadRepository;
import vn.edu.hust.dmhust.modules.student.application.student.ManageStudentHandler;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.CorrectionRequestWriteRepository;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.StudentProfileWriteRepository;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;

class ManageCorrectionRequestHandlerTest {

  private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");

  @Test
  void propagatesAlreadyOpenConflictAndRollsBackTransaction() {
    UUID accountId = UUID.randomUUID();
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

    ProfileRow approved =
        new ProfileRow(
            accountId,
            new ProfileInput("20260001", "Nguyen Van A", null, "IT", null, null, null),
            ProfileStatus.APPROVED,
            NOW,
            NOW,
            UUID.randomUUID(),
            "ACCOMMODATION_STAFF",
            null,
            1L);
    StudentProfileWriteRepository students = mock(StudentProfileWriteRepository.class);
    when(students.lockShared(accountId)).thenReturn(Optional.of(approved));

    CorrectionRequestWriteRepository requests = mock(CorrectionRequestWriteRepository.class);
    doThrow(CorrectionErrors.alreadyOpen())
        .when(requests)
        .insertOpen(any(), eq(accountId), any(), eq("typo"), eq(NOW));

    List<TransactionStatus> statuses = new ArrayList<>();
    PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
    when(txManager.getTransaction(any(TransactionDefinition.class)))
        .thenAnswer(inv -> {
          SimpleTransactionStatus status = new SimpleTransactionStatus();
          statuses.add(status);
          return status;
        });

    ManageCorrectionRequestHandler handler =
        new ManageCorrectionRequestHandler(
            identity,
            mock(Permissions.class),
            mock(AccountDirectory.class),
            students,
            requests,
            mock(CorrectionRequestReadRepository.class),
            mock(ManageStudentHandler.class),
            mock(ProfileAudit.class),
            txManager,
            Clock.fixed(NOW, ZoneOffset.UTC));

    assertThatThrownBy(() -> handler.submit(Map.of("faculty", "SE"), "typo"))
        .isInstanceOfSatisfying(
            DomainException.class,
            conflict -> {
              assertThat(conflict.kind()).isEqualTo(ErrorKind.CONFLICT);
              assertThat(conflict.code()).isEqualTo("CORRECTION_REQUEST_ALREADY_OPEN");
            });

    assertThat(statuses).hasSize(1);
    verify(txManager).rollback(statuses.get(0));
  }
}
